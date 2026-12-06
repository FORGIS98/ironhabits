package com.forgis.ironhabits.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationManagerCompat
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.forgis.ironhabits.data.backup.BackupException
import com.forgis.ironhabits.data.backup.BackupFile
import com.forgis.ironhabits.data.backup.BackupManager
import com.forgis.ironhabits.data.backup.BackupSummary
import com.forgis.ironhabits.data.backup.summary
import com.forgis.ironhabits.data.preferences.AutoBackupInterval
import com.forgis.ironhabits.data.preferences.AutoBackupResult
import com.forgis.ironhabits.data.preferences.AutoBackupSettings
import com.forgis.ironhabits.data.preferences.UserPreferencesRepository
import com.forgis.ironhabits.domain.impulse.ImpulseRolloverUseCase
import com.forgis.ironhabits.domain.reminder.ReminderScheduler
import com.forgis.ironhabits.domain.time.LogicalDateProvider
import com.forgis.ironhabits.widget.WidgetRefresher
import com.forgis.ironhabits.work.BackgroundWork
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.LocalTime
import javax.inject.Inject

/** One-shot feedback shown as a snackbar. */
sealed interface SettingsMessage {
    data object ExportDone : SettingsMessage
    data object ExportFailed : SettingsMessage
    data object RestoreDone : SettingsMessage
    data object RestoreFailed : SettingsMessage
    data object EraseDone : SettingsMessage
    data object EraseFailed : SettingsMessage
    data object NotABackup : SettingsMessage
    data class UnsupportedVersion(val version: Int) : SettingsMessage
    data class InvalidBackup(val issueCount: Int) : SettingsMessage
    data object ReadFailed : SettingsMessage
    data class AutoBackup(val result: AutoBackupResult) : SettingsMessage
}

data class SystemStatus(val notificationsAllowed: Boolean = true, val exactAlarmsAllowed: Boolean = true)

private data class Transient(
    val busy: Boolean = false,
    val pendingRestore: Pair<BackupFile, BackupSummary>? = null,
    val message: SettingsMessage? = null,
    val system: SystemStatus = SystemStatus(),
)

