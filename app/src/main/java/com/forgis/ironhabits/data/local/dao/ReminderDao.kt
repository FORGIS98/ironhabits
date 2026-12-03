package com.forgis.ironhabits.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.forgis.ironhabits.data.local.entity.ReminderEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ReminderDao {

    /** Used by the BOOT_COMPLETED receiver to reschedule every alarm. */
    @Query("SELECT * FROM reminders WHERE enabled = 1")
    suspend fun getEnabled(): List<ReminderEntity>

    @Query("SELECT * FROM reminders ORDER BY id")
    suspend fun getAll(): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE impulseHabitId = :habitId ORDER BY minuteOfDay")
    fun observeForImpulse(habitId: Long): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE routineId = :routineId ORDER BY minuteOfDay")
    fun observeForRoutine(routineId: Long): Flow<List<ReminderEntity>>

    @Insert
    suspend fun insert(reminder: ReminderEntity): Long

    @Update
    suspend fun update(reminder: ReminderEntity)

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun delete(id: Long)
}
