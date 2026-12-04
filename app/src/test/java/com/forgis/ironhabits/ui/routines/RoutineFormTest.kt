package com.forgis.ironhabits.ui.routines

import com.forgis.ironhabits.domain.routine.MeasureType
import com.forgis.ironhabits.domain.routine.Recurrence
import com.forgis.ironhabits.domain.routine.Routine
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.DayOfWeek
import java.time.LocalDate

class RoutineFormTest {

    @Test
    fun `name is required`() {
        assertNull(RoutineForm(name = "  ").toDraftOrNull())
        assertNotNull(RoutineForm(name = "Leer").toDraftOrNull())
    }

    @Test
    fun `duration target is stored in seconds and accepts a decimal comma`() {
        val draft = RoutineForm(name = "Meditar", measureType = MeasureType.DURATION, targetMinutes = "12,5").toDraftOrNull()!!
        assertEquals(750.0, draft.targetValue)
    }

    @Test
    fun `invalid targets block saving`() {
        listOf("", "0", "-3", "abc").forEach { input ->
            val form = RoutineForm(name = "Correr", measureType = MeasureType.QUANTITY, targetQuantity = input)
            assertTrue(form.targetError, input)
            assertNull(form.toDraftOrNull(), input)
        }
    }

    @Test
    fun `weekly needs at least one day`() {
        val form = RoutineForm(name = "Gym", recurrenceKind = RecurrenceKind.WEEKLY, weekDays = emptySet())
        assertTrue(form.weekDaysError)
        assertNull(form.toDraftOrNull())
    }

    @Test
    fun `round trip from an existing routine`() {
        val routine = Routine(
            1, "Correr", "Por el parque", MeasureType.QUANTITY, 5000.0, "m",
            Recurrence.WeeklyDays(setOf(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY)), LocalDate.of(2026, 1, 1), 0,
        )
        val draft = RoutineForm.from(routine).toDraftOrNull()!!
        assertEquals(routine.targetValue, draft.targetValue)
        assertEquals(routine.recurrence, draft.recurrence)
        assertEquals("m", draft.unitLabel)

        val interval = routine.copy(measureType = MeasureType.DURATION, targetValue = 1800.0, recurrence = Recurrence.EveryNDays(4))
        val back = RoutineForm.from(interval).toDraftOrNull()!!
        assertEquals(1800.0, back.targetValue)
        assertEquals(Recurrence.EveryNDays(4), back.recurrence)

        val timesInterval = routine.copy(recurrence = Recurrence.EveryNDays(7, 4))
        assertEquals(Recurrence.EveryNDays(7, 4), RoutineForm.from(timesInterval).toDraftOrNull()!!.recurrence)
    }

    @Test
    fun `times per interval never exceed the interval days`() {
        val form = RoutineForm(name = "Meditar", recurrenceKind = RecurrenceKind.INTERVAL, intervalDays = 7).withIntervalTimes(4)
        assertEquals(4, form.intervalTimes)
        assertEquals(7, form.withIntervalTimes(9).intervalTimes, "Clamped to the days")
        assertEquals(Recurrence.EveryNDays(3, 3), form.withIntervalDays(3).recurrence, "Shrinking days pulls times down")
        assertEquals(1, form.withIntervalTimes(0).intervalTimes)
    }
}
