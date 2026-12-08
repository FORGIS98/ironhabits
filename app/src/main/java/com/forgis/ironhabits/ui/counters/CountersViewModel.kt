package com.forgis.ironhabits.ui.counters

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.forgis.ironhabits.domain.counter.CounterRepository
import com.forgis.ironhabits.domain.time.TimeSource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CountersUiState(
    val loading: Boolean = true,
    val items: List<CounterCardUi> = emptyList(),
)

@HiltViewModel
class CountersViewModel @Inject constructor(
    private val repository: CounterRepository,
    private val time: TimeSource,
) : ViewModel() {

    val state: StateFlow<CountersUiState> =
        combine(
            repository.observeCounters(),
            repository.observeAverageDurations(),
            secondTicker(time::now),
        ) { counters, averages, now ->
            CountersUiState(loading = false, items = counters.map { it.toCardUi(now, time.zone(), averages[it.id]) })
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CountersUiState())

    fun reset(counterId: Long, note: String?) {
        viewModelScope.launch { repository.reset(counterId, note) }
    }
}
