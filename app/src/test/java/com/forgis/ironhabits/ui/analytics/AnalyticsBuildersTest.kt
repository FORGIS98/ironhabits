package com.forgis.ironhabits.ui.analytics

import com.forgis.ironhabits.domain.impulse.ImpulseDaySnapshot
import com.forgis.ironhabits.domain.impulse.ImpulseDirection
import com.forgis.ironhabits.domain.impulse.ImpulseHabit
import com.forgis.ironhabits.domain.impulse.ImpulsePolarity
import com.forgis.ironhabits.domain.impulse.ImpulseScoreEngine
import com.forgis.ironhabits.domain.impulse.ImpulseTap
import com.forgis.ironhabits.domain.routine.DayAggregate
import com.forgis.ironhabits.domain.routine.DayStatus
import com.forgis.ironhabits.domain.routine.MeasureType
import com.forgis.ironhabits.domain.routine.Recurrence
import com.forgis.ironhabits.domain.routine.Routine
import com.forgis.ironhabits.domain.routine.RoutineHistoryBuilder
import com.forgis.ironhabits.domain.routine.Streaks
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

/** Thursday. */
private val TODAY = LocalDate.of(2026, 12, 3)

class AnalyticsBuildersTest {

    @Nested
    inner class Trend {
        private val created = TODAY.minusDays(100)

        @Test
        fun `range start is clamped to creation date`() {
            assertEquals(TODAY.minusDays(6), ImpulseTrendBuilder.rangeStart(TrendRange.WEEK, TODAY, created))
            assertEquals(created, ImpulseTrendBuilder.rangeStart(TrendRange.ALL, TODAY, created))
            assertEquals(TODAY.minusDays(2), ImpulseTrendBuilder.rangeStart(TrendRange.QUARTER, TODAY, TODAY.minusDays(2)))
        }

        @Test
        fun `points are closed snapshots in range plus today's live score`() {
            val habit = ImpulseHabit(1, "h", null, ImpulsePolarity.BIDIRECTIONAL, created, 0)
            val snapshots = (1..10).map { ImpulseDaySnapshot(TODAY.minusDays(it.toLong()), 0, 0, it / 2.0) }
            val taps = listOf(ImpulseTap(ImpulseDirection.POSITIVE, TODAY.atStartOfDay().toInstant(java.time.ZoneOffset.UTC)))
            val points = ImpulseTrendBuilder.points(habit, snapshots, TODAY.minusDays(6), TODAY, taps)
            assertEquals(7, points.size)
            assertEquals(TODAY.minusDays(6), points.first().date)
            assertEquals(TODAY, points.last().date)
            assertEquals(ImpulseScoreEngine.step(1 / 2.0, ImpulseDirection.POSITIVE), points.last().score, 1e-12)
        }

        @Test
        fun `stats`() {
            val pts = listOf(ScorePoint(TODAY.minusDays(2), -2.0), ScorePoint(TODAY.minusDays(1), 0.5), ScorePoint(TODAY, 3.0))
            val stats = ImpulseTrendBuilder.stats(pts)!!
            assertEquals(3.0, stats.current, 1e-12)
            assertEquals(5.0, stats.change, 1e-12)
            assertEquals(1.0 / 3, stats.positiveShare, 1e-12, "Only green or better counts; 0.5 is still yellow")
            assertNull(ImpulseTrendBuilder.stats(emptyList()))
        }
    }

    private fun routine(id: Long, recurrence: Recurrence, start: LocalDate) =
        Routine(id, "r$id", null, MeasureType.BOOLEAN, 1.0, null, recurrence, start, 0)

