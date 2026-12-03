package com.forgis.ironhabits.notifications

import com.forgis.ironhabits.domain.routine.MeasureType
import com.forgis.ironhabits.domain.routine.Recurrence
import com.forgis.ironhabits.domain.routine.Routine
import com.forgis.ironhabits.domain.routine.RoutineHistoryBuilder
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.DayOfWeek
import java.time.LocalDate

/** Thursday. */
private val TODAY = LocalDate.of(2026, 12, 3)

class CheckInContentTest {
    private fun routine(id: Long, name: String, recurrence: Recurrence = Recurrence.Daily) =
        Routine(id, name, null, MeasureType.BOOLEAN, 1.0, null, recurrence, TODAY.minusDays(10), id.toInt())

    @Test
    fun `pending required routines are listed in order`() {
        val history = RoutineHistoryBuilder.build(
            TODAY, listOf(routine(1, "Meditar"), routine(2, "Leer"), routine(3, "Gym")), mapOf(2L to mapOf(TODAY to 1.0)), emptySet(),
        )
        assertEquals(CheckInContent.Pending(listOf("Meditar", "Gym")), CheckInContent.from(history))
    }

    @Test
    fun `all required done`() {
        val history = RoutineHistoryBuilder.build(TODAY, listOf(routine(1, "Meditar")), mapOf(1L to mapOf(TODAY to 1.0)), emptySet())
        assertEquals(CheckInContent.AllDone, CheckInContent.from(history))
    }

    @Test
    fun `nothing scheduled today or grace day`() {
        val mondays = routine(1, "Gym", Recurrence.WeeklyDays(setOf(DayOfWeek.MONDAY)))
        assertEquals(CheckInContent.NothingScheduled, CheckInContent.from(RoutineHistoryBuilder.build(TODAY, listOf(mondays), emptyMap(), emptySet())))
        val daily = routine(2, "Meditar")
        assertEquals(CheckInContent.NothingScheduled, CheckInContent.from(RoutineHistoryBuilder.build(TODAY, listOf(daily), emptyMap(), setOf(TODAY))))
    }
}
