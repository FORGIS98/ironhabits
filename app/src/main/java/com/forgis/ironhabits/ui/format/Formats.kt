package com.forgis.ironhabits.ui.format

import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

/** Locale-pinned formatting helpers (the UI is Spanish-only). Pure, unit-testable. */
object Formats {
    val Locale: Locale = java.util.Locale.forLanguageTag("es-ES")

    val ShortDate: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM", Locale)
    val LongDate: DateTimeFormatter = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", Locale)
    val DayMonthYear: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", Locale)
    val Time: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale)

    fun number(value: Double, maxDecimals: Int = 2): String =
        NumberFormat.getNumberInstance(Locale).apply { maximumFractionDigits = maxDecimals }.format(value)

    /**
     * For pre-filling editable fields: no grouping separator (a grouped "5.000" would be read back
     * as 5), decimal comma.
     */
    fun editable(value: Double, maxDecimals: Int = 2): String =
        NumberFormat.getNumberInstance(Locale).apply {
            maximumFractionDigits = maxDecimals
            isGroupingUsed = false
        }.format(value)

    /** Accepts both "2,5" and "2.5". Returns null for blank / invalid / non-finite input. */
    fun parseNumber(text: String): Double? =
        text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }

    /** Impulse score with explicit sign and two decimals: "+5,64", "−10,07", "0,00". */
    fun signedScore(score: Double): String {
        val body = NumberFormat.getNumberInstance(Locale).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }.format(kotlin.math.abs(score))
        return when {
            body == "0,00" -> body
            score > 0 -> "+$body"
            else -> "−$body"
        }
    }

    /** Ratio in `[0, 1]` as a whole percentage: "84 %". */
    fun percent(ratio: Double): String = "${kotlin.math.round(ratio * 100).toInt()} %"

    /** Stopwatch style: `MM:SS` below one hour, `H:MM:SS` above. */
    fun clock(totalSeconds: Long): String {
        val s = totalSeconds.coerceAtLeast(0)
        val h = s / 3600
        val m = (s % 3600) / 60
        val sec = s % 60
        return if (h > 0) String.format(Locale, "%d:%02d:%02d", h, m, sec) else String.format(Locale, "%02d:%02d", m, sec)
    }

    /**
     * Three quick-add increments scaled to the target's order of magnitude:
     * target 50 → 1, 5, 10 · target 5000 → 100, 500, 1000.
     */
    fun quickSteps(target: Double): List<Double> {
        val base = if (target <= 0) 1.0 else 10.0.pow(floor(log10(target)) - 1).coerceAtLeast(1.0)
        return listOf(base, base * 5, base * 10)
    }
}
