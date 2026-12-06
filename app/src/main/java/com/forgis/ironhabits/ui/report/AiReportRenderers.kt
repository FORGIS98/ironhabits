package com.forgis.ironhabits.ui.report

import android.content.res.Resources
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import com.forgis.ironhabits.R
import com.forgis.ironhabits.domain.impulse.ImpulsePolarity
import com.forgis.ironhabits.domain.report.AiReport
import com.forgis.ironhabits.domain.report.Trend
import com.forgis.ironhabits.domain.routine.DayStatus
import com.forgis.ironhabits.domain.routine.MeasureType
import com.forgis.ironhabits.domain.routine.Recurrence
import com.forgis.ironhabits.domain.routine.Routine
import com.forgis.ironhabits.ui.format.Formats
import com.forgis.ironhabits.ui.format.routineValueText
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.time.DayOfWeek
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import kotlin.math.roundToLong

enum class ReportFormat { MARKDOWN, JSON }

/** Text lookups for the Markdown report; backed by resources in the app, faked in tests. */
interface ReportText {
    fun string(@StringRes id: Int, vararg args: Any): String
    fun plural(@PluralsRes id: Int, count: Int, vararg args: Any): String
    fun target(routine: Routine): String
}

class ResourcesReportText(private val res: Resources) : ReportText {
    override fun string(id: Int, vararg args: Any): String = res.getString(id, *args)
    override fun plural(id: Int, count: Int, vararg args: Any): String = res.getQuantityString(id, count, *args)
    override fun target(routine: Routine): String = when (routine.measureType) {
        MeasureType.BOOLEAN -> res.getString(R.string.routine_measure_boolean)
        else -> res.routineValueText(routine, routine.targetValue)
    }
}

private val ReportDate: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", Formats.Locale)

private fun Double.round2(): Double = (this * 100).roundToLong() / 100.0

private fun weekdayShort(day: DayOfWeek) = day.getDisplayName(TextStyle.SHORT, Formats.Locale)

/** Human-readable report in Spanish, Markdown tables so LLMs parse it reliably. */
object AiReportMarkdown {

    fun render(report: AiReport, text: ReportText): String = buildString {
        fun line(value: String = "") = appendLine(value)
        fun na(value: String?) = value ?: text.string(R.string.report_na)

        line(text.string(R.string.report_title, text.plural(R.plurals.days_count, report.days, report.days)))
        line()
        line(text.string(R.string.report_period, report.from.format(ReportDate), report.to.format(ReportDate), report.days, report.graceDays))
        line()
        line(text.string(R.string.report_prompt))
        line()

        line(text.string(R.string.report_impulses_title))
        line(text.string(R.string.report_scale_note))
        line()
        if (report.impulses.isEmpty()) {
            line(text.string(R.string.report_none))
        } else {
            table(text.string(R.string.report_impulses_header))
            report.impulses.forEach { i ->
                row(
                    i.name,
                    polarity(i.polarity, text),
                    Formats.signedScore(i.startScore),
                    Formats.signedScore(i.endScore),
                    Formats.signedScore(i.change),
                    trend(i.trend, text),
                    Formats.signedScore(i.minScore),
                    Formats.signedScore(i.maxScore),
                    "+${i.positiveTaps} / −${i.negativeTaps}",
                    i.activeDays.toString(),
                    na(i.greenShare?.let(Formats::percent)),
                )
            }
        }
        line()

        line(text.string(R.string.report_routines_title))
        line()
        if (report.routines.isEmpty()) {
            line(text.string(R.string.report_none))
        } else {
            table(text.string(R.string.report_routines_header))
            report.routines.forEach { r ->
                row(
                    r.routine.name,
                    text.target(r.routine),
                    recurrence(r.routine.recurrence, text),
                    na(r.completionRate?.let(Formats::percent)),
                    r.completed.toString(),
                    r.partial.toString(),
                    r.failed.toString(),
                    text.plural(R.plurals.days_count, r.currentStreak, r.currentStreak),
                    text.plural(R.plurals.days_count, r.bestStreak, r.bestStreak),
                )
            }
            line()
            line(text.string(R.string.report_broken_title))
            val broken = report.routines.flatMap { r -> r.brokenStreaks.map { r.routine.name to it } }.sortedBy { it.second.date }
            if (broken.isEmpty()) line(text.string(R.string.report_broken_none))
            broken.forEach { (name, b) ->
                val status = text.string(if (b.status == DayStatus.PARTIAL) R.string.day_status_partial else R.string.day_status_failed)
                line(text.string(R.string.report_broken_item, name, text.plural(R.plurals.days_count, b.length, b.length), b.date.format(ReportDate), status))
            }
        }
        line()

        line(text.string(R.string.report_weekdays_title))
        line()
        table(text.string(R.string.report_weekdays_header))
        report.weekdays.forEach { w ->
            row(
                weekdayShort(w.day),
                w.requiredDays.toString(),
                w.completed.toString(),
                na(w.completionRate?.let(Formats::percent)),
                Formats.number(w.averageNetTaps.round2()),
            )
        }
        line()

        line(text.string(R.string.report_counters_title))
        line()
        if (report.counters.isEmpty()) line(text.string(R.string.report_none))
        report.counters.forEach { c ->
            val current = text.plural(R.plurals.days_count, c.currentDays.toInt(), c.currentDays.toInt())
            if (c.resettable) {
                val record = text.plural(R.plurals.days_count, c.recordDays.toInt(), c.recordDays.toInt())
                line(text.string(R.string.report_counter_resettable, c.name, current, record, c.resetsInPeriod))
            } else {
                line(text.string(R.string.report_counter_plain, c.name, current))
            }
        }
    }.trimEnd() + "\n"

