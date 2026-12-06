package com.forgis.ironhabits.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.forgis.ironhabits.data.preferences.AutoBackupSettings
import com.forgis.ironhabits.data.preferences.UserPreferencesRepository
import com.forgis.ironhabits.domain.time.LogicalDateProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Duration
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * WorkManager jobs:
 * - **Rollover**: a one-shot job armed for just after the next logical day boundary. It closes the
 *   day (impulse score snapshots), refreshes widgets and re-arms itself, so it follows day-start changes and
 *   DST without drifting like a 24 h periodic job would.
 * - **Auto-backup**: periodic JSON export into the SAF folder chosen by the user.
 */
@Singleton
class BackgroundWork @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dates: LogicalDateProvider,
    private val preferences: UserPreferencesRepository,
) {
    private val workManager get() = WorkManager.getInstance(context)

    /** Idempotent: keeps already-scheduled jobs untouched. Called at app start and after boot. */
    suspend fun ensureScheduled() {
        scheduleRollover(ExistingWorkPolicy.KEEP)
        syncAutoBackup(preferences.current().autoBackup, ExistingPeriodicWorkPolicy.KEEP)
    }

    /** Re-arms the rollover after the day-start setting changed. */
    fun rescheduleRollover() = scheduleRollover(ExistingWorkPolicy.REPLACE)

    /** Called by the rollover job itself: appending avoids cancelling the job that is running. */
    internal fun chainNextRollover() = scheduleRollover(ExistingWorkPolicy.APPEND_OR_REPLACE)

    fun syncAutoBackup(settings: AutoBackupSettings, policy: ExistingPeriodicWorkPolicy = ExistingPeriodicWorkPolicy.UPDATE) {
        if (!settings.enabled || settings.folderUri == null) {
            workManager.cancelUniqueWork(AUTO_BACKUP)
            return
        }
        val request = PeriodicWorkRequestBuilder<AutoBackupWorker>(settings.interval.days, TimeUnit.DAYS)
            .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
            .build()
        workManager.enqueueUniquePeriodicWork(AUTO_BACKUP, policy, request)
    }

    private fun scheduleRollover(policy: ExistingWorkPolicy) {
        val delay = Duration.between(dates.now(), dates.nextBoundary()).plus(ROLLOVER_MARGIN)
        val request = OneTimeWorkRequestBuilder<RolloverWorker>()
            .setInitialDelay(delay.toMillis().coerceAtLeast(0), TimeUnit.MILLISECONDS)
            .build()
        workManager.enqueueUniqueWork(ROLLOVER, policy, request)
    }

    private companion object {
        const val ROLLOVER = "daily_rollover"
        const val AUTO_BACKUP = "auto_backup"
        val ROLLOVER_MARGIN: Duration = Duration.ofMinutes(1)
    }
}
