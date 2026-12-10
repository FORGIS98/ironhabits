package com.forgis.ironhabits.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import com.forgis.ironhabits.data.local.entity.ImpulseDailySnapshotEntity
import com.forgis.ironhabits.data.local.entity.ImpulseDayCountRow
import com.forgis.ironhabits.data.local.entity.ImpulseEventEntity
import com.forgis.ironhabits.data.local.entity.ImpulseHabitEntity
import com.forgis.ironhabits.domain.impulse.ImpulseDirection
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.LocalDate

@Dao
interface ImpulseDao {

    // --- Habits -----------------------------------------------------------------------------

    @Query("SELECT * FROM impulse_habits WHERE archived = 0 ORDER BY sortOrder, id")
    fun observeActiveHabits(): Flow<List<ImpulseHabitEntity>>

    @Query("SELECT * FROM impulse_habits ORDER BY sortOrder, id")
    suspend fun getAllHabits(): List<ImpulseHabitEntity>

    @Query("SELECT * FROM impulse_habits WHERE id = :id")
    suspend fun getHabit(id: Long): ImpulseHabitEntity?

    @Insert
    suspend fun insertHabit(habit: ImpulseHabitEntity): Long

    @Update
    suspend fun updateHabit(habit: ImpulseHabitEntity)

    @Query("DELETE FROM impulse_habits WHERE id = :id")
    suspend fun deleteHabit(id: Long)

    @Query("UPDATE impulse_habits SET sortOrder = :sortOrder WHERE id = :id")
    suspend fun setSortOrder(id: Long, sortOrder: Int)

    /** Persists a manual reorder: [ids] get consecutive sort orders in the given order. */
    @Transaction
    suspend fun reorder(ids: List<Long>) {
        ids.forEachIndexed { index, id -> setSortOrder(id, index) }
    }

    @Query("UPDATE impulse_habits SET scoreResetAt = :at, scoreResetOn = :on WHERE id = :id")
    suspend fun setScoreReset(id: Long, at: Instant, on: LocalDate)

    /** Manual reset: the score restarts on [on], so any snapshot from that day on is stale. */
    @Transaction
    suspend fun resetScore(id: Long, at: Instant, on: LocalDate) {
        setScoreReset(id, at, on)
        deleteSnapshotsFrom(id, on)
    }

    // --- Events -----------------------------------------------------------------------------

    @Insert
    suspend fun insertEvent(event: ImpulseEventEntity): Long

    /** Undo: removes the most recent tap of [direction] on [logicalDate]. Returns rows deleted. */
    @Query(
        """
        DELETE FROM impulse_events WHERE id = (
            SELECT id FROM impulse_events
            WHERE habitId = :habitId AND direction = :direction AND logicalDate = :logicalDate
            ORDER BY timestamp DESC, id DESC LIMIT 1
        )
        """,
    )
    suspend fun deleteLatestEvent(habitId: Long, direction: ImpulseDirection, logicalDate: LocalDate): Int

    /** Taps of one habit within `[from, to]`, in the order they happened. */
    @Query(
        "SELECT * FROM impulse_events WHERE habitId = :habitId AND logicalDate BETWEEN :from AND :to " +
            "ORDER BY logicalDate, timestamp, id",
    )
    suspend fun getEvents(habitId: Long, from: LocalDate, to: LocalDate): List<ImpulseEventEntity>

    /** Every tap of [logicalDate], in the order it happened (drives live scores). */
    @Query("SELECT * FROM impulse_events WHERE logicalDate = :logicalDate ORDER BY timestamp, id")
    fun observeEventsOn(logicalDate: LocalDate): Flow<List<ImpulseEventEntity>>

    @Query(
        """
        SELECT logicalDate,
               SUM(CASE WHEN direction = 'POSITIVE' THEN 1 ELSE 0 END) AS positive,
               SUM(CASE WHEN direction = 'NEGATIVE' THEN 1 ELSE 0 END) AS negative
        FROM impulse_events
        WHERE habitId = :habitId AND logicalDate BETWEEN :from AND :to
        GROUP BY logicalDate
        ORDER BY logicalDate
        """,
    )
    suspend fun getDailyCounts(habitId: Long, from: LocalDate, to: LocalDate): List<ImpulseDayCountRow>

    /** Counts per habit and logical date within `[from, to]` (drives the Impulses list). */
    @Query(
        """
        SELECT habitId, logicalDate,
               SUM(CASE WHEN direction = 'POSITIVE' THEN 1 ELSE 0 END) AS positive,
               SUM(CASE WHEN direction = 'NEGATIVE' THEN 1 ELSE 0 END) AS negative
        FROM impulse_events
        WHERE logicalDate BETWEEN :from AND :to
        GROUP BY habitId, logicalDate
        """,
    )
    fun observeCountsBetween(from: LocalDate, to: LocalDate): Flow<List<HabitDateCountRow>>

    // --- Snapshots --------------------------------------------------------------------------

    @Upsert
    suspend fun upsertSnapshots(snapshots: List<ImpulseDailySnapshotEntity>)

    @Query("SELECT * FROM impulse_daily_snapshots WHERE habitId = :habitId ORDER BY logicalDate DESC LIMIT 1")
    suspend fun getLatestSnapshot(habitId: Long): ImpulseDailySnapshotEntity?

    @Query(
        "SELECT * FROM impulse_daily_snapshots WHERE habitId = :habitId AND logicalDate < :date " +
            "ORDER BY logicalDate DESC LIMIT 1",
    )
    suspend fun getSnapshotBefore(habitId: Long, date: LocalDate): ImpulseDailySnapshotEntity?

    @Query("SELECT * FROM impulse_daily_snapshots WHERE habitId = :habitId ORDER BY logicalDate DESC LIMIT 1")
    fun observeLatestSnapshot(habitId: Long): Flow<ImpulseDailySnapshotEntity?>

    @Query(
        "SELECT * FROM impulse_daily_snapshots WHERE habitId = :habitId AND logicalDate >= :from " +
            "ORDER BY logicalDate",
    )
    fun observeSnapshotsSince(habitId: Long, from: LocalDate): Flow<List<ImpulseDailySnapshotEntity>>

    @Query("DELETE FROM impulse_daily_snapshots WHERE habitId = :habitId AND logicalDate >= :from")
    suspend fun deleteSnapshotsFrom(habitId: Long, from: LocalDate)

    /** Latest snapshot of every habit. */
    @Query(
        """
        SELECT s.* FROM impulse_daily_snapshots s
        INNER JOIN (
            SELECT habitId AS hid, MAX(logicalDate) AS maxDate FROM impulse_daily_snapshots GROUP BY habitId
        ) m ON s.habitId = m.hid AND s.logicalDate = m.maxDate
        """,
    )
    fun observeLatestSnapshots(): Flow<List<ImpulseDailySnapshotEntity>>

    /** Atomically replaces every snapshot on/after [from] (rollover and history rebuild). */
    @Transaction
    suspend fun replaceSnapshotsFrom(habitId: Long, from: LocalDate, snapshots: List<ImpulseDailySnapshotEntity>) {
        deleteSnapshotsFrom(habitId, from)
        if (snapshots.isNotEmpty()) upsertSnapshots(snapshots)
    }

    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM impulse_habits")
    suspend fun nextSortOrder(): Int
}

data class HabitDateCountRow(
    val habitId: Long,
    val logicalDate: LocalDate,
    val positive: Int,
    val negative: Int,
)
