package com.forgis.ironhabits.ui.theme

import com.forgis.ironhabits.domain.routine.DayAggregate
import com.forgis.ironhabits.domain.routine.DayStatus
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SemanticColorsTest {

    @Test
    fun `score gradient endpoints match the palette`() {
        assertEquals(IronPalette.ScoreNegative, SemanticColors.scoreColor(-1.0))
        assertEquals(IronPalette.ScoreNeutral, SemanticColors.scoreColor(0.0))
        assertEquals(IronPalette.ScorePositive, SemanticColors.scoreColor(1.0))
    }

    @Test
    fun `out of range scores are clamped`() {
        assertEquals(SemanticColors.scoreColor(1.0), SemanticColors.scoreColor(3.0))
        assertEquals(SemanticColors.scoreColor(-1.0), SemanticColors.scoreColor(-7.0))
    }

    @Test
    fun `gradient is continuous - green channel grows monotonically with the score`() {
        val greens = (0..10).map { SemanticColors.scoreColor(it / 10.0).green }
        assertTrue(greens.zipWithNext().all { (a, b) -> b >= a }, "greens=$greens")
        val reds = (0..10).map { SemanticColors.scoreColor(-it / 10.0).red }
        assertTrue(reds.zipWithNext().all { (a, b) -> b >= a }, "reds=$reds")
    }

    @Test
    fun `every status and aggregate has a distinct colour where it matters`() {
        val main = listOf(DayStatus.COMPLETED, DayStatus.PARTIAL, DayStatus.FAILED).map(SemanticColors::statusColor)
        assertEquals(3, main.toSet().size)
        assertNotEquals(SemanticColors.aggregateColor(DayAggregate.NONE), SemanticColors.aggregateColor(DayAggregate.FAILED))
        DayStatus.entries.forEach { SemanticColors.statusColor(it) }
        DayAggregate.entries.forEach { SemanticColors.aggregateColor(it) }
    }
}
