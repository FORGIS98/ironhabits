package com.forgis.ironhabits.ui.counters

import com.forgis.ironhabits.domain.counter.Counter
import com.forgis.ironhabits.domain.counter.ElapsedBreakdown
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

data class CounterCardUi(
    val counter: Counter,
    val breakdown: ElapsedBreakdown,
    val currentMillis: Long,
    /** max(best finished attempt, current run). */
    val recordMillis: Long,
    /** Mean of the finished attempts; `null` until the first reset. */
    val averageMillis: Long?,
)

internal fun Counter.toCardUi(now: Instant, zone: ZoneId, averageMillis: Long?): CounterCardUi {
    val current = Duration.between(startedAt, now).toMillis().coerceAtLeast(0)
    return CounterCardUi(
        counter = this,
        breakdown = ElapsedBreakdown.between(startedAt, now, zone),
        currentMillis = current,
        recordMillis = maxOf(bestDurationMillis, current),
        averageMillis = averageMillis,
    )
}

/** Emits [now] aligned to whole seconds, so every counter on screen ticks in sync. */
internal fun secondTicker(now: () -> Instant): Flow<Instant> = flow {
    while (true) {
        val instant = now()
        emit(instant)
        delay(1_000 - instant.toEpochMilli() % 1_000)
    }
}
