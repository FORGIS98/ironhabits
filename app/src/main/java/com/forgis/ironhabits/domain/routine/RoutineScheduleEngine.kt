package com.forgis.ironhabits.domain.routine

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.NavigableSet
import java.util.TreeSet

/** Decides which days a routine is due on. Pure and stateless. */
object RoutineScheduleEngine {

    /**
     * @param completions every date on which the routine reached ≥ 100 %. Only needed for
     * [Recurrence.EveryNDays]; must include at least the last completion before [date].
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
            is Recurrence.EveryNDays -> {
                val anchor = completions.lower(date)
                if (anchor == null || ChronoUnit.DAYS.between(anchor, date) >= rec.n) {
                    DayRequirement.REQUIRED
                } else {
                    DayRequirement.REST
                }
            }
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
            is Recurrence.EveryNDays -> {
                val anchor = completions.lower(from)
                val due = anchor?.plusDays(rec.n.toLong()) ?: from
                maxOf(due, from)
            }
        }
    }

    fun completionsOf(values: Map<LocalDate, Double>, target: Double): TreeSet<LocalDate> =
        values.filterTo(LinkedHashMap()) { (_, v) -> CompletionEvaluator.isCompleted(v, target) }
            .keys.toCollection(TreeSet())
}
