package com.forgis.ironhabits.ui.impulses

import com.forgis.ironhabits.domain.impulse.DailyImpulseCount
import com.forgis.ironhabits.domain.impulse.EmaEngine
import com.forgis.ironhabits.domain.impulse.ImpulseDaySnapshot
import com.forgis.ironhabits.domain.impulse.ImpulseHabit
import com.forgis.ironhabits.domain.impulse.ImpulsePolarity
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test
import java.time.LocalDate

class ImpulsesStateBuilderTest {

    private val today = LocalDate.of(2026, 12, 3)
    private val habit = ImpulseHabit(7, "Agua", null, ImpulsePolarity.POSITIVE_ONLY, today.minusDays(30), 0)

    @Test
    fun `live score builds on yesterday's snapshot plus today's taps`() {
        val state = ImpulsesStateBuilder.build(
            today,
            listOf(habit),
            mapOf(7L to mapOf(today to DailyImpulseCount(2, 0), today.minusDays(3) to DailyImpulseCount(4, 1), today.minusDays(7) to DailyImpulseCount(9, 9))),
            mapOf(7L to ImpulseDaySnapshot(today.minusDays(1), 0, 0, -0.3)),
        )
        val item = state.items.single()
        assertEquals(EmaEngine.liveScore(-0.3, DailyImpulseCount(2, 0)), item.score, 1e-12)
        assertEquals(DailyImpulseCount(2, 0), item.today)
        assertEquals(DailyImpulseCount(6, 1), item.week, "Only the last 7 days (today included)")
        assertFalse(item.negativeEnabled)
    }

    @Test
    fun `new habit without snapshots starts neutral`() {
        val state = ImpulsesStateBuilder.build(today, listOf(habit), emptyMap(), emptyMap())
        assertEquals(0.0, state.items.single().score)
        assertFalse(state.loading)
    }
}
