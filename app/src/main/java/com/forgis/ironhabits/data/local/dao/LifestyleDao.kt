package com.forgis.ironhabits.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.forgis.ironhabits.data.local.entity.LifestyleEntity
import com.forgis.ironhabits.data.local.entity.LifestyleLogEntity
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

@Dao
interface LifestyleDao {
    @Query("SELECT * FROM lifestyles WHERE isArchived = 0 ORDER BY sortOrder, id")
    fun observeActiveLifestyles(): Flow<List<LifestyleEntity>>

    @Query("SELECT * FROM lifestyles ORDER BY sortOrder, id")
    suspend fun getAllLifestyles(): List<LifestyleEntity>

    @Insert
    suspend fun insertLifestyle(lifestyle: LifestyleEntity): Long

    @Insert
    suspend fun insertLifestyles(lifestyles: List<LifestyleEntity>)

    @Update
    suspend fun updateLifestyle(lifestyle: LifestyleEntity)

    @Delete
    suspend fun deleteLifestyle(lifestyle: LifestyleEntity)

    @Query("SELECT * FROM lifestyle_logs WHERE lifestyleId = :lifestyleId AND logicalDate = :logicalDate")
    suspend fun getLogForDate(lifestyleId: Long, logicalDate: LocalDate): LifestyleLogEntity?

    @Query(
        "SELECT * FROM lifestyle_logs WHERE lifestyleId = :lifestyleId " +
            "AND logicalDate BETWEEN :startDate AND :endDate ORDER BY logicalDate"
    )
    fun observeLogs(
        lifestyleId: Long,
        startDate: LocalDate,
        endDate: LocalDate
    ): Flow<List<LifestyleLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrReplaceLog(log: LifestyleLogEntity): Long

    @Insert
    suspend fun insertLogs(logs: List<LifestyleLogEntity>)

    @Query("SELECT * FROM lifestyle_logs ORDER BY id")
    suspend fun getAllLogs(): List<LifestyleLogEntity>

    @Query("SELECT * FROM lifestyle_logs ORDER BY logicalDate, id")
    fun observeAllLogs(): Flow<List<LifestyleLogEntity>>

    @Query("DELETE FROM lifestyle_logs")
    suspend fun deleteAllLogs()

    @Query("DELETE FROM lifestyles")
    suspend fun deleteAllLifestyles()
}
