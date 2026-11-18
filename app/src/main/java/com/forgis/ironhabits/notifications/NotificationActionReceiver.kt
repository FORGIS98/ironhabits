package com.forgis.ironhabits.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.forgis.ironhabits.data.datastore.SettingsDataStore
import com.forgis.ironhabits.data.local.AppDatabase
import com.forgis.ironhabits.data.local.entity.HabitLogEntity
import com.forgis.ironhabits.data.local.entity.HabitType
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
class NotificationActionReceiver : BroadcastReceiver() {
    @Inject lateinit var database: AppDatabase
    @Inject lateinit var settingsDataStore: SettingsDataStore
    @Inject lateinit var progressEvaluator: HabitProgressEvaluator

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ReminderNotification.ACTION_COMPLETE) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                applyAction(context, intent)
            } catch (exception: IllegalStateException) {
                Log.e(TAG, "Unable to apply reminder action", exception)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun applyAction(context: Context, intent: Intent) {
        val reminderId = intent.getLongExtra(ReminderNotification.EXTRA_REMINDER_ID, INVALID_ID)
        val reminder = database.reminderDao().getAllUnifiedReminders()
            .firstOrNull { it.id == reminderId } ?: return
        val habitId = reminder.habitId ?: return
        val habit = database.habitDao().getHabit(habitId) ?: return
        if (habit.isArchived || habit.type == HabitType.ABSTINENCE) return
        val settings = settingsDataStore.settings.first()
        val now = Instant.now()
        val today = now.toLogicalDate(settings.cutoffMinutes)
        val existing = database.habitDao().getLogForDate(habitId, today)
        val logs = database.habitDao().getLogsThroughDate(habitId, today)
        if (progressEvaluator.evaluate(habit, today, today, logs) in setOf(
                DayEvaluation.COMPLETED,
                DayEvaluation.NOT_DUE
            )
        ) {
            ReminderNotification.cancel(
                context,
                intent.getIntExtra(ReminderNotification.EXTRA_NOTIFICATION_ID, reminderId.hashCode())
            )
            return
        }
        val value = when (habit.type) {
            HabitType.BOOLEAN -> habit.targetValue
            HabitType.QUANTIFIABLE -> (existing?.currentValue ?: 0.0) + 1.0
            HabitType.ABSTINENCE -> return
        }
        database.habitDao().insertOrReplaceLog(
            HabitLogEntity(
                id = existing?.id ?: 0,
                habitId = habitId,
                logicalDate = today,
                currentValue = value,
                note = existing?.note,
                updatedAtUtc = now.toEpochMilli()
            )
        )
        ReminderNotification.cancel(
            context,
            intent.getIntExtra(ReminderNotification.EXTRA_NOTIFICATION_ID, reminderId.hashCode())
        )
    }

    private companion object {
        const val TAG = "IronHabitsAction"
        const val INVALID_ID = Long.MIN_VALUE
    }
}
