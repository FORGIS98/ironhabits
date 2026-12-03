package com.forgis.ironhabits.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import com.forgis.ironhabits.R

object NotificationChannels {
    const val REMINDERS = "reminders"
    const val CHECK_IN = "check_in"

    fun register(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannels(
            listOf(
                NotificationChannel(REMINDERS, context.getString(R.string.channel_reminders), NotificationManager.IMPORTANCE_DEFAULT)
                    .apply { description = context.getString(R.string.channel_reminders_desc) },
                NotificationChannel(CHECK_IN, context.getString(R.string.channel_check_in), NotificationManager.IMPORTANCE_DEFAULT)
                    .apply { description = context.getString(R.string.channel_check_in_desc) },
            ),
        )
    }
}
