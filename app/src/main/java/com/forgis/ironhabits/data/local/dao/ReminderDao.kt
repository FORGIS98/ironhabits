package com.forgis.ironhabits.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import com.forgis.ironhabits.data.local.entity.ReminderEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ReminderDao {

    /** Used by the BOOT_COMPLETED receiver to reschedule every alarm. */
    @Query("SELECT * FROM reminders WHERE enabled = 1")
    suspend fun getEnabled(): List<ReminderEntity>

    @Query("SELECT * FROM reminders ORDER BY id")
    suspend fun getAll(): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE id = :id")
    suspend fun get(id: Long): ReminderEntity?

    @Query("SELECT * FROM reminders WHERE impulseHabitId = :habitId ORDER BY minuteOfDay")
    fun observeForImpulse(habitId: Long): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE routineId = :routineId ORDER BY minuteOfDay")
    fun observeForRoutine(routineId: Long): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE impulseHabitId = :habitId ORDER BY minuteOfDay")
    suspend fun getForImpulse(habitId: Long): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE routineId = :routineId ORDER BY minuteOfDay")
    suspend fun getForRoutine(routineId: Long): List<ReminderEntity>

    @Insert
    suspend fun insertAll(reminders: List<ReminderEntity>): List<Long>

    @Query("DELETE FROM reminders WHERE impulseHabitId = :habitId")
    suspend fun deleteForImpulse(habitId: Long)

    @Query("DELETE FROM reminders WHERE routineId = :routineId")
    suspend fun deleteForRoutine(routineId: Long)

    @Transaction
    suspend fun replaceForImpulse(habitId: Long, reminders: List<ReminderEntity>) {
        deleteForImpulse(habitId)
        insertAll(reminders)
    }

    @Transaction
    suspend fun replaceForRoutine(routineId: Long, reminders: List<ReminderEntity>) {
        deleteForRoutine(routineId)
        insertAll(reminders)
    }
}
