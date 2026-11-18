package com.forgis.ironhabits.notifications

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.forgis.ironhabits.MainActivity
import com.forgis.ironhabits.R
import com.forgis.ironhabits.data.local.entity.HabitEntity
import com.forgis.ironhabits.data.local.entity.HabitType
import com.forgis.ironhabits.data.local.entity.ReminderEntity

internal object ReminderNotification {
    private const val CHANNEL_ID = "habit_reminders"
    private const val CHANNEL_NAME = "Recordatorios"

    fun showGlobal(context: Context) {
        val manager = notificationManager(context) ?: return
        ensureChannel(context)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText("Tómate un momento para revisar tus hábitos.")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentIntent(context, AlarmScheduler.GLOBAL_REMINDER_REQUEST_CODE))
            .build()
        manager.notify(AlarmScheduler.GLOBAL_REMINDER_REQUEST_CODE, notification)
    }

    fun showUnified(context: Context, reminder: ReminderEntity, habit: HabitEntity?) {
        val manager = notificationManager(context) ?: return
        ensureChannel(context)
        val notificationId = "unified:${reminder.id}".hashCode()
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(habit?.name ?: reminder.title)
            .setContentText(reminder.note ?: "Es hora de revisar tu recordatorio.")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentIntent(context, notificationId))

        if (habit != null && habit.type != HabitType.ABSTINENCE) {
            builder.addAction(
                0,
                if (habit.type == HabitType.BOOLEAN) "Completar" else "+1",
                actionIntent(context, reminder, notificationId)
            )
        }
        manager.notify(notificationId, builder.build())
    }

    fun cancel(context: Context, notificationId: Int) {
        notificationManager(context)?.cancel(notificationId)
    }

    private fun notificationManager(context: Context): NotificationManagerCompat? {
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return null
        return NotificationManagerCompat.from(context)
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = android.app.NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                android.app.NotificationManager.IMPORTANCE_DEFAULT
            )
            context.getSystemService(android.app.NotificationManager::class.java)
                .createNotificationChannel(channel)
        }
    }

    private fun contentIntent(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun actionIntent(
        context: Context,
        reminder: ReminderEntity,
        notificationId: Int
    ): PendingIntent {
        val intent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = ACTION_COMPLETE
            data = Uri.parse("ironhabits://notification-action/${reminder.id}")
            putExtra(EXTRA_REMINDER_ID, reminder.id)
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
        }
        return PendingIntent.getBroadcast(
            context,
            "reminder-action:${reminder.id}".hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    const val ACTION_COMPLETE = "com.forgis.ironhabits.action.COMPLETE"
    const val EXTRA_REMINDER_ID = "reminder_id"
    const val EXTRA_NOTIFICATION_ID = "notification_id"
}
