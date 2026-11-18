package com.forgis.ironhabits.data.repository

import com.forgis.ironhabits.data.local.dao.HabitDao
import com.forgis.ironhabits.data.local.dao.LifestyleDao
import com.forgis.ironhabits.data.local.dao.ReminderDao
import com.forgis.ironhabits.data.local.entity.HabitEntity
import com.forgis.ironhabits.data.local.entity.HabitLogEntity
import com.forgis.ironhabits.data.local.entity.LifestyleEntity
import com.forgis.ironhabits.data.local.entity.LifestyleLogEntity
import com.forgis.ironhabits.data.local.entity.ReminderEntity
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class OfflineHabitRepository @Inject constructor(
    private val habitDao: HabitDao,
    private val lifestyleDao: LifestyleDao,
    private val reminderDao: ReminderDao
) {
    val activeHabits: Flow<List<HabitEntity>> = habitDao.observeActiveHabits()
    val habitLogs: Flow<List<HabitLogEntity>> = habitDao.observeAllLogs()
    val activeLifestyles: Flow<List<LifestyleEntity>> = lifestyleDao.observeActiveLifestyles()
    val lifestyleLogs: Flow<List<LifestyleLogEntity>> = lifestyleDao.observeAllLogs()
    val reminders: Flow<List<ReminderEntity>> = reminderDao.observeAllUnifiedReminders()

    suspend fun insertHabit(habit: HabitEntity) = habitDao.insertHabit(habit)
    suspend fun updateHabit(habit: HabitEntity) = habitDao.updateHabit(habit)
    suspend fun archiveHabit(habitId: Long) = habitDao.archiveHabit(habitId)
    suspend fun getHabit(habitId: Long) = habitDao.getHabit(habitId)
    suspend fun getHabitLog(habitId: Long, date: LocalDate) = habitDao.getLogForDate(habitId, date)
    suspend fun getHabitLogsThroughDate(habitId: Long, date: LocalDate) =
        habitDao.getLogsThroughDate(habitId, date)
    suspend fun saveHabitLog(log: HabitLogEntity) = habitDao.insertOrReplaceLog(log)
    suspend fun deleteRemindersForHabit(habitId: Long) =
        reminderDao.deleteUnifiedRemindersForHabit(habitId)

    suspend fun insertLifestyle(lifestyle: LifestyleEntity) = lifestyleDao.insertLifestyle(lifestyle)
    suspend fun updateLifestyle(lifestyle: LifestyleEntity) = lifestyleDao.updateLifestyle(lifestyle)
    suspend fun deleteLifestyle(lifestyle: LifestyleEntity) = lifestyleDao.deleteLifestyle(lifestyle)
    suspend fun getLifestyleLog(lifestyleId: Long, date: LocalDate) =
        lifestyleDao.getLogForDate(lifestyleId, date)
    suspend fun saveLifestyleLog(log: LifestyleLogEntity) = lifestyleDao.insertOrReplaceLog(log)

    suspend fun saveReminder(reminder: ReminderEntity) =
        reminderDao.insertUnifiedReminder(reminder)
    suspend fun deleteReminder(reminder: ReminderEntity) =
        reminderDao.deleteUnifiedReminder(reminder)
}
