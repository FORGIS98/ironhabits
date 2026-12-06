package com.forgis.ironhabits.domain.grace

import com.forgis.ironhabits.domain.impulse.ImpulseRolloverUseCase
import com.forgis.ironhabits.domain.time.LogicalDateProvider
import javax.inject.Inject

/**
 * Adds or removes grace days. Routines read grace days live, but impulse score snapshots of closed
 * days are persisted, so changing a past day replays every habit from that day on.
 */
class ManageGraceDaysUseCase @Inject constructor(
    private val repository: GraceDayRepository,
    private val rollover: ImpulseRolloverUseCase,
    private val dates: LogicalDateProvider,
) {
    suspend fun add(day: GraceDay) {
        repository.add(day.copy(note = day.note?.trim()?.ifEmpty { null }))
        replayIfClosed(day.date)
    }

    suspend fun remove(date: java.time.LocalDate) {
        repository.remove(date)
        replayIfClosed(date)
    }

    private suspend fun replayIfClosed(date: java.time.LocalDate) {
        if (date < dates.today()) rollover.rebuildFrom(date)
    }
}
