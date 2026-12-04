package com.forgis.ironhabits.domain.routine

import java.time.DayOfWeek
import java.time.LocalDate

/** How progress on a routine is measured. `targetValue` is always expressed in the base unit. */
enum class MeasureType {
    /** Done / not done. Target is implicitly 1. */
    BOOLEAN,

    /** Time-based. Target and progress are stored in **seconds**. */
    DURATION,

    /** Free units (metres, reps...). */
    QUANTITY,
}

/** Persistence discriminator for [Recurrence]. */
enum class RecurrenceType { DAILY, WEEKLY_DAYS, EVERY_N_DAYS }

sealed interface Recurrence {
    data object Daily : Recurrence

    data class WeeklyDays(val days: Set<DayOfWeek>) : Recurrence {
        init {
            require(days.isNotEmpty()) { "At least one weekday is required" }
        }
    }

    /**
     * "At least [times] completions in any rolling window of [n] days".
     *
     * Day D is due when the N−1 days before it hold fewer than [times] completions, i.e. when
     * the window ending on D could only reach the goal by completing D itself. Otherwise D is a
     * rest day; doing it anyway is allowed and counts towards the following windows.
     * Example, 3 in 5: done Mon, Thu, Fri → Sat is due (Tue–Fri hold only 2), and once Sat is
     * done Sun is a rest day (Wed–Sat hold 3).
     *
     * With `times = 1` this is the classic "once every N days": completing on D makes
     * D+1..D+N-1 rest days and D+N due again. A missed due day stays due until completed.
     */
    data class EveryNDays(val n: Int, val times: Int = 1) : Recurrence {
        init {
            require(n >= 1) { "Interval must be at least 1 day" }
            require(times in 1..n) { "Times must be between 1 and the interval ($n): $times" }
        }
    }
}

/** What the schedule says about a given day, independent of progress. */
enum class DayRequirement {
    /** Mandatory: missing it counts as a failure once the day closes. */
    REQUIRED,

    /** Inside an every-N-days rest window. Can be done early. */
    REST,

    /** Weekday not selected in the weekly mask. */
    NOT_SCHEDULED,

    /** Grace day (illness, travel...). Nothing is penalised. */
    EXEMPT,

    /** Before the routine's start date. */
    BEFORE_START,
}

/** Daily compliance status, drives the green / amber / red / neutral colours. */
enum class DayStatus {
    /** ≥ 100 % of target. */
    COMPLETED,

    /** > 25 % and < 100 % on a required day. */
    PARTIAL,

    /** ≤ 25 % on a required day that has already closed. */
    FAILED,

    /** ≤ 25 % on a required day that is still open (today). */
    PENDING,

    /** Rest / not scheduled / grace day / before start (and not completed). Never breaks streaks. */
    NOT_APPLICABLE,
}

/** The schedule-relevant part of a routine. */
data class RoutineSchedule(
    val recurrence: Recurrence,
    val startDate: LocalDate,
    val targetValue: Double,
) {
    init {
        require(targetValue > 0.0) { "Target must be positive" }
    }
}

data class RoutineDayResult(
    val date: LocalDate,
    val requirement: DayRequirement,
    val value: Double,
    val ratio: Double,
    val status: DayStatus,
)

/** Bit mask for weekdays as persisted in Room: bit 0 = Monday … bit 6 = Sunday. */
object WeekDaysMask {
    const val ALL = 0b111_1111

    fun toMask(days: Set<DayOfWeek>): Int =
        days.fold(0) { acc, day -> acc or (1 shl (day.value - 1)) }

    fun fromMask(mask: Int): Set<DayOfWeek> =
        DayOfWeek.entries.filterTo(LinkedHashSet()) { mask and (1 shl (it.value - 1)) != 0 }
}
