package com.forgis.ironhabits.domain.routine

import java.time.LocalDate

/** Combines schedule + progress into per-day results, streaks and calendar aggregates. */
object RoutineHistoryEngine {

    /**
     * Evaluates every day in `[from, min(toInclusive, today)]`.
     *
     * @param values progress per logical date. For every-N-days routines it must reach back at
     * least `n - 1` days before [from] so the rolling window of the first days is complete.
     * @param today current logical date: that day is evaluated as still open.
     */
    fun evaluate(
        schedule: RoutineSchedule,
        from: LocalDate,
        toInclusive: LocalDate,
        values: Map<LocalDate, Double>,
        graceDays: Set<LocalDate>,
        today: LocalDate,
    ): List<RoutineDayResult> {
        val end = minOf(toInclusive, today)
        if (from > end) return emptyList()
        val completions = RoutineScheduleEngine.completionsOf(values, schedule.targetValue)
        val result = ArrayList<RoutineDayResult>()
        var day = from
        while (day <= end) {
            val requirement = RoutineScheduleEngine.requirementOn(day, schedule, completions, graceDays)
            val value = values[day] ?: 0.0
            result += RoutineDayResult(
                date = day,
                requirement = requirement,
                value = value,
                ratio = CompletionEvaluator.ratio(value, schedule.targetValue),
                status = CompletionEvaluator.status(
                    requirement = requirement,
                    value = value,
                    target = schedule.targetValue,
                    isClosed = day < today,
                ),
            )
            day = day.plusDays(1)
        }
        return result
    }
}

data class Streaks(val current: Int, val best: Int)

/**
 * Streak rules: COMPLETED extends the streak; PARTIAL and FAILED break it; NOT_APPLICABLE and
 * PENDING (today, still open) are transparent.
 */
object StreakCalculator {

    fun compute(resultsAscending: List<RoutineDayResult>): Streaks {
        var best = 0
        var run = 0
        for (r in resultsAscending) {
            when (r.status) {
                DayStatus.COMPLETED -> { run++; best = maxOf(best, run) }
                DayStatus.PARTIAL, DayStatus.FAILED -> run = 0
                DayStatus.PENDING, DayStatus.NOT_APPLICABLE -> Unit
            }
        }
        // `run` is the streak still alive at the end of the list, i.e. the current streak.
        return Streaks(current = run, best = best)
    }
}

/** Colour of a day in the global calendar. */
enum class DayAggregate {
    /** All required routines completed → green. */
    ALL_COMPLETED,

    /** At least one completed or partial, but not all → amber. */
    PARTIAL,

    /** Every required routine failed (≤ 25 %) → red. */
    FAILED,

    /** Today, with required routines still pending and none failed yet. */
    IN_PROGRESS,

    /** Nothing was required (or grace day) → dark. */
    NONE,
}

object DayAggregator {

    /** @param results one entry per routine for the same logical date. */
    fun aggregate(results: Collection<RoutineDayResult>): DayAggregate {
        val required = results.filter { it.requirement == DayRequirement.REQUIRED }
        if (required.isEmpty()) return DayAggregate.NONE
        val statuses = required.map { it.status }
        return when {
            statuses.all { it == DayStatus.COMPLETED } -> DayAggregate.ALL_COMPLETED
            DayStatus.PENDING in statuses -> DayAggregate.IN_PROGRESS
            statuses.any { it == DayStatus.COMPLETED || it == DayStatus.PARTIAL } -> DayAggregate.PARTIAL
            else -> DayAggregate.FAILED
        }
    }
}
