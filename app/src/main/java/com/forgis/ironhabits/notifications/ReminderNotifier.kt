package com.forgis.ironhabits.notifications

import android.Manifest
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.forgis.ironhabits.MainActivity
import com.forgis.ironhabits.R
import com.forgis.ironhabits.domain.impulse.DailyImpulseCount
import com.forgis.ironhabits.domain.impulse.ImpulseDirection
import com.forgis.ironhabits.domain.impulse.ImpulsePolarity
import com.forgis.ironhabits.domain.impulse.ImpulseRepository
import com.forgis.ironhabits.domain.reminder.Reminder
import com.forgis.ironhabits.domain.reminder.ReminderTarget
import com.forgis.ironhabits.domain.routine.DayRequirement
import com.forgis.ironhabits.domain.routine.DayStatus
import com.forgis.ironhabits.domain.routine.ObserveRoutineHistoryUseCase
import com.forgis.ironhabits.domain.routine.RoutineHistory
import com.forgis.ironhabits.domain.time.LogicalDateProvider
import com.forgis.ironhabits.ui.format.routineProgressText
import com.forgis.ironhabits.ui.theme.IronPalette
import androidx.compose.ui.graphics.toArgb
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/** What the evening check-in should say, derived from today's routine history. */
sealed interface CheckInContent {
    data class Pending(val names: List<String>) : CheckInContent
    data object AllDone : CheckInContent
    data object NothingScheduled : CheckInContent

    companion object {
        fun from(history: RoutineHistory): CheckInContent {
            val today = history.timelines.mapNotNull { t -> t.on(history.today)?.let { t.routine to it } }
            val required = today.filter { (_, r) -> r.requirement == DayRequirement.REQUIRED }
            val pending = required.filter { (_, r) -> r.status != DayStatus.COMPLETED }
            return when {
                pending.isNotEmpty() -> Pending(pending.map { it.first.name })
                required.isNotEmpty() -> AllDone
                else -> NothingScheduled
            }
        }
    }
}

/** Builds and posts reminder, routine and check-in notifications. */
@Singleton
class ReminderNotifier @Inject constructor(
    @ApplicationContext private val context: Context,
    private val impulses: ImpulseRepository,
    private val history: ObserveRoutineHistoryUseCase,
    private val dates: LogicalDateProvider,
) {
    private val res get() = context.resources

    suspend fun showReminder(reminder: Reminder) = when (val target = reminder.target) {
        is ReminderTarget.Impulse -> showImpulse(target.habitId, silent = false)
        is ReminderTarget.Routine -> showRoutine(target.routineId)
    }

    /** Also used to refresh the counts after a `+1` action (silently). */
    suspend fun showImpulse(habitId: Long, silent: Boolean) {
        val habit = impulses.getHabit(habitId) ?: return
        val today = dates.today()
        val count = impulses.getDailyCounts(habitId, today, today)[today] ?: DailyImpulseCount.EMPTY
        val builder = base(NotificationChannels.REMINDERS, R.drawable.ic_bolt)
            .setContentTitle(habit.name)
            .setContentText(res.getString(R.string.notif_impulse_body, count.positive, count.negative))
            .setOnlyAlertOnce(silent)
        if (habit.polarity != ImpulsePolarity.NEGATIVE_ONLY) {
            builder.addAction(0, res.getString(R.string.notif_action_plus_one), tapAction(habitId, ImpulseDirection.POSITIVE))
        }
        if (habit.polarity != ImpulsePolarity.POSITIVE_ONLY) {
            builder.addAction(0, res.getString(R.string.notif_action_minus_one), tapAction(habitId, ImpulseDirection.NEGATIVE))
        }
        post(TAG_IMPULSE, habitId, builder.build())
    }

    /** Skipped when the routine is not due today or is already completed. */
    private suspend fun showRoutine(routineId: Long) {
        val today = dates.today()
        val timeline = history(today).first().timelines.firstOrNull { it.routine.id == routineId } ?: return
        val result = timeline.on(today) ?: return
        if (result.requirement != DayRequirement.REQUIRED || result.status == DayStatus.COMPLETED) return
        val routine = timeline.routine
        val body = if (result.value > 0) {
            res.getString(R.string.notif_routine_progress, res.routineProgressText(routine, result.value))
        } else {
            res.getString(R.string.notif_routine_due)
        }
        val notification = base(NotificationChannels.REMINDERS, R.drawable.ic_checklist)
            .setContentTitle(routine.name)
            .setContentText(body)
            .addAction(0, res.getString(R.string.notif_action_complete), completeAction(routineId))
            .build()
        post(TAG_ROUTINE, routineId, notification)
    }

    suspend fun showCheckIn() {
        val body = when (val content = CheckInContent.from(history(dates.today()).first())) {
            is CheckInContent.Pending -> res.getQuantityString(
                R.plurals.notif_check_in_pending, content.names.size, content.names.size, content.names.joinToString(", "),
            )
            CheckInContent.AllDone -> res.getString(R.string.notif_check_in_all_done)
            CheckInContent.NothingScheduled -> res.getString(R.string.notif_check_in_impulses)
        }
        val notification = base(NotificationChannels.CHECK_IN, R.drawable.ic_checklist)
            .setContentTitle(res.getString(R.string.notif_check_in_title))
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .build()
        post(TAG_CHECK_IN, 0, notification)
    }

    fun cancelRoutine(routineId: Long) = NotificationManagerCompat.from(context).cancel(TAG_ROUTINE, routineId.toInt())

    private fun base(channel: String, icon: Int) = NotificationCompat.Builder(context, channel)
        .setSmallIcon(icon)
        .setColor(IronPalette.Accent.toArgb())
        .setAutoCancel(true)
        .setCategory(NotificationCompat.CATEGORY_REMINDER)
        .setContentIntent(openApp())

    private fun post(tag: String, id: Long, notification: Notification) {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted) return
        NotificationManagerCompat.from(context).notify(tag, id.toInt(), notification)
    }

    private fun openApp(): PendingIntent = PendingIntent.getActivity(
        context, 0,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_IMMUTABLE,
    )

    private fun tapAction(habitId: Long, direction: ImpulseDirection) = actionIntent(
        NotificationActionReceiver.ACTION_IMPULSE_TAP, "ironhabits://impulse/$habitId/${direction.name}",
    ) {
        putExtra(NotificationActionReceiver.EXTRA_ID, habitId)
        putExtra(NotificationActionReceiver.EXTRA_DIRECTION, direction.name)
    }

    private fun completeAction(routineId: Long) = actionIntent(
        NotificationActionReceiver.ACTION_ROUTINE_COMPLETE, "ironhabits://routine/$routineId",
    ) { putExtra(NotificationActionReceiver.EXTRA_ID, routineId) }

    private fun actionIntent(action: String, data: String, extras: Intent.() -> Unit): PendingIntent {
        val intent = Intent(context, NotificationActionReceiver::class.java).setAction(action).setData(data.toUri()).apply(extras)
        return PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private companion object {
        const val TAG_IMPULSE = "impulse"
        const val TAG_ROUTINE = "routine"
        const val TAG_CHECK_IN = "check_in"
    }
}