    @Nested
    inner class Heatmap {
        private val start = TODAY.minusDays(9) // Tuesday 24 Nov
        private val history = RoutineHistoryBuilder.build(
            TODAY,
            listOf(routine(1, Recurrence.Daily, start)),
            mapOf(1L to (0..8L).filter { it != 4L }.associate { start.plusDays(it) to 1.0 }),
            emptySet(),
        )
        private val timeline = history.timelines.single()

        @Test
        fun `grid is monday-aligned with the current week last and future days empty`() {
            val grid = HeatmapGrid.build(TODAY, weeks = 3, timeline = timeline)
            assertEquals(3, grid.size)
            assertTrue(grid.all { it.size == 7 })
            assertEquals(DayOfWeek.MONDAY, grid.first().first()!!.date.dayOfWeek)
            assertEquals(TODAY, grid.last()[3]!!.date)
            assertTrue(grid.last().drop(4).all { it == null }, "Fri-Sun of the current week are in the future")
            assertNull(grid.first().first()!!.status, "Before the routine started")
        }

        @Test
        fun `streaks and completion rate`() {
            assertEquals(Streaks(current = 4, best = 4), timeline.streaks)
            assertEquals(8.0 / 9, HeatmapGrid.completionRate(timeline, start, TODAY)!!, 1e-12)
        }
    }

    @Nested
    inner class Calendar {
        private val daily = routine(1, Recurrence.Daily, LocalDate.of(2026, 11, 1))
        private val gym = routine(2, Recurrence.WeeklyDays(setOf(DayOfWeek.MONDAY)), LocalDate.of(2026, 11, 1))
        private val values = mapOf(
            1L to mapOf(
                LocalDate.of(2026, 11, 23) to 1.0,
                LocalDate.of(2026, 11, 30) to 1.0,
                LocalDate.of(2026, 12, 1) to 1.0,
                TODAY to 1.0,
            ),
            2L to mapOf(LocalDate.of(2026, 11, 30) to 1.0),
        )
        private val grace = setOf(LocalDate.of(2026, 12, 2))
        private val history = RoutineHistoryBuilder.build(TODAY, listOf(daily, gym), values, grace)

        @Test
        fun `aggregates per day`() {
            assertEquals(DayAggregate.ALL_COMPLETED, CalendarBuilder.aggregateOn(LocalDate.of(2026, 11, 30), history))
            assertEquals(DayAggregate.ALL_COMPLETED, CalendarBuilder.aggregateOn(LocalDate.of(2026, 12, 1), history))
            assertEquals(DayAggregate.NONE, CalendarBuilder.aggregateOn(LocalDate.of(2026, 12, 2), history), "Grace day")
            assertEquals(DayAggregate.FAILED, CalendarBuilder.aggregateOn(LocalDate.of(2026, 11, 29), history))
            // Monday 23: daily done, gym missed.
            assertEquals(DayAggregate.PARTIAL, CalendarBuilder.aggregateOn(LocalDate.of(2026, 11, 23), history))
            // Today: the only required routine (daily) is done.
            assertEquals(DayAggregate.ALL_COMPLETED, CalendarBuilder.aggregateOn(TODAY, history))
        }

        @Test
        fun `month cells are monday-first with future days uncoloured`() {
            val cells = CalendarBuilder.cells(YearMonth.of(2026, 12), history)
            assertEquals(1, cells.takeWhile { it == null }.size, "1 Dec 2026 is a Tuesday")
            assertEquals(31, cells.count { it != null })
            val today = cells.first { it?.isToday == true }!!
            assertEquals(TODAY, today.date)
            assertNull(cells.first { it?.date == TODAY.plusDays(1) }!!.aggregate)
            assertTrue(cells.first { it?.date == LocalDate.of(2026, 12, 2) }!!.isGrace)
        }

        @Test
        fun `summary counts closed and open days`() {
            val summary = CalendarBuilder.summary(CalendarBuilder.cells(YearMonth.of(2026, 11), history))
            assertEquals(1, summary.completed) // 30 Nov
            assertEquals(1, summary.partial) // 23 Nov
            assertEquals(28, summary.failed)
        }

        @Test
        fun `day detail lists required routines first and skips idle optional ones`() {
            val detail = CalendarBuilder.detail(LocalDate.of(2026, 11, 30), history)
            assertEquals(listOf(1L, 2L), detail.items.map { it.routine.id })
            assertTrue(detail.items.all { it.result.status == DayStatus.COMPLETED })
            val tuesday = CalendarBuilder.detail(LocalDate.of(2026, 12, 1), history)
            assertEquals(listOf(1L), tuesday.items.map { it.routine.id }, "Gym was not scheduled and had no progress")
        }

        @Test
        fun `earliest month is the first routine start`() {
            assertEquals(YearMonth.of(2026, 11), CalendarBuilder.earliestMonth(history))
        }
    }
}
