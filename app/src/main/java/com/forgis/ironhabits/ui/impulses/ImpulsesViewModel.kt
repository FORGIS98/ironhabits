package com.forgis.ironhabits.ui.impulses

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.forgis.ironhabits.domain.impulse.ImpulseDirection
import com.forgis.ironhabits.domain.impulse.ImpulseRepository
import com.forgis.ironhabits.domain.impulse.ImpulseRolloverUseCase
import com.forgis.ironhabits.domain.time.LogicalDateProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ImpulsesViewModel @Inject constructor(
    private val repository: ImpulseRepository,
    private val rollover: ImpulseRolloverUseCase,
    dates: LogicalDateProvider,
) : ViewModel() {

    /** Each new logical day first closes the pending days, so live scores build on fresh snapshots. */
    private val today = dates.observeToday()
        .onEach { rollover.closePendingDays() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, dates.today())

    val state: StateFlow<ImpulsesUiState> = today
        .flatMapLatest { day ->
            combine(
                repository.observeHabits(),
                repository.observeCountsBetween(day.minusDays(6), day),
                repository.observeLatestSnapshots(),
                repository.observeTapsOn(day),
            ) { habits, counts, snapshots, taps -> ImpulsesStateBuilder.build(day, habits, counts, snapshots, taps) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ImpulsesUiState())

    /** Closes any pending day first, so the tap lands on an up-to-date score. */
    fun tap(habitId: Long, direction: ImpulseDirection) {
        viewModelScope.launch {
            rollover.closePendingDays()
            repository.recordTap(habitId, direction)
        }
    }

    fun reorder(ids: List<Long>) {
        viewModelScope.launch { repository.reorder(ids) }
    }

    fun undo(habitId: Long, direction: ImpulseDirection) {
        viewModelScope.launch { repository.undoLastTap(habitId, direction) }
    }
}
