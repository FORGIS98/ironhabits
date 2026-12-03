package com.forgis.ironhabits.domain.impulse

import com.forgis.ironhabits.domain.grace.GraceDayRepository
import com.forgis.ironhabits.domain.time.LogicalDateProvider
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Persists EMA snapshots for every closed logical day that still lacks one.
 *
 * Idempotent and serialised with a mutex, so it can be triggered from several places
 * (app start, day change, and later a WorkManager job) without double-writing.
 */
@Singleton
class ImpulseRolloverUseCase @Inject constructor(
    private val impulses: ImpulseRepository,
    private val graceDays: GraceDayRepository,
    private val dates: LogicalDateProvider,
) {
    private val mutex = Mutex()

    suspend fun closePendingDays() = mutex.withLock {
        val today = dates.today()
        impulses.getHabits().forEach { habit ->
            val last = impulses.getLatestSnapshot(habit.id)
            val range = EmaEngine.pendingRolloverRange(habit.createdOn, last?.date, today) ?: return@forEach
            write(habit, range.start, range.endInclusive, last?.score ?: EmaEngine.INITIAL_SCORE)
        }
    }

    /** Recomputes the whole history of a habit (e.g. after its polarity changed). */
    suspend fun rebuild(habitId: Long) = mutex.withLock {
        val habit = impulses.getHabit(habitId) ?: return@withLock
        val yesterday = dates.today().minusDays(1)
        if (habit.createdOn > yesterday) {
            impulses.replaceSnapshotsFrom(habit.id, habit.createdOn, emptyList())
        } else {
            write(habit, habit.createdOn, yesterday, EmaEngine.INITIAL_SCORE)
        }
    }

    private suspend fun write(habit: ImpulseHabit, from: LocalDate, to: LocalDate, initialScore: Double) {
        val snapshots = EmaEngine.replay(
            polarity = habit.polarity,
            from = from,
            toInclusive = to,
            initialScore = initialScore,
            counts = impulses.getDailyCounts(habit.id, from, to),
            graceDays = graceDays.getDatesBetween(from, to),
            createdOn = habit.createdOn,
        )
        impulses.replaceSnapshotsFrom(habit.id, from, snapshots)
    }
}
