package com.forgis.ironhabits.work

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.forgis.ironhabits.data.backup.BackupManager
import com.forgis.ironhabits.data.preferences.AutoBackupResult
import com.forgis.ironhabits.domain.impulse.ImpulseRolloverUseCase
import com.forgis.ironhabits.widget.WidgetRefresher
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/** Closes the logical day that just ended and refreshes widgets, then re-arms itself. */
@HiltWorker
class RolloverWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val rollover: ImpulseRolloverUseCase,
    private val widgets: WidgetRefresher,
    private val backgroundWork: BackgroundWork,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        try {
            rollover.closePendingDays()
            widgets.refreshAll()
        } finally {
            backgroundWork.chainNextRollover()
        }
        return Result.success()
    }
}

/** Writes the periodic JSON backup into the user's SAF folder. */
@HiltWorker
class AutoBackupWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val backups: BackupManager,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = when (backups.writeAutoBackup()) {
        AutoBackupResult.SUCCESS -> Result.success()
        // A revoked or deleted folder will not fix itself: wait for the next period.
        AutoBackupResult.FOLDER_UNAVAILABLE -> Result.failure()
        AutoBackupResult.WRITE_FAILED -> if (runAttemptCount < MAX_RETRIES) Result.retry() else Result.failure()
    }

    private companion object {
        const val MAX_RETRIES = 3
    }
}
