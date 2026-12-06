package com.forgis.ironhabits.ui.theme

import androidx.compose.ui.graphics.Color
import com.forgis.ironhabits.domain.impulse.ImpulseScoreLevel
import com.forgis.ironhabits.domain.routine.DayAggregate
import com.forgis.ironhabits.domain.routine.DayStatus
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Test

class SemanticColorsTest {

    @Test
    fun `impulse levels map to their reference colours`() {
        assertEquals(Color(0xFFB71C1C), SemanticColors.scoreColor(-47.27))
        assertEquals(Color(0xFFE53935), SemanticColors.scoreColor(-15.0))
        assertEquals(Color(0xFFFB8C00), SemanticColors.scoreColor(-1.0))
        assertEquals(Color(0xFFFDD835), SemanticColors.scoreColor(0.0))
        assertEquals(Color(0xFF43A047), SemanticColors.scoreColor(1.0))
        assertEquals(Color(0xFF039BE5), SemanticColors.scoreColor(5.64))
        assertEquals(Color(0xFF1E88E5), SemanticColors.scoreColor(21.27))
    }

    @Test
    fun `every impulse level has its own colour`() {
        assertEquals(ImpulseScoreLevel.entries.size, ImpulseScoreLevel.entries.map(SemanticColors::levelColor).toSet().size)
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