    private fun StringBuilder.table(header: String) {
        appendLine(header)
        val columns = header.count { it == '|' } - 1
        appendLine("|" + " --- |".repeat(columns))
    }

    /** Pipes inside user text would break the table. */
    private fun StringBuilder.row(vararg cells: String) {
        appendLine(cells.joinToString(" | ", prefix = "| ", postfix = " |") { it.replace("|", "/") })
    }

    private fun polarity(p: ImpulsePolarity, text: ReportText) = text.string(
        when (p) {
            ImpulsePolarity.BIDIRECTIONAL -> R.string.impulse_polarity_bidirectional
            ImpulsePolarity.POSITIVE_ONLY -> R.string.impulse_polarity_positive
            ImpulsePolarity.NEGATIVE_ONLY -> R.string.impulse_polarity_negative
        },
    )

    private fun trend(t: Trend, text: ReportText) = text.string(
        when (t) {
            Trend.IMPROVING -> R.string.report_trend_improving
            Trend.DECLINING -> R.string.report_trend_declining
            Trend.STABLE -> R.string.report_trend_stable
        },
    )

    private fun recurrence(r: Recurrence, text: ReportText): String = when (r) {
        Recurrence.Daily -> text.string(R.string.report_freq_daily)
        is Recurrence.WeeklyDays -> r.days.sorted().joinToString(", ") { weekdayShort(it) }
        is Recurrence.EveryNDays ->
            if (r.times == 1) {
                text.plural(R.plurals.report_freq_interval, r.n, r.n)
            } else {
                text.string(R.string.report_freq_times_interval, r.times, r.n)
            }
    }
}

/** Compact machine-oriented JSON (English keys, 2-decimal numbers, no whitespace). */
object AiReportJson {

    fun render(report: AiReport): String = buildJsonObject {
        putJsonObject("period") {
            put("from", report.from.toString())
            put("to", report.to.toString())
            put("days", report.days)
            put("graceDays", report.graceDays)
        }
        put("scoreScale", "[-47.27, 21.27], starts at 0; >=1 green, >=5 light blue, >=10 bright blue, <=-1 orange, <-10 red, <-20 dark red")
        putJsonArray("impulses") {
            report.impulses.forEach { i ->
                add(
                    buildJsonObject {
                        put("name", i.name)
                        put("polarity", i.polarity.name)
                        put("start", i.startScore.round2())
                        put("end", i.endScore.round2())
                        put("change", i.change.round2())
                        put("trend", i.trend.name)
                        put("min", i.minScore.round2())
                        put("max", i.maxScore.round2())
                        put("pos", i.positiveTaps)
                        put("neg", i.negativeTaps)
                        put("activeDays", i.activeDays)
                        put("greenShare", i.greenShare.json())
                    },
                )
            }
        }
        putJsonArray("routines") {
            report.routines.forEach { r ->
                add(
                    buildJsonObject {
                        put("name", r.routine.name)
                        put("measure", r.routine.measureType.name)
                        put("target", r.routine.targetValue.round2())
                        r.routine.unitLabel?.let { put("unit", it) }
                        put("recurrence", recurrence(r.routine.recurrence))
                        put("required", r.requiredDays)
                        put("completed", r.completed)
                        put("partial", r.partial)
                        put("failed", r.failed)
                        put("rate", r.completionRate.json())
                        put("streak", r.currentStreak)
                        put("bestStreak", r.bestStreak)
                        put(
                            "broken",
                            buildJsonArray {
                                r.brokenStreaks.forEach { b ->
                                    add(
                                        buildJsonObject {
                                            put("date", b.date.toString())
                                            put("length", b.length)
                                            put("status", b.status.name)
                                        },
                                    )
                                }
                            },
                        )
                    },
                )
            }
        }
        putJsonArray("weekdays") {
            report.weekdays.forEach { w ->
                add(
                    buildJsonObject {
                        put("day", w.day.name.take(3))
                        put("required", w.requiredDays)
                        put("completed", w.completed)
                        put("rate", w.completionRate.json())
                        put("avgNetTaps", w.averageNetTaps.round2())
                    },
                )
            }
        }
        putJsonArray("counters") {
            report.counters.forEach { c ->
                add(
                    buildJsonObject {
                        put("name", c.name)
                        put("resettable", c.resettable)
                        put("days", c.currentDays)
                        put("recordDays", c.recordDays)
                        put("resetsInPeriod", c.resetsInPeriod)
                    },
                )
            }
        }
    }.toString()

    private fun Double?.json(): JsonElement = this?.let { JsonPrimitive(it.round2()) } ?: JsonNull

    private fun recurrence(r: Recurrence): String = when (r) {
        Recurrence.Daily -> "daily"
        is Recurrence.WeeklyDays -> "weekly:" + r.days.sorted().joinToString(",") { it.name.take(3) }
        is Recurrence.EveryNDays -> if (r.times == 1) "every:${r.n}d" else "every:${r.times}x${r.n}d"
    }
}
