package com.forgis.ironhabits.domain.time

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * Pure functions that map physical instants onto logical days.
 *
 * A logical day `D` spans `[D at dayStart, D+1 at dayStart)` in local wall-clock time.
 * With `dayStart = 02:00`, Tuesday 01:30 belongs to Monday.
 *
 * Boundaries are computed on the local wall clock, so DST transitions behave the way the
 * user perceives them. If the boundary falls inside a DST gap (e.g. 02:00 on the spring-forward
 * night in Europe/Madrid), the day starts at the first valid instant after the gap.
 */
object LogicalDayMath {

    fun logicalDate(instant: Instant, zone: ZoneId, dayStart: LocalTime): LocalDate =
        instant.atZone(zone)
            .toLocalDateTime()
            .minusNanos(dayStart.toNanoOfDay())
            .toLocalDate()

    /** First instant that belongs to [date]. */
    fun startOf(date: LocalDate, zone: ZoneId, dayStart: LocalTime): Instant =
        date.atTime(dayStart).atZone(zone).toInstant()

    /** First instant that no longer belongs to [date] (exclusive end). */
    fun endExclusiveOf(date: LocalDate, zone: ZoneId, dayStart: LocalTime): Instant =
        startOf(date.plusDays(1), zone, dayStart)
}
