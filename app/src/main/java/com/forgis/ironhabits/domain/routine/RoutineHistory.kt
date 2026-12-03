package com.forgis.ironhabits.domain.routine

import com.forgis.ironhabits.domain.grace.GraceDayRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import java.time.LocalDate
import javax.inject.Inject

/** Full evaluated history of one routine, from its start date to today. */
data class RoutineTimeline(
    val routine: Routine,
    /** Ascending, contiguous, one entry per day in `[routine.startDate, today]`. */
    val days: List<RoutineDayResult>,
    val streaks: Streaks,
) {
    private val byDate: Map<LocalDate, RoutineDayResult> by lazy { days.associateBy { it.date } }

    fun on(date: LocalDate): RoutineDayResult? = byDate[date]
}

data class RoutineHistory(
    val today: LocalDate,
    val timelines: List<RoutineTimeline>,
    val graceDays: Set<LocalDate>,
)

object RoutineHistoryBuilder {

    fun build(
        today: LocalDate,
        routines: List<Routine>,
        values: Map<Long, Map<LocalDate, Double>>,
        graceDays: Set<LocalDate>,
    ): RoutineHistory = RoutineHistory(
        today = today,
        graceDays = graceDays,
        timelines = routines.map { routine ->
            val days = RoutineHistoryEngine.evaluate(
                schedule = routine.schedule,
                from = routine.startDate,
                toInclusive = today,
                values = values[routine.id].orEmpty(),
                graceDays = graceDays,
                today = today,
            )
            RoutineTimeline(routine, days, StreakCalculator.compute(days))
        },
    )
}

/**
 * Live, fully evaluated history of every active routine. Shared by heatmaps, streaks and the
 * global calendar so they can never disagree.
 */
class ObserveRoutineHistoryUseCase @Inject constructor(
    private val routines: RoutineRepository,
    private val graceDays: GraceDayRepository,
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    operator fun invoke(today: LocalDate): Flow<RoutineHistory> =
        routines.observeRoutines().flatMapLatest { list ->
            val from = list.minOfOrNull { it.startDate }?.coerceAtMost(today) ?: today
            combine(routines.observeValuesBetween(from, today), graceDays.observeDates()) { values, grace ->
                RoutineHistoryBuilder.build(today, list, values, grace)
            }
        }
}
