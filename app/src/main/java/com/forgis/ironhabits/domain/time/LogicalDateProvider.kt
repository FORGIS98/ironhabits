package com.forgis.ironhabits.domain.time

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The only valid source of "today" in the app.
 *
 * Domain and UI code must never call `LocalDate.now()` / `LocalDateTime.now()`; they ask this
 * provider instead, which shifts the current instant by the configured day start
 * (see [LogicalDayMath]).
 */
@Singleton
class LogicalDateProvider @Inject constructor(
    private val timeSource: TimeSource,
    private val dayStartSource: DayStartSource,
) {

    fun now(): Instant = timeSource.now()

    fun today(): LocalDate = logicalDateOf(timeSource.now())

    fun logicalDateOf(instant: Instant): LocalDate =
        LogicalDayMath.logicalDate(instant, timeSource.zone(), dayStartSource.dayStart.value)

    fun startOf(date: LocalDate): Instant =
        LogicalDayMath.startOf(date, timeSource.zone(), dayStartSource.dayStart.value)

    fun endExclusiveOf(date: LocalDate): Instant =
        LogicalDayMath.endExclusiveOf(date, timeSource.zone(), dayStartSource.dayStart.value)

    /** Instant at which the current logical day closes (used to schedule rollover work). */
    fun nextBoundary(): Instant = endExclusiveOf(today())

    /**
     * Emits the current logical date, then re-emits whenever the day boundary is crossed or the
     * user changes the day-start setting.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeToday(): Flow<LocalDate> =
        dayStartSource.dayStart
            .flatMapLatest {
                flow {
                    while (true) {
                        emit(today())
                        val wait = Duration.between(timeSource.now(), nextBoundary())
                        // +1 ms guarantees we land strictly after the boundary.
                        delay(wait.toMillis().coerceAtLeast(0) + 1)
                    }
                }
            }
            .distinctUntilChanged()
}
