package com.forgis.ironhabits.domain.reminder

import kotlinx.coroutines.flow.Flow
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.ZonedDateTime

/** What a per-habit reminder points at. */
sealed interface ReminderTarget {
    data class Impulse(val habitId: Long) : ReminderTarget
    data class Routine(val routineId: Long) : ReminderTarget
}

data class Reminder(
    val id: Long,
    val target: ReminderTarget,
    /** Local wall-clock time. Reminders follow the clock, not the logical day. */
    val time: LocalTime,
    val days: Set<DayOfWeek>,
    val enabled: Boolean,
)

/** Editable reminder, before it is persisted. */
data class ReminderDraft(
    val time: LocalTime,
    val days: Set<DayOfWeek> = DayOfWeek.entries.toSet(),
    val enabled: Boolean = true,
)

fun Reminder.toDraft() = ReminderDraft(time, days, enabled)

interface ReminderRepository {
    fun observeFor(target: ReminderTarget): Flow<List<Reminder>>
    suspend fun getFor(target: ReminderTarget): List<Reminder>
    suspend fun get(id: Long): Reminder?
    suspend fun getEnabled(): List<Reminder>

    /** Replaces every reminder of [target] with [drafts] atomically. Returns the stored reminders. */
    suspend fun replaceFor(target: ReminderTarget, drafts: List<ReminderDraft>): List<Reminder>
}

/**
 * Keeps OS alarms in sync with stored reminders and the global daily check-in.
 * Persisting through this interface (not the repository) guarantees no orphan or missing alarms.
 */
interface ReminderScheduler {
    suspend fun replace(target: ReminderTarget, drafts: List<ReminderDraft>)

    /** Cancels the alarms of [target]; call before deleting the habit (rows cascade). */
    suspend fun clear(target: ReminderTarget)

    /** Re-arms every enabled reminder and the check-in (boot, time zone change, restore...). */
    suspend fun rescheduleAll()

    /** Whether alarms fire at the exact minute (otherwise the OS may batch them a few minutes). */
    fun exactAlarmsAllowed(): Boolean
}

object ReminderTimes {

    /**
     * First instant strictly after [after] that falls on one of [days] at [time] (local zone of
     * [after]). A time that does not exist because of a DST gap is shifted forward by the gap.
     * Returns `null` when [days] is empty.
     */
    fun nextTrigger(after: ZonedDateTime, time: LocalTime, days: Set<DayOfWeek>): ZonedDateTime? {
        if (days.isEmpty()) return null
        val start = after.toLocalDate()
        for (offset in 0L..7L) {
            val date = start.plusDays(offset)
            if (date.dayOfWeek !in days) continue
            val candidate = ZonedDateTime.of(date, time, after.zone)
            if (candidate.isAfter(after)) return candidate
        }
        return null
    }
}
