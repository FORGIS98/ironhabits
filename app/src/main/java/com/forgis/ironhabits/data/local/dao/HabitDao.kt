package com.forgis.ironhabits.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.forgis.ironhabits.data.local.entity.HabitEntity
import com.forgis.ironhabits.data.local.entity.HabitLogEntity
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

@Dao
interface HabitDao {
    @Query("SELECT * FROM habits WHERE isArchived = 0 ORDER BY sortOrder, id")
    fun observeActiveHabits(): Flow<List<HabitEntity>>

    @Query("SELECT * FROM habits ORDER BY sortOrder, id")
    fun observeAllHabits(): Flow<List<HabitEntity>>

    @Query("SELECT * FROM habits ORDER BY sortOrder, id")
    suspend fun getAllHabits(): List<HabitEntity>

    @Query("SELECT * FROM habits WHERE id = :habitId")
    suspend fun getHabit(habitId: Long): HabitEntity?

    @Insert
    suspend fun insertHabit(habit: HabitEntity): Long

    @Insert
    suspend fun insertHabits(habits: List<HabitEntity>)

    @Update
    suspend fun updateHabit(habit: HabitEntity)

    @Query("UPDATE habits SET isArchived = 1 WHERE id = :habitId")
    suspend fun archiveHabit(habitId: Long)

    @Delete
    suspend fun deleteHabit(habit: HabitEntity)

    @Query(
        """
        SELECT * FROM habit_logs
        WHERE habitId = :habitId AND logicalDate BETWEEN :startDate AND :endDate
        ORDER BY logicalDate
        """
    )
    fun observeLogs(
        habitId: Long,
        startDate: LocalDate,
        endDate: LocalDate
    ): Flow<List<HabitLogEntity>>

    @Query("SELECT * FROM habit_logs WHERE habitId = :habitId AND logicalDate = :logicalDate")
    suspend fun getLogForDate(habitId: Long, logicalDate: LocalDate): HabitLogEntity?

    @Query("SELECT * FROM habit_logs WHERE habitId = :habitId AND logicalDate <= :endDate ORDER BY logicalDate")
    suspend fun getLogsThroughDate(habitId: Long, endDate: LocalDate): List<HabitLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrReplaceLog(log: HabitLogEntity): Long

    @Insert
    suspend fun insertLogs(logs: List<HabitLogEntity>)

    @Delete
    suspend fun deleteLog(log: HabitLogEntity)

    @Query("DELETE FROM habit_logs WHERE habitId = :habitId")
    suspend fun deleteLogsForHabit(habitId: Long)

    @Query("SELECT * FROM habit_logs ORDER BY id")
    suspend fun getAllLogs(): List<HabitLogEntity>

    @Query("SELECT * FROM habit_logs ORDER BY logicalDate, id")
    fun observeAllLogs(): Flow<List<HabitLogEntity>>

    @Query("DELETE FROM habit_logs")
    suspend fun deleteAllLogs()

    @Query("DELETE FROM habits")
    suspend fun deleteAllHabits()
}
