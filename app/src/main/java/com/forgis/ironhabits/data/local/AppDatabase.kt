package com.forgis.ironhabits.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.forgis.ironhabits.data.local.converter.HabitTypeConverters
import com.forgis.ironhabits.data.local.dao.HabitDao
import com.forgis.ironhabits.data.local.dao.LifestyleDao
import com.forgis.ironhabits.data.local.dao.ReminderDao
import com.forgis.ironhabits.data.local.entity.HabitEntity
import com.forgis.ironhabits.data.local.entity.HabitLogEntity
import com.forgis.ironhabits.data.local.entity.LifestyleEntity
import com.forgis.ironhabits.data.local.entity.LifestyleLogEntity
import com.forgis.ironhabits.data.local.entity.ReminderEntity

@Database(
    entities = [
        HabitEntity::class,
        HabitLogEntity::class,
        LifestyleEntity::class,
        LifestyleLogEntity::class,
        ReminderEntity::class
    ],
    version = 2,
    exportSchema = false
)
@TypeConverters(HabitTypeConverters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun reminderDao(): ReminderDao
    abstract fun habitDao(): HabitDao
    abstract fun lifestyleDao(): LifestyleDao
}
