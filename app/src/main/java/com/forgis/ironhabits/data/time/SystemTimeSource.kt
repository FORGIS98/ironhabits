package com.forgis.ironhabits.data.time

import com.forgis.ironhabits.domain.time.TimeSource
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject

/** Production [TimeSource]. The zone is read on every call so travelling users get correct days. */
class SystemTimeSource @Inject constructor() : TimeSource {
    override fun now(): Instant = Instant.now()
    override fun zone(): ZoneId = ZoneId.systemDefault()
}
