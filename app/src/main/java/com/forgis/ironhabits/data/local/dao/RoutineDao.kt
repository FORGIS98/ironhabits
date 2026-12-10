package com.forgis.ironhabits.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import com.forgis.ironhabits.data.local.entity.RoutineEntity
import com.forgis.ironhabits.data.local.entity.RoutineEntryEntity
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.LocalDate

@Dao
interface RoutineDao {

    // --- Routines ---------------------------------------------------------------------------

    @Query("SELECT * FROM routines WHERE archived = 0 ORDER BY sortOrder, id")
    fun observeActiveRoutines(): Flow<List<RoutineEntity>>

    @Query("SELECT * FROM routines ORDER BY sortOrder, id")
    suspend fun getAllRoutines(): List<RoutineEntity>

    @Query("SELECT * FROM routines WHERE id = :id")
    suspend fun getRoutine(id: Long): RoutineEntity?

    @Insert
    suspend fun insertRoutine(routine: RoutineEntity): Long

    @Update
    suspend fun updateRoutine(routine: RoutineEntity)

    @Query("DELETE FROM routines WHERE id = :id")
    suspend fun deleteRoutine(id: Long)

    @Query("UPDATE routines SET sortOrder = :sortOrder WHERE id = :id")
    suspend fun setSortOrder(id: Long, sortOrder: Int)

    /** Persists a manual reorder: [ids] get consecutive sort orders in the given order. */
    @Transaction
    suspend fun reorder(ids: List<Long>) {
        ids.forEachIndexed { index, id -> setSortOrder(id, index) }
    }

    // --- Entries ----------------------------------------------------------------------------

    @Query("SELECT * FROM routine_entries WHERE routineId = :routineId AND logicalDate = :date")
    suspend fun getEntry(routineId: Long, date: LocalDate): RoutineEntryEntity?

    @Upsert
    suspend fun upsertEntry(entry: RoutineEntryEntity)

    @Query("DELETE FROM routine_entries WHERE routineId = :routineId AND logicalDate = :date")
    suspend fun deleteEntry(routineId: Long, date: LocalDate)

    @Query(
        "SELECT * FROM routine_entries WHERE logicalDate BETWEEN :from AND :to ORDER BY logicalDate",
    )
    fun observeEntriesBetween(from: LocalDate, to: LocalDate): Flow<List<RoutineEntryEntity>>

    @Query(
        "SELECT * FROM routine_entries WHERE routineId = :routineId AND logicalDate BETWEEN :from AND :to " +
            "ORDER BY logicalDate",
    )
    suspend fun getEntriesBetween(routineId: Long, from: LocalDate, to: LocalDate): List<RoutineEntryEntity>

    /**
     * Latest date with progress ≥ [target] strictly before [date]: the anchor of an
     * every-N-days rest window, so the whole history never needs to be loaded.
     */
    @Query(
        "SELECT MAX(logicalDate) FROM routine_entries " +
            "WHERE routineId = :routineId AND logicalDate < :date AND value >= :target",
    )
    suspend fun getLastCompletionBefore(routineId: Long, date: LocalDate, target: Double): LocalDate?

    @Query("SELECT value FROM routine_entries WHERE routineId = :routineId AND logicalDate = :date")
    fun observeValue(routineId: Long, date: LocalDate): Flow<Double?>

    /** Sets the day's total; a non-positive value removes the entry. */
    @Transaction
    suspend fun setValue(routineId: Long, date: LocalDate, value: Double, now: Instant) {
        if (value <= 0.0) deleteEntry(routineId, date) else upsertEntry(RoutineEntryEntity(routineId, date, value, now))
    }

    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM routines")
    suspend fun nextSortOrder(): Int
}
