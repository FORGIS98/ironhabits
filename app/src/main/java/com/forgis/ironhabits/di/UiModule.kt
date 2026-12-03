package com.forgis.ironhabits.di

import com.forgis.ironhabits.ui.haptics.Haptics
import com.forgis.ironhabits.ui.haptics.VibratorHaptics
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class UiModule {
    @Binds
    abstract fun bindHaptics(impl: VibratorHaptics): Haptics
}
