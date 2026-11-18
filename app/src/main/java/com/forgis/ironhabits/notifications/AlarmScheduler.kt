package com.forgis.ironhabits.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.getSystemService
import com.forgis.ironhabits.data.datastore.SettingsDataStore
import com.forgis.ironhabits.data.local.dao.ReminderDao
import com.forgis.ironhabits.data.local.entity.ReminderEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

@Singleton
class AlarmScheduler @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val reminderDao: ReminderDao,
    private val settingsDataStore: SettingsDataStore
) {
    private val alarmManager: AlarmManager =
        requireNotNull(context.getSystemService<AlarmManager>())

    suspend fun scheduleReminder(reminder: ReminderEntity) {
        if (!reminder.isEnabled) {
            cancelReminder(reminder)
            return
        }

        val now = Instant.now()
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val trigger = if (reminder.isOneTime) {
            val date = requireNotNull(reminder.triggerDate) {
                "A one-time reminder must have a trigger date"
            }
            date.atTime(reminder.hour, reminder.minute).atZone(zone).toInstant()
                .takeIf { it.isAfter(now) }
        } else {
            (0..7).asSequence()
                .map { today.plusDays(it.toLong()) }
                .firstOrNull { date ->
                    reminder.daysOfWeekMask and (1 shl (date.dayOfWeek.value - 1)) != 0 &&
                        date.atTime(reminder.hour, reminder.minute).atZone(zone).toInstant().isAfter(now)
                }
                ?.atTime(reminder.hour, reminder.minute)
                ?.atZone(zone)
                ?.toInstant()
        } ?: run {
            cancelReminder(reminder)
            return
        }
        requireExactAlarmPermission()
        alarmManager.setExactAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            trigger.toEpochMilli(),
            reminderPendingIntent(reminder)
        )
    }

    fun cancelReminder(reminder: ReminderEntity) {
        alarmManager.cancel(reminderPendingIntent(reminder))
    }

    fun canScheduleExactAlarms(): Boolean = alarmManager.canScheduleExactAlarms()

    suspend fun scheduleGlobalReminder() {
        val global = settingsDataStore.settings.first().globalReminder
        if (!global.isEnabled) {
            alarmManager.cancel(globalReminderPendingIntent())
            return
        }
        val now = Instant.now()
        val zone = ZoneId.systemDefault()
        var trigger = LocalDate.now(zone).atTime(global.hour, global.minute).atZone(zone).toInstant()
        if (!trigger.isAfter(now)) {
            trigger = trigger.atZone(zone).toLocalDate().plusDays(1)
                .atTime(global.hour, global.minute).atZone(zone).toInstant()
        }
        requireExactAlarmPermission()
        alarmManager.setExactAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            trigger.toEpochMilli(),
            globalReminderPendingIntent()
        )
    }

    suspend fun scheduleAll() {
        for (reminder in reminderDao.getAllUnifiedReminders()) {
            scheduleReminder(reminder)
        }
        scheduleGlobalReminder()
    }

    private fun requireExactAlarmPermission() {
        check(alarmManager.canScheduleExactAlarms()) {
            "Exact alarm access is not granted; enable it in Android system settings"
        }
    }

    private fun reminderPendingIntent(reminder: ReminderEntity): PendingIntent {
        val data = Uri.parse("ironhabits://unified-reminder/${reminder.id}")
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_FIRE_REMINDER
            this.data = data
        }
        return PendingIntent.getBroadcast(
            context,
            "unified:${reminder.id}".hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun globalReminderPendingIntent(): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_FIRE_REMINDER
            data = GLOBAL_REMINDER_URI
        }
        return PendingIntent.getBroadcast(
            context,
            GLOBAL_REMINDER_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        const val ACTION_FIRE_REMINDER = "com.forgis.ironhabits.action.FIRE_REMINDER"
        const val GLOBAL_REMINDER_REQUEST_CODE = 271828
        val GLOBAL_REMINDER_URI: Uri = Uri.parse("ironhabits://reminder/global")
    }
}
