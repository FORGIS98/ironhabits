package com.forgis.ironhabits.domain.time

import java.time.Instant
import java.time.ZoneId

/**
 * Single abstraction over the wall clock. Nothing outside the data layer may read
 * the system clock directly; everything goes through this so tests can control time.
 */
interface TimeSource {
    fun now(): Instant
    fun zone(): ZoneId
}
