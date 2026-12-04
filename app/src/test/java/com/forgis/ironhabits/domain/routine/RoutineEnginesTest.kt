package com.forgis.ironhabits.domain.routine

import com.forgis.ironhabits.domain.routine.DayRequirement.BEFORE_START
import com.forgis.ironhabits.domain.routine.DayRequirement.EXEMPT
import com.forgis.ironhabits.domain.routine.DayRequirement.NOT_SCHEDULED
import com.forgis.ironhabits.domain.routine.DayRequirement.REQUIRED
import com.forgis.ironhabits.domain.routine.DayRequirement.REST
import com.forgis.ironhabits.domain.routine.DayStatus.COMPLETED
import com.forgis.ironhabits.domain.routine.DayStatus.FAILED
import com.forgis.ironhabits.domain.routine.DayStatus.NOT_APPLICABLE
import com.forgis.ironhabits.domain.routine.DayStatus.PARTIAL
import com.forgis.ironhabits.domain.routine.DayStatus.PENDING
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.TreeSet

/** Monday. */
private val START: LocalDate = LocalDate.of(2026, 11, 2)
private fun d(offset: Int): LocalDate = START.plusDays(offset.toLong())

class RoutineEnginesTest {

    @Nested
    inner class Thresholds {
        private val target = 20.0 * 60 // 20 minutes in seconds

        @ParameterizedTest(name = "{0}s, closed={1} -> {2}")
        @CsvSource(
            "0,    true,  FAILED",
            "0,    false, PENDING",
            "300,  true,  FAILED",   // exactly 25 %: not enough
            "300,  false, PENDING",
            "301,  true,  PARTIAL",  // > 25 %
            "360,  false, PARTIAL",  // 6 of 20 min, still open
            "1199, true,  PARTIAL",
            "1200, true,  COMPLETED",
            "1500, false, COMPLETED",
        )
        fun `status on a required day`(seconds: Double, closed: Boolean, expected: DayStatus) {
            assertEquals(expected, CompletionEvaluator.status(REQUIRED, seconds, target, closed))
        }

        @Test
        fun `non-required days are never failed or partial`() {
            listOf(REST, NOT_SCHEDULED, EXEMPT, BEFORE_START).forEach { req ->
                assertEquals(NOT_APPLICABLE, CompletionEvaluator.status(req, 0.0, target, true))
                assertEquals(NOT_APPLICABLE, CompletionEvaluator.status(req, 900.0, target, true))
                assertEquals(COMPLETED, CompletionEvaluator.status(req, 1200.0, target, true))
            }
        }

        @Test
        fun `boolean routine uses target 1`() {
            assertEquals(COMPLETED, CompletionEvaluator.status(REQUIRED, 1.0, 1.0, true))
            assertEquals(FAILED, CompletionEvaluator.status(REQUIRED, 0.0, 1.0, true))
        }

        @Test
        fun `accumulated floating point timer sessions still complete`() {
            val total = generateSequence { 0.1 }.take(10).sum() // 0.9999999999999999
            assertEquals(COMPLETED, CompletionEvaluator.status(REQUIRED, total, 1.0, true))
        }

        @Test
        fun `target must be positive`() {
            assertThrows<IllegalArgumentException> { CompletionEvaluator.ratio(1.0, 0.0) }
        }
    }

    @Nested
    inner class Schedules {
        private val none = TreeSet<LocalDate>()

        @Test
        fun `daily is required from start date on`() {
            val s = RoutineSchedule(Recurrence.Daily, START, 1.0)
            assertEquals(BEFORE_START, RoutineScheduleEngine.requirementOn(d(-1), s, none, emptySet()))
            assertEquals(REQUIRED, RoutineScheduleEngine.requirementOn(d(0), s, none, emptySet()))
            assertEquals(REQUIRED, RoutineScheduleEngine.requirementOn(d(30), s, none, emptySet()))
        }

        @Test
        fun `weekly mask only requires selected weekdays`() {
            val s = RoutineSchedule(Recurrence.WeeklyDays(setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY)), START, 1.0)
            val req = (0..6).map { RoutineScheduleEngine.requirementOn(d(it), s, none, emptySet()) }
            assertEquals(
                listOf(REQUIRED, NOT_SCHEDULED, REQUIRED, NOT_SCHEDULED, NOT_SCHEDULED, NOT_SCHEDULED, NOT_SCHEDULED),
                req,
            )
        }

        @Test
        fun `grace day overrides any schedule`() {
            val s = RoutineSchedule(Recurrence.Daily, START, 1.0)
            assertEquals(EXEMPT, RoutineScheduleEngine.requirementOn(d(3), s, none, setOf(d(3))))
        }

