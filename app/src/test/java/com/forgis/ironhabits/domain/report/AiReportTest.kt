package com.forgis.ironhabits.domain.report

import com.forgis.ironhabits.domain.counter.Counter
import com.forgis.ironhabits.domain.counter.CounterAttempt
import com.forgis.ironhabits.domain.impulse.DailyImpulseCount
import com.forgis.ironhabits.domain.impulse.ImpulseDaySnapshot
import com.forgis.ironhabits.domain.impulse.ImpulseHabit
import com.forgis.ironhabits.domain.impulse.ImpulsePolarity
import com.forgis.ironhabits.domain.routine.DayStatus
import com.forgis.ironhabits.domain.routine.MeasureType
import com.forgis.ironhabits.domain.routine.Recurrence
import com.forgis.ironhabits.domain.routine.Routine
import com.forgis.ironhabits.domain.routine.RoutineHistoryBuilder
import com.forgis.ironhabits.ui.report.AiReportJson
import com.forgis.ironhabits.ui.report.AiReportMarkdown
import com.forgis.ironhabits.ui.report.ReportText
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

/** Thursday; the 30-day period is 2026-11-03 .. 2026-12-02. */
private val TODAY = LocalDate.of(2026, 12, 3)
private val NOW = Instant.parse("2026-12-03T18:00:00Z")
private fun d(month: Int, day: Int) = LocalDate.of(2026, month, day)

class AiReportTest {

    private val habit = ImpulseHabit(1, "Agua", null, ImpulsePolarity.POSITIVE_ONLY, d(10, 1), 0)
    private val newHabit = ImpulseHabit(2, "Nuevo", null, ImpulsePolarity.BIDIRECTIONAL, TODAY, 1)

    /** QUANTITY 10/day from Monday 23 Nov: Mon–Fri done, Sat missed, Sun half, Mon–Wed done. */
    private val routine = Routine(7, "Correr", null, MeasureType.QUANTITY, 10.0, "km", Recurrence.Daily, d(11, 23), 0)
    private val values = buildMap {
        (23..27).forEach { put(d(11, it), 10.0) }
        put(d(11, 29), 5.0)
        put(d(11, 30), 10.0)
        put(d(12, 1), 10.0)
        put(d(12, 2), 10.0)
    }
    private val history = RoutineHistoryBuilder.build(TODAY, listOf(routine), mapOf(7L to values), emptySet())

    private val counter = Counter(3, "Sin alcohol", null, NOW.minus(Duration.ofDays(10)), true, Duration.ofDays(20).toMillis(), 0)
    private val attempts = listOf(
        CounterAttempt(1, 3, NOW.minus(Duration.ofDays(60)), NOW.minus(Duration.ofDays(40)), 0, null),
        CounterAttempt(2, 3, NOW.minus(Duration.ofDays(20)), NOW.minus(Duration.ofDays(10)), 0, null),
    )

    private val report = AiReportBuilder.build(
        today = TODAY,
        range = ReportRange.LAST_30,
        now = NOW,
        habits = listOf(habit, newHabit),
        snapshots = mapOf(
            1L to listOf(
                ImpulseDaySnapshot(d(11, 2), 0, 0, -2.0),
                ImpulseDaySnapshot(d(11, 10), 3, 0, 1.5),
                ImpulseDaySnapshot(d(12, 2), 0, 1, 4.0),
            ),
        ),
        counts = mapOf(
            1L to mapOf(d(10, 1) to DailyImpulseCount(5, 0), d(11, 10) to DailyImpulseCount(3, 0), d(12, 1) to DailyImpulseCount(0, 1)),
        ),
        history = history,
        counters = listOf(counter),
        attempts = mapOf(3L to attempts),
        graceDays = setOf(d(11, 15)),
    )

    @Test
    fun `period covers closed days only`() {
        assertEquals(d(11, 3), report.from)
        assertEquals(d(12, 2), report.to)
        assertEquals(1, report.graceDays)
    }

    @Test
    fun `impulse summary`() {
        val i = report.impulses.single() // the habit created today has no closed day yet
        assertEquals(-2.0, i.startScore, 1e-12)
        assertEquals(4.0, i.endScore, 1e-12)
        assertEquals(6.0, i.change, 1e-12)
        assertEquals(Trend.IMPROVING, i.trend)
        assertEquals(1.5, i.minScore, 1e-12)
        assertEquals(3, i.positiveTaps)
        assertEquals(1, i.negativeTaps)
        assertEquals(2, i.activeDays)
        assertEquals(1.0, i.greenShare!!, 1e-12)
    }

    @Test
    fun `routine summary with streaks and breaks`() {
        val r = report.routines.single()
        assertEquals(10, r.requiredDays)
        assertEquals(8, r.completed)
        assertEquals(1, r.partial)
        assertEquals(1, r.failed)
        assertEquals(0.8, r.completionRate!!, 1e-12)
        assertEquals(3, r.currentStreak)
        assertEquals(5, r.bestStreak)
        assertEquals(listOf(BrokenStreak(d(11, 28), 5, DayStatus.FAILED)), r.brokenStreaks)
    }

