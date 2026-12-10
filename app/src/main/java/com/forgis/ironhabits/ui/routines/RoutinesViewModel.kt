package com.forgis.ironhabits.ui.routines

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.forgis.ironhabits.domain.grace.GraceDayRepository
import com.forgis.ironhabits.domain.routine.CompletionEvaluator
import com.forgis.ironhabits.domain.routine.Routine
import com.forgis.ironhabits.domain.routine.RoutineRepository
import com.forgis.ironhabits.domain.time.LogicalDateProvider
import com.forgis.ironhabits.ui.haptics.HapticEvent
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class RoutinesViewModel @Inject constructor(
    private val repository: RoutineRepository,
    graceDays: GraceDayRepository,
    dates: LogicalDateProvider,
) : ViewModel() {

    private val today = dates.observeToday().stateIn(viewModelScope, SharingStarted.Eagerly, dates.today())

    val state: StateFlow<RoutinesUiState> = today
        .flatMapLatest { day ->
            repository.observeRoutines().flatMapLatest { routines ->
                val from = day.minusDays(RoutinesStateBuilder.lookbackDays(routines))
                combine(repository.observeValuesBetween(from, day), graceDays.observeDates()) { values, grace ->
                    RoutinesStateBuilder.build(day, routines, values, grace)
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RoutinesUiState())

    private val _haptics = MutableSharedFlow<HapticEvent>(extraBufferCapacity = 4)
    val haptics: SharedFlow<HapticEvent> = _haptics.asSharedFlow()

    /** Persists the new order of a subset (one section) of the routines, keeping the others' slots. */
    fun reorder(sectionIds: List<Long>) {
        val all = state.value.week.map { it.routine.id }
        viewModelScope.launch { repository.reorder(RoutinesStateBuilder.mergeOrder(all, sectionIds)) }
    }

    fun toggleBoolean(routine: Routine, date: LocalDate) {
        val done = CompletionEvaluator.isCompleted(state.value.valueOf(routine.id, date), routine.targetValue)
        setValue(routine, date, if (done) 0.0 else 1.0)
    }

    fun setValue(routine: Routine, date: LocalDate, value: Double) {
        val current = state.value
        val old = current.valueOf(routine.id, date)
        _haptics.tryEmit(RoutinesStateBuilder.feedback(current, routine, date, old, value))
        viewModelScope.launch { repository.setValue(routine.id, date, value) }
    }
}
