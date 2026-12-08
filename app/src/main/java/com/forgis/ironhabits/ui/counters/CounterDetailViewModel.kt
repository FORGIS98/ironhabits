package com.forgis.ironhabits.ui.counters

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.forgis.ironhabits.domain.counter.CounterAttempt
import com.forgis.ironhabits.domain.counter.CounterRepository
import com.forgis.ironhabits.domain.time.TimeSource
import com.forgis.ironhabits.ui.navigation.CounterDetailRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.ZoneId
import javax.inject.Inject

data class CounterDetailUiState(
    val loaded: Boolean = false,
    val card: CounterCardUi? = null,
    val attempts: List<CounterAttempt> = emptyList(),
    val zone: ZoneId = ZoneId.systemDefault(),
) {
    val missing: Boolean get() = loaded && card == null
}

@HiltViewModel
class CounterDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: CounterRepository,
    private val time: TimeSource,
) : ViewModel() {

    val counterId = savedStateHandle.toRoute<CounterDetailRoute>().counterId

    val state: StateFlow<CounterDetailUiState> = combine(
        repository.observeCounter(counterId),
        repository.observeAttempts(counterId),
        repository.observeAverageDurations(),
        secondTicker(time::now),
    ) { counter, attempts, averages, now ->
        val zone = time.zone()
        CounterDetailUiState(
            loaded = true,
            card = counter?.toCardUi(now, zone, averages[counterId]),
            attempts = attempts,
            zone = zone,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CounterDetailUiState())

    fun reset(note: String?) {
        viewModelScope.launch { repository.reset(counterId, note) }
    }

    fun undoLastReset() {
        viewModelScope.launch { repository.undoLastReset(counterId) }
    }
}
