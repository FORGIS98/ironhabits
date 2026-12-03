package com.forgis.ironhabits.domain.counter

import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * Calendar-aware split of an elapsed span: "1 año, 2 meses, 3 días y 04:05:06".
 * Years and months are *complete* calendar units in the local zone (java.time semantics):
 * 15 Jan → 15 Feb is one month, while 31 Jan → 28 Feb is 28 days.
 */
data class ElapsedBreakdown(
    val years: Long,
    val months: Long,
    val days: Long,
    val hours: Long,
    val minutes: Long,
    val seconds: Long,
    val totalDays: Long,
) {
    companion object {
        val ZERO = ElapsedBreakdown(0, 0, 0, 0, 0, 0, 0)

        fun between(start: Instant, end: Instant, zone: ZoneId): ElapsedBreakdown {
            if (!end.isAfter(start)) return ZERO
            val from = LocalDateTime.ofInstant(start, zone)
            val to = LocalDateTime.ofInstant(end, zone)
            if (!to.isAfter(from)) return ZERO // DST fall-back can invert wall clocks briefly

            var cursor = from
            val years = ChronoUnit.YEARS.between(cursor, to).also { cursor = cursor.plusYears(it) }
            val months = ChronoUnit.MONTHS.between(cursor, to).also { cursor = cursor.plusMonths(it) }
            val days = ChronoUnit.DAYS.between(cursor, to).also { cursor = cursor.plusDays(it) }
            val rest = Duration.between(cursor, to)
            return ElapsedBreakdown(
                years = years,
                months = months,
                days = days,
                hours = rest.toHours(),
                minutes = rest.toMinutesPart().toLong(),
                seconds = rest.toSecondsPart().toLong(),
                totalDays = ChronoUnit.DAYS.between(from, to),
            )
        }
    }
}
