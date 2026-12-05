package com.forgis.ironhabits.ui.routines

import com.forgis.ironhabits.domain.routine.MeasureType
import com.forgis.ironhabits.domain.routine.Recurrence
import com.forgis.ironhabits.domain.routine.Routine
import com.forgis.ironhabits.domain.routine.RoutineDraft
import com.forgis.ironhabits.ui.format.Formats
import java.time.DayOfWeek
import java.time.LocalDate

enum class RecurrenceKind { DAILY, WEEKLY, INTERVAL }

/** Raw, user-editable form fields. Validation lives here so it is unit-testable. */
data class RoutineForm(
    val name: String = "",
    val description: String = "",
    val measureType: MeasureType = MeasureType.BOOLEAN,
    val targetMinutes: String = "20",
    val targetQuantity: String = "",
    val unitLabel: String = "",
    val recurrenceKind: RecurrenceKind = RecurrenceKind.DAILY,
    val weekDays: Set<DayOfWeek> = DEFAULT_WEEK_DAYS,
    val intervalDays: Int = 3,
    /** How many completions every-N-days routines need within each [intervalDays] window. */
    val intervalTimes: Int = 1,
    /** Chosen start date; `null` when it cannot be edited (the routine has already started). */
    val startDate: LocalDate? = null,
) {
    /** Target in the stored base unit (seconds for DURATION), or null if invalid. */
    val targetValue: Double?
        get() = when (measureType) {
            MeasureType.BOOLEAN -> 1.0
            MeasureType.DURATION -> Formats.parseNumber(targetMinutes)?.takeIf { it > 0 }?.times(60)
            MeasureType.QUANTITY -> Formats.parseNumber(targetQuantity)?.takeIf { it > 0 }
        }

    val recurrence: Recurrence?
        get() = when (recurrenceKind) {
            RecurrenceKind.DAILY -> Recurrence.Daily
            RecurrenceKind.WEEKLY -> weekDays.takeIf { it.isNotEmpty() }?.let { Recurrence.WeeklyDays(it) }
            RecurrenceKind.INTERVAL -> intervalDays.coerceIn(MIN_INTERVAL, MAX_INTERVAL).let { n ->
                Recurrence.EveryNDays(n, intervalTimes.coerceIn(MIN_TIMES, n))
            }
        }

    /** Changes the window length, keeping the times within it (it can never exceed the days). */
    fun withIntervalDays(days: Int): RoutineForm {
        val n = days.coerceIn(MIN_INTERVAL, MAX_INTERVAL)
        return copy(intervalDays = n, intervalTimes = intervalTimes.coerceIn(MIN_TIMES, n))
    }

    fun withIntervalTimes(times: Int): RoutineForm = copy(intervalTimes = times.coerceIn(MIN_TIMES, intervalDays))

    val targetError: Boolean get() = measureType != MeasureType.BOOLEAN && targetValue == null
    val weekDaysError: Boolean get() = recurrenceKind == RecurrenceKind.WEEKLY && weekDays.isEmpty()

    fun toDraftOrNull(): RoutineDraft? {
        if (name.isBlank()) return null
        val target = targetValue ?: return null
        val rec = recurrence ?: return null
        return RoutineDraft(
            name = name,
            description = description,
            measureType = measureType,
            targetValue = target,
            unitLabel = unitLabel,
            recurrence = rec,
            startDate = startDate,
        )
    }

    companion object {
        const val MIN_INTERVAL = 2
        const val MAX_INTERVAL = 365
        const val MIN_TIMES = 1
        val DEFAULT_WEEK_DAYS: Set<DayOfWeek> = setOf(
            DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY,
        )

        /** @param today the start date stays editable only while it is still in the future. */
        fun from(routine: Routine, today: LocalDate): RoutineForm {
            val base = RoutineForm(
                name = routine.name,
                startDate = routine.startDate.takeIf { it > today },
                description = routine.description.orEmpty(),
                measureType = routine.measureType,
                unitLabel = routine.unitLabel.orEmpty(),
            )
            val withTarget = when (routine.measureType) {
                MeasureType.BOOLEAN -> base
                MeasureType.DURATION -> base.copy(targetMinutes = Formats.editable(routine.targetValue / 60))
                MeasureType.QUANTITY -> base.copy(targetQuantity = Formats.editable(routine.targetValue))
            }
            return when (val r = routine.recurrence) {
                Recurrence.Daily -> withTarget.copy(recurrenceKind = RecurrenceKind.DAILY)
                is Recurrence.WeeklyDays -> withTarget.copy(recurrenceKind = RecurrenceKind.WEEKLY, weekDays = r.days)
                is Recurrence.EveryNDays ->
                    withTarget.copy(recurrenceKind = RecurrenceKind.INTERVAL, intervalDays = r.n, intervalTimes = r.times)
            }
        }
    }
}
