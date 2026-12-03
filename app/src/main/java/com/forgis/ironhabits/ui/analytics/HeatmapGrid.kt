package com.forgis.ironhabits.ui.analytics

import com.forgis.ironhabits.domain.routine.DayRequirement
import com.forgis.ironhabits.domain.routine.DayStatus
import com.forgis.ironhabits.domain.routine.RoutineTimeline
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** One square of the GitHub-style grid. `status == null` means "before the routine existed". */
data class HeatCell(val date: LocalDate, val status: DayStatus?)

internal object HeatmapGrid {

    /**
     * Columns = weeks (oldest first, current week last), rows = Monday..Sunday.
     * Days after [today] are `null` so the current week renders partially.
     */
    fun build(today: LocalDate, weeks: Int, timeline: RoutineTimeline): List<List<HeatCell?>> {
        val firstMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(weeks - 1L)
        return List(weeks) { w ->
            List(7) { d ->
                val date = firstMonday.plusDays(w * 7L + d)
                if (date > today) null else HeatCell(date, timeline.on(date)?.status)
            }
        }
    }

    /** Completed / required over closed days in `[from, today)`; null if nothing was required. */
    fun completionRate(timeline: RoutineTimeline, from: LocalDate, today: LocalDate): Double? {
        val closedRequired = timeline.days.filter {
            it.date >= from && it.date < today && it.requirement == DayRequirement.REQUIRED
        }
        if (closedRequired.isEmpty()) return null
        return closedRequired.count { it.status == DayStatus.COMPLETED }.toDouble() / closedRequired.size
    }
}
