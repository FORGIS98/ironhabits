package com.forgis.ironhabits.domain.counter

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.LocalDateTime
import java.time.ZoneId

private val MADRID = ZoneId.of("Europe/Madrid")
private fun at(text: String) = LocalDateTime.parse(text).atZone(MADRID).toInstant()

class ElapsedBreakdownTest {

    @Test
    fun `full calendar breakdown`() {
        val b = ElapsedBreakdown.between(at("2023-01-15T08:00:00"), at("2026-12-03T20:30:15"), MADRID)
        assertEquals(ElapsedBreakdown(3, 10, 18, 12, 30, 15, totalDays = 1418), b)
    }

    @Test
    fun `time of day earlier than start borrows a day`() {
        val b = ElapsedBreakdown.between(at("2026-11-01T22:00:00"), at("2026-11-03T06:00:00"), MADRID)
        assertEquals(1, b.days)
        assertEquals(8, b.hours)
        assertEquals(1, b.totalDays)
    }

    @Test
    fun `months are complete calendar months`() {
        val short = ElapsedBreakdown.between(at("2026-01-31T10:00:00"), at("2026-02-28T10:00:00"), MADRID)
        assertEquals(0, short.months)
        assertEquals(28, short.days)
        val full = ElapsedBreakdown.between(at("2026-01-15T10:00:00"), at("2026-02-15T10:00:00"), MADRID)
        assertEquals(1, full.months)
        assertEquals(0, full.days)
    }

    @Test
    fun `end before start is zero`() {
        assertEquals(ElapsedBreakdown.ZERO, ElapsedBreakdown.between(at("2026-01-02T00:00"), at("2026-01-01T00:00"), MADRID))
    }

    @Test
    fun `across spring-forward night the wall clock difference is shown`() {
        // 2026-03-29 02:00 -> 03:00. Wall clock 01:00 -> 04:00 is 3 h on the clock, 2 h of real time.
        val b = ElapsedBreakdown.between(at("2026-03-29T01:00:00"), at("2026-03-29T04:00:00"), MADRID)
        assertEquals(3, b.hours)
    }
}
