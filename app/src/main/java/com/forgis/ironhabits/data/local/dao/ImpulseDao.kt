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

    /** Live counts of a single day for every habit (drives the Impulses list). */
    @Query(
        """
        SELECT habitId AS habitId,
               SUM(CASE WHEN direction = 'POSITIVE' THEN 1 ELSE 0 END) AS positive,
               SUM(CASE WHEN direction = 'NEGATIVE' THEN 1 ELSE 0 END) AS negative
        FROM impulse_events
        WHERE logicalDate = :logicalDate
        GROUP BY habitId
        """,
    )
    fun observeCountsOn(logicalDate: LocalDate): Flow<List<HabitDayCountRow>>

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

    /** Atomically replaces snapshots from `snapshots.first().logicalDate` onwards (history rebuild). */
    @Transaction
    suspend fun replaceSnapshotsFrom(habitId: Long, snapshots: List<ImpulseDailySnapshotEntity>) {
        val first = snapshots.minOfOrNull { it.logicalDate } ?: return
        deleteSnapshotsFrom(habitId, first)
        upsertSnapshots(snapshots)
    }
}

data class HabitDayCountRow(
    val habitId: Long,
    val positive: Int,
    val negative: Int,
)
