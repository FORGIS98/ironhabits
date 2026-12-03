package com.forgis.ironhabits.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.forgis.ironhabits.data.local.dao.BackupDao
import com.forgis.ironhabits.data.local.dao.CounterDao
import com.forgis.ironhabits.data.local.dao.GraceDayDao
import com.forgis.ironhabits.data.local.dao.ImpulseDao
import com.forgis.ironhabits.data.local.dao.ReminderDao
import com.forgis.ironhabits.data.local.dao.RoutineDao
import com.forgis.ironhabits.data.local.entity.CounterAttemptEntity
import com.forgis.ironhabits.data.local.entity.CounterEntity
import com.forgis.ironhabits.data.local.entity.GraceDayEntity
import com.forgis.ironhabits.data.local.entity.ImpulseDailySnapshotEntity
import com.forgis.ironhabits.data.local.entity.ImpulseEventEntity
import com.forgis.ironhabits.data.local.entity.ImpulseHabitEntity
import com.forgis.ironhabits.data.local.entity.ReminderEntity
import com.forgis.ironhabits.data.local.entity.RoutineEntity
import com.forgis.ironhabits.data.local.entity.RoutineEntryEntity

@Database(
    entities = [
        ImpulseHabitEntity::class,
        ImpulseEventEntity::class,
        ImpulseDailySnapshotEntity::class,
        RoutineEntity::class,
        RoutineEntryEntity::class,
        CounterEntity::class,
        CounterAttemptEntity::class,
        GraceDayEntity::class,
        ReminderEntity::class,
    ],
    version = AppDatabase.VERSION,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun impulseDao(): ImpulseDao
    abstract fun routineDao(): RoutineDao
    abstract fun counterDao(): CounterDao
    abstract fun graceDayDao(): GraceDayDao
    abstract fun reminderDao(): ReminderDao
    abstract fun backupDao(): BackupDao

    companion object {
        const val VERSION = 1
        const val NAME = "ironhabits.db"
    }
}
