package com.forgis.ironhabits.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.forgis.ironhabits.data.local.entity.ReminderEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders ORDER BY hour, minute, id")
    fun observeAllUnifiedReminders(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE habitId = :habitId ORDER BY hour, minute, id")
    fun observeUnifiedRemindersForHabit(habitId: Long): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE isEnabled = 1 ORDER BY hour, minute, id")
    fun observeEnabledUnifiedReminders(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders ORDER BY id")
    suspend fun getAllUnifiedReminders(): List<ReminderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUnifiedReminder(reminder: ReminderEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUnifiedReminders(reminders: List<ReminderEntity>)

    @Delete
    suspend fun deleteUnifiedReminder(reminder: ReminderEntity)

    @Query("DELETE FROM reminders WHERE habitId = :habitId")
    suspend fun deleteUnifiedRemindersForHabit(habitId: Long)

    @Query("DELETE FROM reminders")
    suspend fun deleteAllUnifiedReminders()
}
