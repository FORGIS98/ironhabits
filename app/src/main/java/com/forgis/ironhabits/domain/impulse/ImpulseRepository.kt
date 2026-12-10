package com.forgis.ironhabits.domain.impulse

import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.LocalDate

data class ImpulseHabit(
    val id: Long,
    val name: String,
    val description: String?,
    val polarity: ImpulsePolarity,
    val createdOn: LocalDate,
    val sortOrder: Int,
    /** Moment of the last manual score reset; taps up to it no longer count toward the score. */
    val scoreResetAt: Instant? = null,
    /** Logical date of [scoreResetAt]: the score restarts from neutral on this day. */
    val scoreResetOn: LocalDate? = null,
)

data class ImpulseHabitDraft(
    val name: String,
    val description: String?,
    val polarity: ImpulsePolarity,
)

interface ImpulseRepository {
    fun observeHabits(): Flow<List<ImpulseHabit>>
    suspend fun getHabits(): List<ImpulseHabit>
    suspend fun getHabit(id: Long): ImpulseHabit?

    /** Creates the habit with `createdOn` = current logical date. */
    suspend fun create(draft: ImpulseHabitDraft): Long
    suspend fun update(id: Long, draft: ImpulseHabitDraft)
    suspend fun delete(id: Long)

    /** Stores [ids] as the new display order (first = top). */
    suspend fun reorder(ids: List<Long>)

    /** Records a tap now, attributed to the current logical date. */
    suspend fun recordTap(habitId: Long, direction: ImpulseDirection)

    /** Removes the latest tap of [direction] on the current logical date. */
    suspend fun undoLastTap(habitId: Long, direction: ImpulseDirection): Boolean

    /**
     * Restarts the score from neutral now: today's earlier taps stop counting and later snapshots are
     * dropped. Name, polarity and the tap history itself are kept.
     */
    suspend fun resetScore(habitId: Long)

    /** Per habit, per logical date counts within `[from, to]`. */
    fun observeCountsBetween(from: LocalDate, to: LocalDate): Flow<Map<Long, Map<LocalDate, DailyImpulseCount>>>
    suspend fun getDailyCounts(habitId: Long, from: LocalDate, to: LocalDate): Map<LocalDate, DailyImpulseCount>

    /** Per habit, the taps of logical [date] in the order they happened (drives live scores). */
    fun observeTapsOn(date: LocalDate): Flow<Map<Long, List<ImpulseTap>>>

    /** Taps of one habit within `[from, to]`, per logical date, in the order they happened. */
    suspend fun getTaps(habitId: Long, from: LocalDate, to: LocalDate): Map<LocalDate, List<ImpulseTap>>

    /** Latest closed-day snapshot of every habit that has one. */
    fun observeLatestSnapshots(): Flow<Map<Long, ImpulseDaySnapshot>>
    suspend fun getLatestSnapshot(habitId: Long): ImpulseDaySnapshot?

    /** Latest snapshot strictly before [date]: the seed for a partial replay. */
    suspend fun getSnapshotBefore(habitId: Long, date: LocalDate): ImpulseDaySnapshot?

    /** Closed-day snapshots of one habit on/after [from], oldest first. */
    fun observeSnapshotsSince(habitId: Long, from: LocalDate): Flow<List<ImpulseDaySnapshot>>

    /** Deletes snapshots on/after [from] and stores [snapshots] atomically. */
    suspend fun replaceSnapshotsFrom(habitId: Long, from: LocalDate, snapshots: List<ImpulseDaySnapshot>)
}