data class SettingsUiState(
    val dayStart: LocalTime,
    val hapticsEnabled: Boolean,
    val checkInEnabled: Boolean = false,
    val checkInTime: LocalTime = LocalTime.of(21, 0),
    val autoBackup: AutoBackupSettings = AutoBackupSettings(),
    /** Display name of the auto-backup folder, `null` when unset or no longer accessible. */
    val folderName: String? = null,
    val system: SystemStatus = SystemStatus(),
    val busy: Boolean = false,
    val pendingRestore: BackupSummary? = null,
    val message: SettingsMessage? = null,
    val exportFileName: String = "ironhabits-backup.json",
    val appVersion: String = "",
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferences: UserPreferencesRepository,
    private val backups: BackupManager,
    private val scheduler: ReminderScheduler,
    private val backgroundWork: BackgroundWork,
    private val rollover: ImpulseRolloverUseCase,
    private val widgets: WidgetRefresher,
    private val dates: LogicalDateProvider,
) : ViewModel() {

    private val transient = MutableStateFlow(Transient())
    private val appVersion = context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()

    val state: StateFlow<SettingsUiState> = combine(preferences.preferences, transient) { prefs, t ->
        SettingsUiState(
            dayStart = prefs.dayStart,
            hapticsEnabled = prefs.hapticsEnabled,
            checkInEnabled = prefs.checkInEnabled,
            checkInTime = prefs.checkInTime,
            autoBackup = prefs.autoBackup,
            folderName = prefs.autoBackup.folderUri?.let(::folderName),
            system = t.system,
            busy = t.busy,
            pendingRestore = t.pendingRestore?.second,
            message = t.message,
            exportFileName = "ironhabits-backup-${dates.today()}.json",
            appVersion = appVersion,
        )
    }.flowOn(Dispatchers.Default) // folderName() queries the documents provider
        .stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        preferences.preferences.value.let { SettingsUiState(it.dayStart, it.hapticsEnabled, appVersion = appVersion) },
    )

    /** Permissions can change in system settings while the app is in the background. */
    fun refreshSystemStatus() = transient.update {
        it.copy(
            system = SystemStatus(
                notificationsAllowed = NotificationManagerCompat.from(context).areNotificationsEnabled(),
                exactAlarmsAllowed = scheduler.exactAlarmsAllowed(),
            ),
        )
    }

    fun setDayStart(time: LocalTime) = launch {
        preferences.setDayStart(time)
        rollover.closePendingDays()
        backgroundWork.rescheduleRollover()
        widgets.refreshAll()
    }

    fun setHapticsEnabled(enabled: Boolean) = launch { preferences.setHapticsEnabled(enabled) }

    fun setCheckIn(enabled: Boolean, time: LocalTime = state.value.checkInTime) = launch {
        preferences.setCheckIn(enabled, time)
        scheduler.rescheduleAll()
    }

    /** Alarms armed while the exact-alarm permission was missing are re-armed as exact ones. */
    fun onPermissionsChanged() = launch {
        refreshSystemStatus()
        scheduler.rescheduleAll()
    }

    // --- Full backup ----------------------------------------------------------------------

    fun export(uri: Uri) = busy {
        val message = try {
            backups.exportTo(uri)
            SettingsMessage.ExportDone
        } catch (_: IOException) {
            SettingsMessage.ExportFailed
        }
        transient.update { it.copy(message = message) }
    }

    fun read(uri: Uri) = busy {
        try {
            val file = backups.read(uri)
            transient.update { it.copy(pendingRestore = file to file.summary()) }
        } catch (e: BackupException) {
            val message = when (e) {
                is BackupException.NotABackup -> SettingsMessage.NotABackup
                is BackupException.UnsupportedVersion -> SettingsMessage.UnsupportedVersion(e.version)
                is BackupException.Invalid -> {
                    android.util.Log.w(TAG, "Invalid backup:\n" + e.issues.joinToString("\n"))
                    SettingsMessage.InvalidBackup(e.issues.size)
                }
            }
            transient.update { it.copy(message = message) }
        } catch (_: IOException) {
            transient.update { it.copy(message = SettingsMessage.ReadFailed) }
        }
    }

    fun confirmRestore() {
        val file = transient.value.pendingRestore?.first ?: return
        transient.update { it.copy(pendingRestore = null) }
        busy {
            val message = try {
                backups.restore(file)
                SettingsMessage.RestoreDone
            } catch (e: IllegalStateException) {
                // A constraint violation aborts the transaction: the previous data is intact.
                android.util.Log.e(TAG, "Restore failed", e)
                SettingsMessage.RestoreFailed
            } catch (e: android.database.SQLException) {
                android.util.Log.e(TAG, "Restore failed", e)
                SettingsMessage.RestoreFailed
            }
            transient.update { it.copy(message = message) }
        }
    }

    fun cancelRestore() = transient.update { it.copy(pendingRestore = null) }

    /** Deletes all data and settings. The screen asks for confirmation first. */
    fun eraseAll() = busy {
        val message = try {
            backups.eraseAll()
            SettingsMessage.EraseDone
        } catch (e: android.database.SQLException) {
            android.util.Log.e(TAG, "Erase failed", e)
            SettingsMessage.EraseFailed
        }
        transient.update { it.copy(message = message) }
    }

    // --- Auto-backup ----------------------------------------------------------------------

    fun setBackupFolder(uri: Uri) = launch {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        val resolver = context.contentResolver
        preferences.current().autoBackup.folderUri?.let { old ->
            if (old != uri.toString()) {
                runCatching { resolver.releasePersistableUriPermission(old.toUri(), flags) }
            }
        }
        resolver.takePersistableUriPermission(uri, flags)
        preferences.setAutoBackupFolder(uri.toString())
        preferences.setAutoBackupEnabled(true)
        syncAutoBackup()
    }

    fun setAutoBackupEnabled(enabled: Boolean) = launch {
        preferences.setAutoBackupEnabled(enabled)
        syncAutoBackup()
    }

    fun setAutoBackupInterval(interval: AutoBackupInterval) = launch {
        preferences.setAutoBackupInterval(interval)
        syncAutoBackup()
    }

    fun backupNow() = busy {
        val result = backups.writeAutoBackup()
        transient.update { it.copy(message = SettingsMessage.AutoBackup(result)) }
    }

    fun consumeMessage() = transient.update { it.copy(message = null) }

    private suspend fun syncAutoBackup() = backgroundWork.syncAutoBackup(preferences.current().autoBackup)

    private fun folderName(uri: String): String? = runCatching {
        DocumentFile.fromTreeUri(context, uri.toUri())?.takeIf { it.canWrite() }?.name
    }.getOrNull()

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }

    private fun busy(block: suspend () -> Unit) {
        viewModelScope.launch {
            transient.update { it.copy(busy = true) }
            try {
                withContext(Dispatchers.Default) { block() }
            } finally {
                transient.update { it.copy(busy = false) }
            }
        }
    }

    private companion object {
        const val TAG = "Settings"
    }
}
