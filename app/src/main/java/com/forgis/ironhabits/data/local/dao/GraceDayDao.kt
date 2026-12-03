package com.forgis.ironhabits.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.forgis.ironhabits.data.local.entity.GraceDayEntity
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Dao
interface GraceDayDao {

    @Query("SELECT * FROM grace_days ORDER BY logicalDate")
    fun observeAll(): Flow<List<GraceDayEntity>>

    @Query("SELECT * FROM grace_days ORDER BY logicalDate")
    suspend fun getAll(): List<GraceDayEntity>

    @Query("SELECT logicalDate FROM grace_days WHERE logicalDate BETWEEN :from AND :to")
    suspend fun getDatesBetween(from: LocalDate, to: LocalDate): List<LocalDate>

    @Upsert
    suspend fun upsert(day: GraceDayEntity)

    @Query("DELETE FROM grace_days WHERE logicalDate = :date")
    suspend fun delete(date: LocalDate)
}
