package com.forgis.ironhabits.domain.impulse

import com.forgis.ironhabits.domain.grace.GraceDayRepository
import com.forgis.ironhabits.domain.time.LogicalDateProvider
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Persists score snapshots for every closed logical day that still lacks one. The latest snapshot
 * date is the "last evaluated day", so several missed days are caught up in one go.
 *
 * Idempotent and serialised with a mutex, so it can be triggered from several places
 * (app start, day change, before a tap and the WorkManager job) without double-writing.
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
            val range = ImpulseScoreEngine.pendingRolloverRange(habit.createdOn, last?.date, today) ?: return@forEach
            write(habit, range.start, range.endInclusive, last?.score ?: ImpulseScoreEngine.INITIAL_SCORE)
        }
    }

    /**
     * Recomputes the score history of a habit (e.g. after its polarity changed). Days before the
     * last manual reset are left as they were: the reset cut the score off from them.
     */
    suspend fun rebuild(habitId: Long) = mutex.withLock {
        val habit = impulses.getHabit(habitId) ?: return@withLock
        val start = ImpulseScoreEngine.scoringStart(habit)
        val yesterday = dates.today().minusDays(1)
        if (start > yesterday) {
            impulses.replaceSnapshotsFrom(habit.id, start, emptyList())
        } else {
            write(habit, start, yesterday, ImpulseScoreEngine.INITIAL_SCORE)
        }
    }

    /**
     * Replays every habit from [from] (e.g. a past grace day was added or removed), seeding each
     * one with its snapshot of the previous day.
     */
    suspend fun rebuildFrom(from: LocalDate) = mutex.withLock {
        val yesterday = dates.today().minusDays(1)
        impulses.getHabits().forEach { habit ->
            val scoringStart = ImpulseScoreEngine.scoringStart(habit)
            val start = maxOf(from, scoringStart)
            if (start > yesterday) return@forEach
            val seed = if (start == scoringStart) {
                ImpulseScoreEngine.INITIAL_SCORE
            } else {
                impulses.getSnapshotBefore(habit.id, start)?.score ?: ImpulseScoreEngine.INITIAL_SCORE
            }
            write(habit, start, yesterday, seed)
        }
    }

    private suspend fun write(habit: ImpulseHabit, from: LocalDate, to: LocalDate, initialScore: Double) {
        val snapshots = ImpulseScoreEngine.replay(
            habit = habit,
            from = from,
            toInclusive = to,
            initialScore = initialScore,
            taps = impulses.getTaps(habit.id, from, to),
            graceDays = graceDays.getDatesBetween(from, to),
        )
        impulses.replaceSnapshotsFrom(habit.id, from, snapshots)
    }
}
