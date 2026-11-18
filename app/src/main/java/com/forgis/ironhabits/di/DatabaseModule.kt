package com.forgis.ironhabits.di

import android.content.Context
import androidx.room.Room
import com.forgis.ironhabits.data.local.AppDatabase
import com.forgis.ironhabits.data.local.dao.HabitDao
import com.forgis.ironhabits.data.local.dao.LifestyleDao
import com.forgis.ironhabits.data.local.dao.ReminderDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideAppDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, DATABASE_NAME)
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()

    @Provides
    fun provideReminderDao(database: AppDatabase): ReminderDao = database.reminderDao()

    @Provides
    fun provideHabitDao(database: AppDatabase): HabitDao = database.habitDao()

    @Provides
    fun provideLifestyleDao(database: AppDatabase): LifestyleDao = database.lifestyleDao()

    private const val DATABASE_NAME = "ironhabits.db"
}
