package com.forgis.ironhabits.ui.analytics

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.forgis.ironhabits.domain.impulse.DailyImpulseCount
import com.forgis.ironhabits.domain.impulse.ImpulseRepository
import com.forgis.ironhabits.domain.impulse.ImpulseRolloverUseCase
import com.forgis.ironhabits.domain.time.LogicalDateProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ImpulseTrendViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    private val repository: ImpulseRepository,
    rollover: ImpulseRolloverUseCase,
    dates: LogicalDateProvider,
) : ViewModel() {

    private val today = dates.observeToday()
        .onEach { rollover.closePendingDays() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, dates.today())

    private val selectedId = savedState.getStateFlow(KEY_HABIT, NONE)
    private val range = savedState.getStateFlow(KEY_RANGE, TrendRange.MONTH)

    val state: StateFlow<ImpulseTrendUiState> =
        combine(today, repository.observeHabits(), selectedId, range) { day, habits, id, r -> Quad(day, habits, id, r) }
            .flatMapLatest { (day, habits, id, r) ->
                val options = habits.map { HabitOption(it.id, it.name) }
                val habit = habits.firstOrNull { it.id == id } ?: habits.firstOrNull()
                if (habit == null) {
                    flowOf(ImpulseTrendUiState(loading = false, range = r))
                } else {
                    val from = ImpulseTrendBuilder.rangeStart(r, day, habit.createdOn)
                    combine(
                        repository.observeSnapshotsSince(habit.id, from),
                        repository.observeCountsBetween(day, day),
                    ) { snapshots, counts ->
                        val todayCount = counts[habit.id]?.get(day) ?: DailyImpulseCount.EMPTY
                        val points = ImpulseTrendBuilder.points(snapshots, from, day, todayCount)
                        ImpulseTrendUiState(
                            loading = false,
                            habits = options,
                            selectedId = habit.id,
                            range = r,
                            points = points,
                            stats = ImpulseTrendBuilder.stats(points),
                        )
                    }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ImpulseTrendUiState())

    fun selectHabit(id: Long) {
        savedState[KEY_HABIT] = id
    }

    fun selectRange(range: TrendRange) {
        savedState[KEY_RANGE] = range
    }

    private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

    private companion object {
        const val NONE = -1L
        const val KEY_HABIT = "trend_habit"
        const val KEY_RANGE = "trend_range"
    }
}
