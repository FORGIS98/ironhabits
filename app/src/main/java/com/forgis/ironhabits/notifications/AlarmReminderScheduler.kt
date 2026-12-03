package com.forgis.ironhabits.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import com.forgis.ironhabits.data.preferences.UserPreferencesRepository
import com.forgis.ironhabits.domain.reminder.Reminder
import com.forgis.ironhabits.domain.reminder.ReminderDraft
import com.forgis.ironhabits.domain.reminder.ReminderRepository
import com.forgis.ironhabits.domain.reminder.ReminderScheduler
import com.forgis.ironhabits.domain.reminder.ReminderTarget
import com.forgis.ironhabits.domain.reminder.ReminderTimes
import com.forgis.ironhabits.domain.time.TimeSource
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZonedDateTime
import javax.inject.Inject
import javax.inject.Singleton

/**
 * One-shot [AlarmManager] alarm per reminder, re-armed for the next occurrence each time it
 * fires. Exact alarms are used when the user allowed them; otherwise the OS may defer the
 * alarm by a few minutes (inexact, but still delivered in Doze).
 */
@Singleton
class AlarmReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val reminders: ReminderRepository,
    private val preferences: UserPreferencesRepository,
    private val time: TimeSource,
) : ReminderScheduler {

    private val alarms: AlarmManager = context.getSystemService(AlarmManager::class.java)

    override suspend fun replace(target: ReminderTarget, drafts: List<ReminderDraft>) {
        reminders.getFor(target).forEach { cancel(reminderIntent(it.id)) }
        reminders.replaceFor(target, drafts).forEach(::schedule)
    }

    override suspend fun clear(target: ReminderTarget) {
        reminders.getFor(target).forEach { cancel(reminderIntent(it.id)) }
    }

    override suspend fun rescheduleAll() {
        reminders.getEnabled().forEach(::schedule)
        scheduleCheckIn()
    }

    override fun exactAlarmsAllowed(): Boolean = alarms.canScheduleExactAlarms()

    /** Arms the next occurrence of [reminder] (or cancels it when disabled). */
    fun schedule(reminder: Reminder) {
        val intent = reminderIntent(reminder.id)
        if (!reminder.enabled) return cancel(intent)
        val next = ReminderTimes.nextTrigger(now(), reminder.time, reminder.days) ?: return cancel(intent)
        set(next.toInstant(), intent)
    }

    suspend fun scheduleCheckIn() {
        val prefs = preferences.current()
        val intent = checkInIntent()
        if (!prefs.checkInEnabled) return cancel(intent)
        val next = ReminderTimes.nextTrigger(now(), prefs.checkInTime, DayOfWeek.entries.toSet()) ?: return
        set(next.toInstant(), intent)
    }

    private fun now(): ZonedDateTime = ZonedDateTime.ofInstant(time.now(), time.zone())

    private fun set(at: Instant, intent: PendingIntent) {
        val millis = at.toEpochMilli()
        if (alarms.canScheduleExactAlarms()) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, intent)
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, intent)
        }
    }

    private fun cancel(intent: PendingIntent) {
        alarms.cancel(intent)
        intent.cancel()
    }

    // A distinct data URI per alarm keeps PendingIntents apart without juggling request codes.
    private fun reminderIntent(id: Long) = broadcast(ReminderReceiver.ACTION_REMINDER, "ironhabits://reminder/$id") {
        putExtra(ReminderReceiver.EXTRA_REMINDER_ID, id)
    }

    private fun checkInIntent() = broadcast(ReminderReceiver.ACTION_CHECK_IN, "ironhabits://check-in")

    private fun broadcast(action: String, data: String, extras: Intent.() -> Unit = {}): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).setAction(action).setData(data.toUri()).apply(extras)
        return PendingIntent.getBroadcast(
            context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
