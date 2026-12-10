package com.forgis.ironhabits.ui.routines

import com.forgis.ironhabits.domain.routine.DayRequirement
import com.forgis.ironhabits.domain.routine.DayStatus
import com.forgis.ironhabits.domain.routine.MeasureType
import com.forgis.ironhabits.domain.routine.Recurrence
import com.forgis.ironhabits.domain.routine.Routine
import com.forgis.ironhabits.ui.haptics.HapticEvent
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.DayOfWeek
import java.time.LocalDate

class RoutinesStateBuilderTest {

    /** Thursday. */
    private val today = LocalDate.of(2026, 12, 3)
    private val start = today.minusDays(20)

    private fun routine(id: Long, recurrence: Recurrence, type: MeasureType = MeasureType.BOOLEAN, target: Double = 1.0) =
        Routine(id, "r$id", null, type, target, null, recurrence, start, id.toInt())

    private val daily = routine(1, Recurrence.Daily)
    private val vacuum = routine(2, Recurrence.EveryNDays(3))
    private val weekend = routine(3, Recurrence.WeeklyDays(setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)))
    private val meditate = routine(4, Recurrence.Daily, MeasureType.DURATION, 1200.0)

    @Test
    fun `splits due and optional routines with next due dates`() {
        val values = mapOf(2L to mapOf(today.minusDays(1) to 1.0))
        val state = RoutinesStateBuilder.build(today, listOf(daily, vacuum, weekend, meditate), values, emptySet())

        assertEquals(listOf(1L, 4L), state.due.map { it.routine.id })
        assertEquals(listOf(2L, 3L), state.optional.map { it.routine.id })
        assertEquals(today.plusDays(2), state.optional.first { it.routine.id == 2L }.nextDue)
        assertEquals(LocalDate.of(2026, 12, 5), state.optional.first { it.routine.id == 3L }.nextDue) // Saturday
        assertNull(state.due.first().nextDue)
        assertEquals(7, state.week.first().days.size)
        assertEquals(today, state.week.first().days.last().date)
    }

    @Test
    fun `routine done early during its rest window moves to due as completed`() {
        val values = mapOf(2L to mapOf(today.minusDays(1) to 1.0, today to 1.0))
        val state = RoutinesStateBuilder.build(today, listOf(vacuum), values, emptySet())
        val item = state.due.single()
        assertEquals(DayRequirement.REST, item.result.requirement)
        assertEquals(DayStatus.COMPLETED, item.result.status)
    }

    @Test
    fun `grace day leaves nothing due`() {
        val state = RoutinesStateBuilder.build(today, listOf(daily), emptyMap(), setOf(today))
        assertTrue(state.isGraceDay)
        assertTrue(state.due.isEmpty())
        assertEquals(DayRequirement.EXEMPT, state.optional.single().result.requirement)
    }

    @Test
    fun `routines that have not started yet are upcoming and never fail`() {
        val nextYear = daily.copy(id = 5, startDate = LocalDate.of(2027, 1, 1))
        val nextWeek = daily.copy(id = 6, startDate = today.plusDays(4))
        val state = RoutinesStateBuilder.build(today, listOf(nextYear, daily, nextWeek), emptyMap(), emptySet())

        assertEquals(listOf(1L), state.due.map { it.routine.id })
        assertTrue(state.optional.isEmpty())
        assertEquals(listOf(6L, 5L), state.upcoming.map { it.id }, "Soonest first")
        state.week.filter { it.routine.id != 1L }.forEach { row ->
            assertTrue(row.days.all { it.requirement == DayRequirement.BEFORE_START && it.status == DayStatus.NOT_APPLICABLE })
            assertEquals(0, row.requiredCount)
        }
    }

    @Test
    fun `lookback covers the visible week plus the longest interval`() {
        assertEquals(9, RoutinesStateBuilder.lookbackDays(listOf(daily, vacuum)))
        assertEquals(7, RoutinesStateBuilder.lookbackDays(emptyList()))
    }

    @Test
    fun `haptic feedback`() {
        val values = mapOf(4L to mapOf(today to 600.0))
        val state = RoutinesStateBuilder.build(today, listOf(daily, meditate), values, emptySet())

        // Completing meditation while the daily boolean is still pending: single completion.
        assertEquals(HapticEvent.POSITIVE, RoutinesStateBuilder.feedback(state, meditate, today, 600.0, 1200.0))
        assertEquals(HapticEvent.PARTIAL_PROGRESS, RoutinesStateBuilder.feedback(state, meditate, today, 600.0, 900.0))
        assertEquals(HapticEvent.SELECTION, RoutinesStateBuilder.feedback(state, meditate, today, 600.0, 0.0))

        val allButOne = RoutinesStateBuilder.build(today, listOf(daily, meditate), mapOf(1L to mapOf(today to 1.0)), emptySet())
        assertEquals(HapticEvent.DAY_COMPLETED, RoutinesStateBuilder.feedback(allButOne, meditate, today, 0.0, 1200.0))
        assertEquals(HapticEvent.POSITIVE, RoutinesStateBuilder.feedback(allButOne, meditate, today.minusDays(1), 0.0, 1200.0), "Past days never celebrate the whole day")
    }

    @Test
    fun `reordering a section keeps the other routines in place`() {
        val all = listOf(1L, 2L, 3L, 4L, 5L)
        // Section = {2, 4, 5} dragged into 5, 2, 4; routines 1 and 3 (other sections) do not move.
        assertEquals(listOf(1L, 5L, 3L, 2L, 4L), RoutinesStateBuilder.mergeOrder(all, listOf(5L, 2L, 4L)))
        assertEquals(listOf(3L, 1L, 2L), RoutinesStateBuilder.mergeOrder(listOf(1L, 2L, 3L), listOf(3L, 1L, 2L)))
    }
}
