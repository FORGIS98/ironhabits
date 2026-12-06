package com.forgis.ironhabits.data.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationManagerCompat
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import com.forgis.ironhabits.data.local.dao.BackupDao
import com.forgis.ironhabits.data.local.dao.DatabaseSnapshot
import com.forgis.ironhabits.data.preferences.AutoBackupResult
import com.forgis.ironhabits.data.preferences.UserPreferencesRepository
import com.forgis.ironhabits.domain.impulse.ImpulseRolloverUseCase
import com.forgis.ironhabits.domain.reminder.ReminderScheduler
import com.forgis.ironhabits.domain.reminder.ReminderTarget
import com.forgis.ironhabits.domain.time.LogicalDateProvider
import com.forgis.ironhabits.widget.WidgetRefresher
import com.forgis.ironhabits.work.BackgroundWork
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton

/** Short description of a backup, shown before the user confirms a restore. */
data class BackupSummary(
    val exportedAt: java.time.Instant,
    val impulses: Int,
    val routines: Int,
    val counters: Int,
    val graceDays: Int,
)

fun BackupFile.summary() = BackupSummary(exportedAt, impulseHabits.size, routines.size, counters.size, graceDays.size)

@Singleton
class BackupManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: BackupDao,
    private val preferences: UserPreferencesRepository,
    private val dates: LogicalDateProvider,
    private val reminders: ReminderScheduler,
    private val rollover: ImpulseRolloverUseCase,
    private val widgets: WidgetRefresher,
    private val backgroundWork: BackgroundWork,
) {

    suspend fun createBackup(): BackupFile = withContext(Dispatchers.IO) {
        val prefs = preferences.current()
        BackupMapping.toFile(
            db = DatabaseSnapshot(
                dao.habits(), dao.events(), dao.snapshots(), dao.routines(), dao.entries(),
                dao.counters(), dao.attempts(), dao.graceDays(), dao.reminders(),
            ),
            preferences = BackupPreferences(
                dayStartMinute = prefs.dayStart.toSecondOfDay() / 60,
                hapticsEnabled = prefs.hapticsEnabled,
                checkInEnabled = prefs.checkInEnabled,
                checkInMinute = prefs.checkInTime.toSecondOfDay() / 60,
            ),
            exportedAt = dates.now(),
            appVersion = appVersion(),
        )
    }

    /** Writes a full backup to a document the user created through SAF. */
    suspend fun exportTo(uri: Uri) {
        val text = BackupCodec.encode(createBackup())
        withContext(Dispatchers.IO) {
            val stream = context.contentResolver.openOutputStream(uri, "wt") ?: throw IOException("Cannot open $uri")
            stream.bufferedWriter().use { it.write(text) }
        }
    }

    /** Reads and validates a backup. Throws [BackupException] or [IOException]. */
    suspend fun read(uri: Uri): BackupFile = withContext(Dispatchers.IO) {
        val stream = context.contentResolver.openInputStream(uri) ?: throw IOException("Cannot open $uri")
        BackupCodec.decode(stream.bufferedReader().use { it.readText() })
    }

    /**
     * Replaces the whole database with [file] in one transaction, then rebuilds everything derived
     * from it: alarms, missing impulse score snapshots, widgets and the rollover job.
     */
    suspend fun restore(file: BackupFile) {
        cancelReminderAlarms()

        dao.replaceAll(BackupMapping.toSnapshot(file))
        with(file.preferences) {
            preferences.restorePortable(
                dayStart = LocalTime.ofSecondOfDay(dayStartMinute * 60L),
                haptics = hapticsEnabled,
                checkInEnabled = checkInEnabled,
                checkInTime = LocalTime.ofSecondOfDay(checkInMinute * 60L),
            )
        }
        reminders.rescheduleAll()
        rollover.closePendingDays()
        backgroundWork.rescheduleRollover()
        widgets.refreshAll()
    }

    /**
     * Factory reset: deletes all data and settings, and everything derived from them. Backup files
     * already written outside the app are kept, and auto-backup ends up off so that empty copies
     * never push them out. Not cancellable, so leaving the screen cannot leave it half done.
     */
    suspend fun eraseAll() = withContext(NonCancellable) {
        try {
            cancelReminderAlarms()
            dao.clearAll()
            val folderUri = preferences.current().autoBackup.folderUri
            preferences.clear()
            backgroundWork.syncAutoBackup(preferences.current().autoBackup)
            folderUri?.let {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                runCatching { context.contentResolver.releasePersistableUriPermission(it.toUri(), flags) }
            }
            NotificationManagerCompat.from(context).cancelAll()
        } finally {
            // Success: cancels the check-in alarm. Failure: re-arms the reminders that are still there.
            reminders.rescheduleAll()
        }
        backgroundWork.rescheduleRollover()
        widgets.refreshAll()
    }

    private suspend fun cancelReminderAlarms() {
        dao.reminders().mapNotNull { r ->
            r.impulseHabitId?.let(ReminderTarget::Impulse) ?: r.routineId?.let(ReminderTarget::Routine)
        }.distinct().forEach { reminders.clear(it) }
    }

    /** One rolling file per day in the chosen folder; keeps the newest [AutoBackupFiles.KEEP]. */
    suspend fun writeAutoBackup(): AutoBackupResult {
        val folderUri = preferences.current().autoBackup.folderUri
        val result = withContext(Dispatchers.IO) {
            val folder = folderUri?.let { DocumentFile.fromTreeUri(context, it.toUri()) }
            if (folder == null || !folder.isDirectory || !folder.canWrite()) return@withContext AutoBackupResult.FOLDER_UNAVAILABLE
            try {
                val name = AutoBackupFiles.nameFor(dates.today())
                val target = folder.findFile(name) ?: folder.createFile(MIME_JSON, name)
                    ?: return@withContext AutoBackupResult.WRITE_FAILED
                val stream = context.contentResolver.openOutputStream(target.uri, "wt")
                    ?: return@withContext AutoBackupResult.WRITE_FAILED
                val text = BackupCodec.encode(createBackup())
                stream.bufferedWriter().use { it.write(text) }

                val files = folder.listFiles().filter { it.isFile }
                val prune = AutoBackupFiles.toPrune(files.mapNotNull { it.name }).toSet()
                files.filter { it.name in prune }.forEach { it.delete() }
                AutoBackupResult.SUCCESS
            } catch (_: IOException) {
                AutoBackupResult.WRITE_FAILED
            } catch (_: SecurityException) {
                AutoBackupResult.FOLDER_UNAVAILABLE
            }
        }
        preferences.recordAutoBackup(dates.now(), result)
        return result
    }

    private fun appVersion(): String =
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "?"

    companion object {
        const val MIME_JSON = "application/json"
    }
}
