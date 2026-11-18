package com.forgis.ironhabits.domain

import com.forgis.ironhabits.domain.util.toLogicalDate
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class LogicalDateUtilTest {
    @Test
    fun cutoffMovesEarlyMorningIntoPreviousLogicalDate() {
        val zone = ZoneId.of("UTC")

        assertEquals(
            LocalDate.parse("2026-11-15"),
            Instant.parse("2026-11-16T02:59:00Z").toLogicalDate(180, zone)
        )
        assertEquals(
            LocalDate.parse("2026-11-16"),
            Instant.parse("2026-11-16T03:00:00Z").toLogicalDate(180, zone)
        )
    }
}
