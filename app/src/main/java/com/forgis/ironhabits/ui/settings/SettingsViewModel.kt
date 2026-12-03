package com.forgis.ironhabits.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.forgis.ironhabits.data.preferences.UserPreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalTime
import javax.inject.Inject

data class SettingsUiState(
    val dayStart: LocalTime,
    val hapticsEnabled: Boolean,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferences: UserPreferencesRepository,
) : ViewModel() {

    val state: StateFlow<SettingsUiState> = preferences.preferences
        .map { SettingsUiState(it.dayStart, it.hapticsEnabled) }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            preferences.preferences.value.let { SettingsUiState(it.dayStart, it.hapticsEnabled) },
        )

    fun setDayStart(time: LocalTime) {
        viewModelScope.launch { preferences.setDayStart(time) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setHapticsEnabled(enabled) }
    }
}
