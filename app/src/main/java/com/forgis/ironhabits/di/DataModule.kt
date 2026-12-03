package com.forgis.ironhabits.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import com.forgis.ironhabits.data.local.AppDatabase
import com.forgis.ironhabits.data.local.AppMigrations
import com.forgis.ironhabits.data.local.dao.BackupDao
import com.forgis.ironhabits.data.local.dao.CounterDao
import com.forgis.ironhabits.data.local.dao.GraceDayDao
import com.forgis.ironhabits.data.local.dao.ImpulseDao
import com.forgis.ironhabits.data.local.dao.ReminderDao
import com.forgis.ironhabits.data.local.dao.RoutineDao
import com.forgis.ironhabits.data.preferences.UserPreferencesRepository
import com.forgis.ironhabits.data.time.SystemTimeSource
import com.forgis.ironhabits.domain.time.DayStartSource
import com.forgis.ironhabits.domain.time.TimeSource
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, AppDatabase.NAME)
            .addMigrations(*AppMigrations.ALL)
            .build()

    @Provides fun provideImpulseDao(db: AppDatabase): ImpulseDao = db.impulseDao()
    @Provides fun provideRoutineDao(db: AppDatabase): RoutineDao = db.routineDao()
    @Provides fun provideCounterDao(db: AppDatabase): CounterDao = db.counterDao()
    @Provides fun provideGraceDayDao(db: AppDatabase): GraceDayDao = db.graceDayDao()
    @Provides fun provideReminderDao(db: AppDatabase): ReminderDao = db.reminderDao()
    @Provides fun provideBackupDao(db: AppDatabase): BackupDao = db.backupDao()

    @Provides
    @Singleton
    fun providePreferencesDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(
            scope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
            produceFile = { context.preferencesDataStoreFile("user_preferences") },
        )
}

@Module
@InstallIn(SingletonComponent::class)
abstract class TimeModule {
    @Binds
    abstract fun bindTimeSource(impl: SystemTimeSource): TimeSource

    @Binds
    abstract fun bindDayStartSource(impl: UserPreferencesRepository): DayStartSource
}