    @Test
    fun `broken streaks count days before the period but only report breaks inside it`() {
        val days = listOf(
            d(10, 30) to DayStatus.COMPLETED, d(10, 31) to DayStatus.COMPLETED, d(11, 1) to DayStatus.COMPLETED,
            d(11, 2) to DayStatus.NOT_APPLICABLE, d(11, 3) to DayStatus.COMPLETED, d(11, 4) to DayStatus.PARTIAL,
        )
        assertEquals(listOf(BrokenStreak(d(11, 4), 4, DayStatus.PARTIAL)), AiReportBuilder.brokenStreaks(days, d(11, 3)..d(12, 2)))
        assertEquals(emptyList<BrokenStreak>(), AiReportBuilder.brokenStreaks(days, d(11, 5)..d(12, 2)))
    }

    @Test
    fun `weekday correlation`() {
        val byDay = report.weekdays.associateBy { it.day }
        assertEquals(2, byDay.getValue(DayOfWeek.MONDAY).completed)
        assertEquals(1.0, byDay.getValue(DayOfWeek.MONDAY).completionRate!!, 1e-12)
        assertEquals(0.0, byDay.getValue(DayOfWeek.SATURDAY).completionRate!!, 1e-12)
        assertEquals(0.0, byDay.getValue(DayOfWeek.SUNDAY).completionRate!!, 1e-12)
        // Tuesdays in the period: 3, 10, 17, 24 Nov and 1 Dec → (+3 − 1) / 5.
        assertEquals(0.4, byDay.getValue(DayOfWeek.TUESDAY).averageNetTaps, 1e-12)
    }

    @Test
    fun `counter summary`() {
        val c = report.counters.single()
        assertEquals(10, c.currentDays)
        assertEquals(20, c.recordDays)
        assertEquals(1, c.resetsInPeriod)
    }

    @Test
    fun `routine without required days has no rate`() {
        val weekly = Routine(8, "Gym", null, MeasureType.BOOLEAN, 1.0, null, Recurrence.WeeklyDays(setOf(DayOfWeek.SUNDAY)), d(12, 1), 1)
        val h = RoutineHistoryBuilder.build(TODAY, listOf(weekly), emptyMap(), emptySet())
        val r = AiReportBuilder.build(TODAY, ReportRange.LAST_30, NOW, emptyList(), emptyMap(), emptyMap(), h, emptyList(), emptyMap(), emptySet())
        assertNull(r.routines.single().completionRate)
    }

    @Test
    fun `compact json is valid and carries the numbers`() {
        val json = Json.parseToJsonElement(AiReportJson.render(report)).jsonObject
        assertTrue(' ' !in AiReportJson.render(report).substringBefore("\"scoreScale\""), "No whitespace")
        val routineJson = json.getValue("routines").jsonArray.single().jsonObject
        assertEquals(0.8, routineJson.getValue("rate").jsonPrimitive.double, 1e-12)
        assertEquals("daily", routineJson.getValue("recurrence").jsonPrimitive.content)
        assertEquals(5, routineJson.getValue("broken").jsonArray.single().jsonObject.getValue("length").jsonPrimitive.int)
        assertEquals(6.0, json.getValue("impulses").jsonArray.single().jsonObject.getValue("change").jsonPrimitive.double, 1e-12)
    }

    @Test
    fun `markdown has one table row per item and well formed separators`() {
        val text = object : ReportText {
            override fun string(id: Int, vararg args: Any) = when (id) {
                com.forgis.ironhabits.R.string.report_impulses_header -> "| A | B | C | D | E | F | G | H | I | J | K |"
                com.forgis.ironhabits.R.string.report_routines_header -> "| A | B | C | D | E | F | G | H | I |"
                com.forgis.ironhabits.R.string.report_weekdays_header -> "| A | B | C | D | E |"
                else -> "s$id(${args.joinToString()})"
            }
            override fun plural(id: Int, count: Int, vararg args: Any) = "$count d"
            override fun target(routine: Routine) = "10 km"
        }
        val md = AiReportMarkdown.render(report, text).lines()
        assertTrue(md.any { it.startsWith("| Agua | ") })
        assertTrue(md.any { it.startsWith("| Correr | 10 km | ") && it.contains("80\u00A0%") })
        assertEquals(7, md.count { Regex("""^\| (lun|mar|mié|jue|vie|sáb|dom)\.? \|""").containsMatchIn(it) })
        assertTrue("| --- | --- | --- | --- | --- | --- | --- | --- | --- |" in md)
        assertTrue(md.none { it.startsWith("| Nuevo") })
    }
}
