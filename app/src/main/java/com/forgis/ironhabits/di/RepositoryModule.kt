package com.forgis.ironhabits.di

import com.forgis.ironhabits.data.repository.CounterRepositoryImpl
import com.forgis.ironhabits.data.repository.GraceDayRepositoryImpl
import com.forgis.ironhabits.data.repository.ImpulseRepositoryImpl
import com.forgis.ironhabits.data.repository.ReminderRepositoryImpl
import com.forgis.ironhabits.data.repository.RoutineRepositoryImpl
import com.forgis.ironhabits.domain.counter.CounterRepository
import com.forgis.ironhabits.domain.grace.GraceDayRepository
import com.forgis.ironhabits.domain.impulse.ImpulseRepository
import com.forgis.ironhabits.domain.reminder.ReminderRepository
import com.forgis.ironhabits.domain.reminder.ReminderScheduler
import com.forgis.ironhabits.notifications.AlarmReminderScheduler
import com.forgis.ironhabits.domain.routine.RoutineRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds abstract fun bindImpulses(impl: ImpulseRepositoryImpl): ImpulseRepository
    @Binds abstract fun bindRoutines(impl: RoutineRepositoryImpl): RoutineRepository
    @Binds abstract fun bindCounters(impl: CounterRepositoryImpl): CounterRepository
    @Binds abstract fun bindGraceDays(impl: GraceDayRepositoryImpl): GraceDayRepository
    @Binds abstract fun bindReminders(impl: ReminderRepositoryImpl): ReminderRepository
    @Binds abstract fun bindReminderScheduler(impl: AlarmReminderScheduler): ReminderScheduler
}
