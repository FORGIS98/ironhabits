package com.forgis.ironhabits.domain.routine

import java.time.LocalDate
import java.util.NavigableSet
import java.util.TreeSet

/** Decides which days a routine is due on. Pure and stateless. */
object RoutineScheduleEngine {

    /**
     * @param completions every date on which the routine reached ≥ 100 %. Only needed for
     * [Recurrence.EveryNDays]; must cover at least the N−1 days before [date].
     */
    fun requirementOn(
        date: LocalDate,
        schedule: RoutineSchedule,
        completions: NavigableSet<LocalDate>,
        graceDays: Set<LocalDate>,
    ): DayRequirement = when {
        date < schedule.startDate -> DayRequirement.BEFORE_START
        date in graceDays -> DayRequirement.EXEMPT
        else -> when (val rec = schedule.recurrence) {
            Recurrence.Daily -> DayRequirement.REQUIRED
            is Recurrence.WeeklyDays ->
                if (date.dayOfWeek in rec.days) DayRequirement.REQUIRED else DayRequirement.NOT_SCHEDULED
            is Recurrence.EveryNDays ->
                if (completionsBefore(date, rec, completions) < rec.times) DayRequirement.REQUIRED else DayRequirement.REST
        }
    }

    /**
     * Next date on or after [from] that is due according to the schedule alone (grace days are
     * ignored). Returns `from` when the routine is overdue.
     */
    fun nextDueDate(
        from: LocalDate,
        schedule: RoutineSchedule,
        completions: NavigableSet<LocalDate>,
    ): LocalDate {
        if (from < schedule.startDate) return nextDueDate(schedule.startDate, schedule, completions)
        return when (val rec = schedule.recurrence) {
            Recurrence.Daily -> from
            is Recurrence.WeeklyDays ->
                generateSequence(from) { it.plusDays(1) }.first { it.dayOfWeek in rec.days }
            is Recurrence.EveryNDays ->
                // Only past completions are known, so the count can only drop as days advance:
                // at the latest, `from + n - 1` has an empty look-back window and is due.
                generateSequence(from) { it.plusDays(1) }
                    .first { completionsBefore(it, rec, completions) < rec.times }
        }
    }

    /** Completions in the N−1 days before [date] (the rolling window ending on [date], minus [date]). */
    private fun completionsBefore(date: LocalDate, rec: Recurrence.EveryNDays, completions: NavigableSet<LocalDate>): Int =
        completions.subSet(date.minusDays(rec.n - 1L), true, date, false).size

    fun completionsOf(values: Map<LocalDate, Double>, target: Double): TreeSet<LocalDate> =
        values.filterTo(LinkedHashMap()) { (_, v) -> CompletionEvaluator.isCompleted(v, target) }
            .keys.toCollection(TreeSet())
}
