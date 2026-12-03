package com.forgis.ironhabits.ui.analytics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.forgis.ironhabits.domain.routine.ObserveRoutineHistoryUseCase
import com.forgis.ironhabits.domain.routine.RoutineHistory
import com.forgis.ironhabits.domain.time.LogicalDateProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class HeatmapsUiState(
    val loading: Boolean = true,
    val history: RoutineHistory? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HeatmapsViewModel @Inject constructor(
    observeHistory: ObserveRoutineHistoryUseCase,
    dates: LogicalDateProvider,
) : ViewModel() {

    val state: StateFlow<HeatmapsUiState> = dates.observeToday()
        .flatMapLatest { observeHistory(it) }
        .map { HeatmapsUiState(loading = false, history = it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HeatmapsUiState())
}
