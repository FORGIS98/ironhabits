package com.forgis.ironhabits.domain.util

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

fun Instant.toLogicalDate(
    cutoffMinutes: Int,
    zoneId: ZoneId = ZoneId.systemDefault()
): LocalDate = atZone(zoneId).minusMinutes(cutoffMinutes.toLong()).toLocalDate()
