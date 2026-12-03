package com.forgis.ironhabits.domain.time

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

private val MADRID: ZoneId = ZoneId.of("Europe/Madrid")
private val TWO_AM: LocalTime = LocalTime.of(2, 0)

private fun madrid(text: String): Instant = LocalDateTime.parse(text).atZone(MADRID).toInstant()

private class FakeTimeSource(var instant: Instant) : TimeSource {
    override fun now(): Instant = instant
    override fun zone(): ZoneId = MADRID
}

private class FakeDayStartSource(initial: LocalTime) : DayStartSource {
    val mutable = MutableStateFlow(initial)
    override val dayStart: StateFlow<LocalTime> = mutable
}

class LogicalDateProviderTest {

    @Nested
    inner class DayBoundaryAtTwoAm {

        @ParameterizedTest(name = "{0} -> {1}")
        @CsvSource(
            // Tuesday 2026-12-01; Monday is 2026-11-30.
            "2026-12-01T01:30:00,      2026-11-30",
            "2026-12-01T00:00:00,      2026-11-30",
            "2026-12-01T01:59:59.999,  2026-11-30",
            "2026-12-01T02:00:00,      2026-12-01",
            "2026-12-01T23:59:59,      2026-12-01",
            "2026-12-02T01:59:00,      2026-12-01",
        )
        fun `instant maps to the expected logical date`(wallClock: String, expected: String) {
            val provider = LogicalDateProvider(FakeTimeSource(madrid(wallClock)), FakeDayStartSource(TWO_AM))
            assertEquals(LocalDate.parse(expected), provider.today())
        }

        @Test
        fun `day spans from 02_00 to next day 02_00`() {
            val provider = LogicalDateProvider(FakeTimeSource(madrid("2026-12-01T10:00")), FakeDayStartSource(TWO_AM))
            val day = LocalDate.of(2026, 12, 1)
            assertEquals(madrid("2026-12-01T02:00"), provider.startOf(day))
            assertEquals(madrid("2026-12-02T02:00"), provider.endExclusiveOf(day))
            assertEquals(madrid("2026-12-02T02:00"), provider.nextBoundary())
        }

        @Test
        fun `next boundary between midnight and day start is later that same night`() {
            val provider = LogicalDateProvider(FakeTimeSource(madrid("2026-12-02T01:00")), FakeDayStartSource(TWO_AM))
            assertEquals(madrid("2026-12-02T02:00"), provider.nextBoundary())
        }
    }

    @Test
    fun `default midnight start equals calendar date`() {
        val provider = LogicalDateProvider(
            FakeTimeSource(madrid("2026-12-01T00:00")),
            FakeDayStartSource(LocalTime.MIDNIGHT),
        )
        assertEquals(LocalDate.of(2026, 12, 1), provider.today())
    }

    @Test
    fun `changing day start re-evaluates today immediately`() {
        val dayStart = FakeDayStartSource(LocalTime.MIDNIGHT)
        val provider = LogicalDateProvider(FakeTimeSource(madrid("2026-12-01T01:30")), dayStart)
        assertEquals(LocalDate.of(2026, 12, 1), provider.today())
        dayStart.mutable.value = TWO_AM
        assertEquals(LocalDate.of(2026, 11, 30), provider.today())
    }

    @Nested
    inner class Dst {

        @Test
        fun `spring forward gap - day starting at 02_00 begins at 03_00 CEST`() {
            // 2026-03-29: Madrid jumps 02:00 CET -> 03:00 CEST, so 02:00 does not exist.
            val start = LogicalDayMath.startOf(LocalDate.of(2026, 3, 29), MADRID, TWO_AM)
            assertEquals(Instant.parse("2026-03-29T01:00:00Z"), start)
            // 02:00 CET (28th) -> 03:00 CEST (29th) is still 24 real hours; the 29th, which runs
            // until 02:00 CEST on the 30th, is the short 23-hour logical day.
            fun length(date: LocalDate) = Duration.between(
                LogicalDayMath.startOf(date, MADRID, TWO_AM),
                LogicalDayMath.endExclusiveOf(date, MADRID, TWO_AM),
            )
            assertEquals(Duration.ofHours(24), length(LocalDate.of(2026, 3, 28)))
            assertEquals(Duration.ofHours(23), length(LocalDate.of(2026, 3, 29)))
        }

        @Test
        fun `fall back - repeated 02_xx hour belongs to the new logical day`() {
            // 2026-10-25: Madrid goes 03:00 CEST -> 02:00 CET, so 02:xx happens twice.
            val before = Instant.parse("2026-10-24T23:30:00Z") // 01:30 CEST
            val firstPass = Instant.parse("2026-10-25T00:30:00Z") // 02:30 CEST
            val secondPass = Instant.parse("2026-10-25T01:30:00Z") // 02:30 CET
            assertEquals(LocalDate.of(2026, 10, 24), LogicalDayMath.logicalDate(before, MADRID, TWO_AM))
            assertEquals(LocalDate.of(2026, 10, 25), LogicalDayMath.logicalDate(firstPass, MADRID, TWO_AM))
            assertEquals(LocalDate.of(2026, 10, 25), LogicalDayMath.logicalDate(secondPass, MADRID, TWO_AM))
        }
    }

    @Test
    fun `observeToday emits a new date when the 02_00 boundary is crossed`() = runTest {
        val clock = VirtualTimeSource(this, madrid("2026-12-01T01:00"))
        val provider = LogicalDateProvider(clock, FakeDayStartSource(TWO_AM))
        val emitted = mutableListOf<LocalDate>()
        backgroundScope.launch { provider.observeToday().toList(emitted) }

        runCurrent()
        assertEquals(listOf(LocalDate.of(2026, 11, 30)), emitted)

        advanceTimeBy(Duration.ofMinutes(59).toMillis())
        runCurrent()
        assertEquals(1, emitted.size, "Still before 02:00")

        advanceTimeBy(Duration.ofMinutes(2).toMillis())
        runCurrent()
        assertEquals(listOf(LocalDate.of(2026, 11, 30), LocalDate.of(2026, 12, 1)), emitted)
    }

    /** Wall clock driven by the coroutine test scheduler, so `delay` and `now()` stay in sync. */
    private class VirtualTimeSource(private val scope: TestScope, private val base: Instant) : TimeSource {
        override fun now(): Instant = base.plusMillis(scope.testScheduler.currentTime)
        override fun zone(): ZoneId = MADRID
    }
}
