package com.forgis.ironhabits.ui.analytics

import com.forgis.ironhabits.domain.impulse.DailyImpulseCount
import com.forgis.ironhabits.domain.routine.DayAggregate
import com.forgis.ironhabits.domain.routine.DayAggregator
import com.forgis.ironhabits.domain.routine.DayRequirement
import com.forgis.ironhabits.domain.routine.Routine
import com.forgis.ironhabits.domain.routine.RoutineDayResult
import com.forgis.ironhabits.domain.routine.RoutineHistory
import java.time.LocalDate
import java.time.YearMonth

data class CalendarDayUi(
    val date: LocalDate,
    /** `null` for future days. */
    val aggregate: DayAggregate?,
    val isToday: Boolean,
    val isGrace: Boolean,
)

data class DayDetailItem(val routine: Routine, val result: RoutineDayResult)

data class DayDetail(
    val date: LocalDate,
    val aggregate: DayAggregate,
    val isGrace: Boolean,
    /** Required routines first, then optional ones that had progress. */
    val items: List<DayDetailItem>,
    val impulses: List<Pair<String, DailyImpulseCount>> = emptyList(),
)

data class MonthSummary(val completed: Int, val partial: Int, val failed: Int)

data class CalendarUiState(
    val loading: Boolean = true,
    val hasRoutines: Boolean = false,
    val month: YearMonth = YearMonth.of(2000, 1),
    /** Monday-first grid; leading `null`s pad the first week. */
    val cells: List<CalendarDayUi?> = emptyList(),
    val summary: MonthSummary = MonthSummary(0, 0, 0),
    val canGoPrevious: Boolean = false,
    val canGoNext: Boolean = false,
    val detail: DayDetail? = null,
)

internal object CalendarBuilder {

    fun aggregateOn(date: LocalDate, history: RoutineHistory): DayAggregate =
        DayAggregator.aggregate(history.timelines.mapNotNull { it.on(date) })

    fun cells(month: YearMonth, history: RoutineHistory): List<CalendarDayUi?> {
        val leading = month.atDay(1).dayOfWeek.value - 1
        val days = (1..month.lengthOfMonth()).map { day ->
            val date = month.atDay(day)
            CalendarDayUi(
                date = date,
                aggregate = if (date > history.today) null else aggregateOn(date, history),
                isToday = date == history.today,
                isGrace = date in history.graceDays,
            )
        }
        return List(leading) { null } + days
    }

    fun summary(cells: List<CalendarDayUi?>): MonthSummary {
        val aggregates = cells.mapNotNull { it?.aggregate }
        return MonthSummary(
            completed = aggregates.count { it == DayAggregate.ALL_COMPLETED },
            partial = aggregates.count { it == DayAggregate.PARTIAL },
            failed = aggregates.count { it == DayAggregate.FAILED },
        )
    }

    fun detail(date: LocalDate, history: RoutineHistory): DayDetail {
        val items = history.timelines.mapNotNull { timeline ->
            val result = timeline.on(date) ?: return@mapNotNull null
            val relevant = result.requirement == DayRequirement.REQUIRED || result.value > 0
            if (relevant) DayDetailItem(timeline.routine, result) else null
        }.sortedBy { if (it.result.requirement == DayRequirement.REQUIRED) 0 else 1 }
        return DayDetail(
            date = date,
            aggregate = aggregateOn(date, history),
            isGrace = date in history.graceDays,
            items = items,
        )
    }

    fun earliestMonth(history: RoutineHistory): YearMonth =
        YearMonth.from(history.timelines.minOfOrNull { it.routine.startDate }?.coerceAtMost(history.today) ?: history.today)
}
