package com.forgis.ironhabits.ui.format

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class FormatsTest {

    @Test
    fun `parse accepts comma and dot decimals`() {
        assertEquals(2.5, Formats.parseNumber("2,5"))
        assertEquals(2.5, Formats.parseNumber(" 2.5 "))
        assertNull(Formats.parseNumber(""))
        assertNull(Formats.parseNumber("NaN"))
        assertNull(Formats.parseNumber("x"))
    }

    @Test
    fun `number uses Spanish decimal comma`() {
        assertEquals("2,5", Formats.number(2.5))
        assertEquals("20", Formats.number(20.0))
    }

    @Test
    fun `editable values round-trip through the parser`() {
        listOf(5000.0, 12.5, 1234567.25, 0.75).forEach { v ->
            assertEquals(v, Formats.parseNumber(Formats.editable(v)), "value $v")
        }
    }

    @Test
    fun `clock switches to hours above 60 minutes`() {
        assertEquals("00:00", Formats.clock(0))
        assertEquals("12:05", Formats.clock(725))
        assertEquals("1:02:03", Formats.clock(3723))
    }

    @Test
    fun `quick steps scale with the target`() {
        assertEquals(listOf(1.0, 5.0, 10.0), Formats.quickSteps(50.0))
        assertEquals(listOf(100.0, 500.0, 1000.0), Formats.quickSteps(5000.0))
        assertEquals(listOf(1.0, 5.0, 10.0), Formats.quickSteps(3.0))
    }
}

class ScoreFormatsTest {
    @Test
    fun `signed score`() {
        assertEquals("+0,42", Formats.signedScore(0.421))
        assertEquals("−0,15", Formats.signedScore(-0.15))
        assertEquals("0,00", Formats.signedScore(-0.001))
    }

    @Test
    fun `percent`() {
        assertEquals("84 %", Formats.percent(0.8412))
    }
}
