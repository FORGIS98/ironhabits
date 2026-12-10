package com.forgis.ironhabits.ui.routines

import com.forgis.ironhabits.domain.routine.CompletionEvaluator
import com.forgis.ironhabits.domain.routine.DayRequirement
import com.forgis.ironhabits.domain.routine.DayStatus
import com.forgis.ironhabits.domain.routine.Recurrence
import com.forgis.ironhabits.domain.routine.Routine
import com.forgis.ironhabits.domain.routine.RoutineDayResult
import com.forgis.ironhabits.domain.routine.RoutineHistoryEngine
import com.forgis.ironhabits.domain.routine.RoutineScheduleEngine
import com.forgis.ironhabits.ui.haptics.HapticEvent
import java.time.LocalDate

data class RoutineTodayUi(
    val routine: Routine,
    val result: RoutineDayResult,
    /** Next mandatory date, for routines that are not due today. */
    val nextDue: LocalDate?,
)

data class RoutineWeekUi(
    val routine: Routine,
    /** Last 7 logical days, oldest first, today last. */
    val days: List<RoutineDayResult>,
) {
    val completedCount: Int get() = days.count { it.status == DayStatus.COMPLETED }
    val requiredCount: Int get() = days.count { it.requirement == DayRequirement.REQUIRED }
}

data class RoutinesUiState(
    val loading: Boolean = true,
    val today: LocalDate? = null,
    val isGraceDay: Boolean = false,
    /** Mandatory today, or already completed today. */
    val due: List<RoutineTodayUi> = emptyList(),
    /** Resting / not scheduled / exempt: can be done early. */
    val optional: List<RoutineTodayUi> = emptyList(),
    /** Not started yet, soonest first. Nothing about them is required until their start date. */
    val upcoming: List<Routine> = emptyList(),
    val week: List<RoutineWeekUi> = emptyList(),
) {
    val isEmpty: Boolean get() = !loading && week.isEmpty()

    fun valueOf(routineId: Long, date: LocalDate): Double =
        week.firstOrNull { it.routine.id == routineId }?.days?.firstOrNull { it.date == date }?.value ?: 0.0
}

internal object RoutinesStateBuilder {

    const val WEEK_DAYS = 7

    /** How far back entries must be loaded so every-N-days anchors of the visible week resolve. */
    fun lookbackDays(routines: List<Routine>): Long =
        WEEK_DAYS - 1L + (routines.maxOfOrNull { (it.recurrence as? Recurrence.EveryNDays)?.n ?: 1 } ?: 1)

    fun build(
        today: LocalDate,
        routines: List<Routine>,
        values: Map<Long, Map<LocalDate, Double>>,
        graceDays: Set<LocalDate>,
    ): RoutinesUiState {
        val due = ArrayList<RoutineTodayUi>()
        val optional = ArrayList<RoutineTodayUi>()
        val upcoming = ArrayList<Routine>()
        val week = ArrayList<RoutineWeekUi>()
        routines.forEach { routine ->
            val routineValues = values[routine.id].orEmpty()
            val days = RoutineHistoryEngine.evaluate(
                schedule = routine.schedule,
                from = today.minusDays(WEEK_DAYS - 1L),
                toInclusive = today,
                values = routineValues,
                graceDays = graceDays,
                today = today,
            )
            week += RoutineWeekUi(routine, days)
            val todayResult = days.last()
            val completions = RoutineScheduleEngine.completionsOf(routineValues, routine.targetValue)
            val nextDue = RoutineScheduleEngine.nextDueDate(today, routine.schedule, completions).takeIf { it > today }
            val item = RoutineTodayUi(routine, todayResult, nextDue)
            when {
                todayResult.requirement == DayRequirement.BEFORE_START -> upcoming += routine
                todayResult.requirement == DayRequirement.REQUIRED || todayResult.status == DayStatus.COMPLETED -> due += item
                else -> optional += item
            }
        }
        return RoutinesUiState(
            loading = false,
            today = today,
            isGraceDay = today in graceDays,
            due = due,
            optional = optional,
            upcoming = upcoming.sortedBy { it.startDate },
            week = week,
        )
    }

    /**
     * Applies the new relative order of [section] (a subset of [all]) to the full list: the section
     * keeps the positions it occupied and only the order within them changes.
     */
    fun mergeOrder(all: List<Long>, section: List<Long>): List<Long> {
        val members = section.toSet()
        val reordered = section.iterator()
        return all.map { if (it in members && reordered.hasNext()) reordered.next() else it }
    }

    /**
     * Haptic signature for a progress change:
     * the whole day completed → DAY_COMPLETED, one routine completed → POSITIVE,
     * progress increased → PARTIAL_PROGRESS, otherwise SELECTION.
     */
    fun feedback(state: RoutinesUiState, routine: Routine, date: LocalDate, oldValue: Double, newValue: Double): HapticEvent {
        val wasDone = CompletionEvaluator.isCompleted(oldValue, routine.targetValue)
        val isDone = CompletionEvaluator.isCompleted(newValue, routine.targetValue)
        return when {
            isDone && !wasDone -> {
                val othersDone = state.due
                    .filter { it.routine.id != routine.id && it.result.requirement == DayRequirement.REQUIRED }
                    .all { it.result.status == DayStatus.COMPLETED }
                if (date == state.today && othersDone) HapticEvent.DAY_COMPLETED else HapticEvent.POSITIVE
            }
            newValue > oldValue -> HapticEvent.PARTIAL_PROGRESS
            else -> HapticEvent.SELECTION
        }
    }
}