        @Test
        fun `week days mask round trip`() {
            val days = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.SUNDAY)
            val mask = WeekDaysMask.toMask(days)
            assertEquals(0b100_0101, mask)
            assertEquals(days, WeekDaysMask.fromMask(mask))
            assertEquals(DayOfWeek.entries.toSet(), WeekDaysMask.fromMask(WeekDaysMask.ALL))
        }
    }

    /** "K times in any rolling window of N days". START (d0) is a Monday. */
    @Nested
    inner class TimesInNDays {
        private fun requirements(times: Int, n: Int, done: List<Int>, days: IntRange): List<DayRequirement> {
            val schedule = RoutineSchedule(Recurrence.EveryNDays(n, times), START, 1.0)
            val completions = TreeSet(done.map(::d))
            return days.map { RoutineScheduleEngine.requirementOn(d(it), schedule, completions, emptySet()) }
        }

        @Test
        fun `run 2 in 5 - Monday and Tuesday cover until Friday, Saturday is due`() {
            assertEquals(
                listOf(REQUIRED, REQUIRED, REST, REST, REST, REQUIRED),
                requirements(times = 2, n = 5, done = listOf(0, 1), days = 0..5),
            )
        }

        @Test
        fun `meditate 3 in 5 - Monday drops out of the window on Saturday, Sunday rests`() {
            // Mon, Thu, Fri done → Sat: Tue–Fri hold 2 → due. Sat done → Sun: Wed–Sat hold 3 → rest.
            val req = requirements(times = 3, n = 5, done = listOf(0, 3, 4, 5), days = 5..6)
            assertEquals(listOf(REQUIRED, REST), req)
        }

        @Test
        fun `meditate 4 in 7 - extra completions are allowed and count`() {
            // Mon–Thu done: Fri–Sun rest. Next Monday: Tue–Sun hold only 3 → due.
            assertEquals(
                listOf(REST, REST, REST, REQUIRED),
                requirements(times = 4, n = 7, done = listOf(0, 1, 2, 3), days = 4..7),
            )
            // Doing it on Friday too (a rest day) keeps next Monday at rest: Tue–Sun hold 4.
            assertEquals(REST, requirements(times = 4, n = 7, done = listOf(0, 1, 2, 3, 4), days = 7..7).single())
        }

        @Test
        fun `a lapse keeps every day due until the window is refilled`() {
            assertEquals(
                listOf(REQUIRED, REQUIRED, REQUIRED, REST),
                requirements(times = 2, n = 3, done = listOf(2, 3), days = 1..4),
            )
        }

        @Test
        fun `next due date looks ahead until the window falls short`() {
            val schedule = RoutineSchedule(Recurrence.EveryNDays(5, 2), START, 1.0)
            val completions = TreeSet(listOf(d(0), d(1)))
            assertEquals(d(5), RoutineScheduleEngine.nextDueDate(d(2), schedule, completions))
            assertEquals(d(1), RoutineScheduleEngine.nextDueDate(d(1), schedule, TreeSet(listOf(d(0)))), "Still short → today")
        }

        @Test
        fun `times cannot exceed the interval`() {
            assertThrows<IllegalArgumentException> { Recurrence.EveryNDays(3, 4) }
            assertThrows<IllegalArgumentException> { Recurrence.EveryNDays(3, 0) }
        }
    }

    @Nested
    inner class EveryNDays {
        private val schedule = RoutineSchedule(Recurrence.EveryNDays(3), START, 1.0)

        private fun requirements(values: Map<LocalDate, Double>, days: IntRange): List<DayRequirement> {
            val completions = RoutineScheduleEngine.completionsOf(values, schedule.targetValue)
            return days.map { RoutineScheduleEngine.requirementOn(d(it), schedule, completions, emptySet()) }
        }

        @Test
        fun `completing on D makes D+1 and D+2 rest and D+3 required`() {
            val values = mapOf(d(0) to 1.0)
            assertEquals(listOf(REQUIRED, REST, REST, REQUIRED), requirements(values, 0..3))
        }

        @Test
        fun `doing it early on a rest day restarts the window from that day`() {
            val values = mapOf(d(0) to 1.0, d(1) to 1.0)
            // D+1 was a rest day (still reported as REST), and it becomes the new anchor.
            assertEquals(listOf(REQUIRED, REST, REST, REST, REQUIRED), requirements(values, 0..4))
        }

        @Test
        fun `missed due day stays due (overdue) until completed`() {
            val values = mapOf(d(0) to 1.0, d(5) to 1.0)
            assertEquals(
                listOf(REQUIRED, REST, REST, REQUIRED, REQUIRED, REQUIRED, REST, REST, REQUIRED),
                requirements(values, 0..8),
            )
        }

        @Test
        fun `partial progress does not restart the window`() {
            val s = RoutineSchedule(Recurrence.EveryNDays(3), START, 10.0)
            val values = mapOf(d(0) to 10.0, d(1) to 5.0)
            val completions = RoutineScheduleEngine.completionsOf(values, s.targetValue)
            assertEquals(REQUIRED, RoutineScheduleEngine.requirementOn(d(3), s, completions, emptySet()))
        }

        @Test
        fun `interval of 1 behaves like daily`() {
            val s = RoutineSchedule(Recurrence.EveryNDays(1), START, 1.0)
            val completions = TreeSet(listOf(d(0), d(1)))
            (0..4).forEach { assertEquals(REQUIRED, RoutineScheduleEngine.requirementOn(d(it), s, completions, emptySet())) }
        }

        @Test
        fun `next due date`() {
            val completions = TreeSet(listOf(d(0)))
            assertEquals(d(3), RoutineScheduleEngine.nextDueDate(d(1), schedule, completions))
            assertEquals(d(4), RoutineScheduleEngine.nextDueDate(d(4), schedule, completions), "Overdue -> today")
            assertEquals(START, RoutineScheduleEngine.nextDueDate(d(-5), schedule, TreeSet()))
        }

        @Test
        fun `history engine reports rest days as not applicable and early completion as completed`() {
            val today = d(6)
            val values = mapOf(d(0) to 1.0, d(1) to 1.0)
            val results = RoutineHistoryEngine.evaluate(schedule, d(0), d(10), values, emptySet(), today)
            assertEquals(
                listOf(COMPLETED, COMPLETED, NOT_APPLICABLE, NOT_APPLICABLE, FAILED, FAILED, PENDING),
                results.map { it.status },
            )
        }
    }

    @Nested
    inner class History {
        private val schedule = RoutineSchedule(Recurrence.Daily, START, 10.0)

        @Test
        fun `evaluate stops at today and treats only today as open`() {
            val today = d(2)
            val results = RoutineHistoryEngine.evaluate(schedule, d(0), d(9), mapOf(d(0) to 10.0), emptySet(), today)
            assertEquals(listOf(COMPLETED, FAILED, PENDING), results.map { it.status })
            assertEquals(1.0, results[0].ratio)
        }

        @Test
        fun `streaks - partial and failed break, not applicable and pending are transparent`() {
            val weekly = RoutineSchedule(
                Recurrence.WeeklyDays(setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY)),
                START, 10.0,
            )
            val values = mapOf(
                d(0) to 10.0, d(2) to 10.0, d(4) to 10.0, // week 1: 3 completed
                d(7) to 4.0,                              // Monday wk2: partial -> breaks
                d(9) to 10.0, d(11) to 10.0,              // Wed, Fri wk2
            )
            val today = d(14) // Monday wk3, nothing yet -> PENDING
            val results = RoutineHistoryEngine.evaluate(weekly, d(0), today, values, emptySet(), today)
            assertEquals(Streaks(current = 2, best = 3), StreakCalculator.compute(results))
        }

        @Test
        fun `grace day does not break a streak`() {
            val values = mapOf(d(0) to 10.0, d(2) to 10.0)
            val results = RoutineHistoryEngine.evaluate(schedule, d(0), d(3), values, setOf(d(1)), today = d(3))
            assertEquals(Streaks(current = 2, best = 2), StreakCalculator.compute(results))
        }
    }

    @Nested
    inner class Aggregate {
        private fun r(req: DayRequirement, status: DayStatus) = RoutineDayResult(START, req, 0.0, 0.0, status)

        @Test
        fun `all required completed is green, extra rest-day work is ignored`() {
            assertEquals(
                DayAggregate.ALL_COMPLETED,
                DayAggregator.aggregate(listOf(r(REQUIRED, COMPLETED), r(REST, NOT_APPLICABLE))),
            )
        }

        @Test
        fun `mixed results are amber`() {
            assertEquals(DayAggregate.PARTIAL, DayAggregator.aggregate(listOf(r(REQUIRED, COMPLETED), r(REQUIRED, FAILED))))
            assertEquals(DayAggregate.PARTIAL, DayAggregator.aggregate(listOf(r(REQUIRED, PARTIAL), r(REQUIRED, FAILED))))
        }

        @Test
        fun `only failures is red`() {
            assertEquals(DayAggregate.FAILED, DayAggregator.aggregate(listOf(r(REQUIRED, FAILED), r(REQUIRED, FAILED))))
        }

        @Test
        fun `nothing required or grace day is dark`() {
            assertEquals(DayAggregate.NONE, DayAggregator.aggregate(listOf(r(EXEMPT, NOT_APPLICABLE), r(REST, COMPLETED))))
            assertEquals(DayAggregate.NONE, DayAggregator.aggregate(emptyList()))
        }

        @Test
        fun `today with pending routines is in progress`() {
            assertEquals(DayAggregate.IN_PROGRESS, DayAggregator.aggregate(listOf(r(REQUIRED, COMPLETED), r(REQUIRED, PENDING))))
        }
    }
}
