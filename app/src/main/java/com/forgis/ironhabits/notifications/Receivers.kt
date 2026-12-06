package com.forgis.ironhabits.notifications

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.forgis.ironhabits.domain.impulse.ImpulseDirection
import com.forgis.ironhabits.domain.impulse.ImpulseRepository
import com.forgis.ironhabits.domain.impulse.ImpulseRolloverUseCase
import com.forgis.ironhabits.domain.reminder.ReminderRepository
import com.forgis.ironhabits.domain.routine.RoutineRepository
import com.forgis.ironhabits.domain.time.LogicalDateProvider
import com.forgis.ironhabits.widget.WidgetRefresher
import com.forgis.ironhabits.work.BackgroundWork
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Dependencies for receivers (resolved explicitly instead of field injection). */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface ReceiverEntryPoint {
    fun scheduler(): AlarmReminderScheduler
    fun notifier(): ReminderNotifier
    fun reminders(): ReminderRepository
    fun impulses(): ImpulseRepository
    fun rollover(): ImpulseRolloverUseCase
    fun routines(): RoutineRepository
    fun dates(): LogicalDateProvider
    fun widgets(): WidgetRefresher
    fun backgroundWork(): BackgroundWork
}

private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

/** Runs [block] off the main thread while keeping the broadcast alive until it finishes. */
private fun BroadcastReceiver.runAsync(context: Context, block: suspend ReceiverEntryPoint.() -> Unit) {
    val pending = goAsync()
    val deps = EntryPointAccessors.fromApplication(context.applicationContext, ReceiverEntryPoint::class.java)
    receiverScope.launch {
        try {
            deps.block()
        } finally {
            pending.finish()
        }
    }
}

/** Fired by AlarmManager: shows the notification and arms the next occurrence. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_REMINDER -> runAsync(context) {
                val reminder = reminders().get(intent.getLongExtra(EXTRA_REMINDER_ID, -1)) ?: return@runAsync
                if (!reminder.enabled) return@runAsync
                notifier().showReminder(reminder)
                scheduler().schedule(reminder)
            }
            ACTION_CHECK_IN -> runAsync(context) {
                notifier().showCheckIn()
                scheduler().scheduleCheckIn()
            }
        }
    }

    companion object {
        const val ACTION_REMINDER = "com.forgis.ironhabits.action.REMINDER"
        const val ACTION_CHECK_IN = "com.forgis.ironhabits.action.CHECK_IN"
        const val EXTRA_REMINDER_ID = "reminder_id"
    }
}

/** Quick actions from notifications: `+1` / `−1` on an impulse and "Completar" on a routine. */
class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(EXTRA_ID, -1)
        if (id < 0) return
        when (intent.action) {
            ACTION_IMPULSE_TAP -> runAsync(context) {
                val direction = ImpulseDirection.entries.firstOrNull { it.name == intent.getStringExtra(EXTRA_DIRECTION) }
                    ?: return@runAsync
                impulses().getHabit(id) ?: return@runAsync
                rollover().closePendingDays()
                impulses().recordTap(id, direction)
                notifier().showImpulse(id, silent = true)
                widgets().refreshAll()
            }
            ACTION_ROUTINE_COMPLETE -> runAsync(context) {
                val routine = routines().getRoutine(id) ?: return@runAsync
                val today = dates().today()
                routines().setValue(id, today, routine.targetValue.coerceAtLeast(currentValue(id, today)))
                notifier().cancelRoutine(id)
            }
        }
    }

    private suspend fun ReceiverEntryPoint.currentValue(id: Long, date: java.time.LocalDate): Double =
        routines().observeValue(id, date).first()

    companion object {
        const val ACTION_IMPULSE_TAP = "com.forgis.ironhabits.action.IMPULSE_TAP"
        const val ACTION_ROUTINE_COMPLETE = "com.forgis.ironhabits.action.ROUTINE_COMPLETE"
        const val EXTRA_ID = "id"
        const val EXTRA_DIRECTION = "direction"
    }
}

/**
 * Alarms do not survive a reboot and are anchored to wall-clock time, so they are re-armed after
 * boot, app updates, clock / time-zone changes and when the exact-alarm permission is granted.
 */
class SystemEventsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in HANDLED) return
        runAsync(context) {
            scheduler().rescheduleAll()
            backgroundWork().ensureScheduled()
        }
    }

    private companion object {
        val HANDLED = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
        )
    }
}
