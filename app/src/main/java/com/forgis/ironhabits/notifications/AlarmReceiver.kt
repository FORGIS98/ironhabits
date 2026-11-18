package com.forgis.ironhabits.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import com.forgis.ironhabits.data.datastore.SettingsDataStore
import com.forgis.ironhabits.data.local.AppDatabase
import com.forgis.ironhabits.domain.model.DayEvaluation
import com.forgis.ironhabits.domain.usecase.HabitProgressEvaluator
import com.forgis.ironhabits.domain.util.toLogicalDate
import dagger.hilt.android.AndroidEntryPoint
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@AndroidEntryPoint
class AlarmReceiver : BroadcastReceiver() {
    @Inject lateinit var alarmScheduler: AlarmScheduler
    @Inject lateinit var database: AppDatabase
    @Inject lateinit var settingsDataStore: SettingsDataStore
    @Inject lateinit var progressEvaluator: HabitProgressEvaluator

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != AlarmScheduler.ACTION_FIRE_REMINDER) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                handleAlarm(context, intent.data)
            } catch (exception: IllegalStateException) {
                Log.e(TAG, "Unable to process reminder", exception)
            } catch (exception: SecurityException) {
                Log.e(TAG, "Android denied exact alarm or notification access", exception)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun handleAlarm(context: Context, uri: Uri?) {
        if (uri == AlarmScheduler.GLOBAL_REMINDER_URI) {
            ReminderNotification.showGlobal(context)
            scheduleNextGlobalAlarm()
            return
        }
        if (uri?.scheme != "ironhabits" || uri.host != "unified-reminder") {
            Log.w(TAG, "Ignoring malformed reminder alarm URI: $uri")
            return
        }
        val reminderId = uri.lastPathSegment?.toLongOrNull() ?: return
        val dao = database.reminderDao()
        val reminder = dao.getAllUnifiedReminders().firstOrNull { it.id == reminderId } ?: return
        if (!reminder.isEnabled) return

        if (reminder.isOneTime) {
            dao.insertUnifiedReminder(reminder.copy(isEnabled = false))
        } else {
            scheduleNextReminder(reminder)
        }

        val habit = reminder.habitId?.let { database.habitDao().getHabit(it) }
        if (reminder.habitId != null) {
            if (habit == null || habit.isArchived) return
            val settings = settingsDataStore.settings.first()
            val today = Instant.now().toLogicalDate(settings.cutoffMinutes)
            val logs = database.habitDao().getLogsThroughDate(habit.id, today)
            val status = progressEvaluator.evaluate(habit, today, today, logs)
            if (status in setOf(
                    DayEvaluation.COMPLETED,
                    DayEvaluation.SHIELD_ACTIVE,
                    DayEvaluation.NOT_DUE,
                    DayEvaluation.NOT_APPLICABLE
                )
            ) return
        }
        ReminderNotification.showUnified(context, reminder, habit)
    }

    private suspend fun scheduleNextReminder(reminder: com.forgis.ironhabits.data.local.entity.ReminderEntity) {
        try {
            alarmScheduler.scheduleReminder(reminder)
        } catch (exception: IllegalStateException) {
            Log.e(TAG, "Exact alarm access is required to reschedule reminder ${reminder.id}", exception)
        } catch (exception: SecurityException) {
            Log.e(TAG, "Android denied rescheduling reminder ${reminder.id}", exception)
        }
    }

    private suspend fun scheduleNextGlobalAlarm() {
        try {
            alarmScheduler.scheduleGlobalReminder()
        } catch (exception: IllegalStateException) {
            Log.e(TAG, "Exact alarm access is required to reschedule the global reminder", exception)
        } catch (exception: SecurityException) {
            Log.e(TAG, "Android denied rescheduling the global reminder", exception)
        }
    }

    private companion object {
        const val TAG = "IronHabitsAlarm"
    }
}
