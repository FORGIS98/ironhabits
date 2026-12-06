package com.forgis.ironhabits.ui.analytics

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.forgis.ironhabits.domain.grace.GraceDay
import com.forgis.ironhabits.domain.grace.ManageGraceDaysUseCase
import com.forgis.ironhabits.domain.impulse.ImpulseRepository
import com.forgis.ironhabits.domain.routine.ObserveRoutineHistoryUseCase
import com.forgis.ironhabits.domain.time.LogicalDateProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CalendarViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    observeHistory: ObserveRoutineHistoryUseCase,
    impulses: ImpulseRepository,
    dates: LogicalDateProvider,
    private val graceDays: ManageGraceDaysUseCase,
) : ViewModel() {

    private val today = dates.observeToday().stateIn(viewModelScope, SharingStarted.Eagerly, dates.today())
    /** ISO "yyyy-MM"; empty = current month. */
    private val monthKey = savedState.getStateFlow(KEY_MONTH, "")
    private val selectedEpochDay = savedState.getStateFlow(KEY_SELECTED, NONE)

    private val selectedImpulses = selectedEpochDay.flatMapLatest { epochDay ->
        if (epochDay == NONE) {
            flowOf(emptyList())
        } else {
            val date = LocalDate.ofEpochDay(epochDay)
            combine(impulses.observeHabits(), impulses.observeCountsBetween(date, date)) { habits, counts ->
                habits.mapNotNull { habit ->
                    counts[habit.id]?.get(date)?.takeIf { it.hasActivity }?.let { habit.name to it }
                }
            }
        }
    }

    val state: StateFlow<CalendarUiState> = today
        .flatMapLatest { day ->
            combine(observeHistory(day), monthKey, selectedEpochDay, selectedImpulses) { history, key, selected, impulseCounts ->
                val current = YearMonth.from(day)
                val earliest = CalendarBuilder.earliestMonth(history)
                val month = (key.takeIf { it.isNotEmpty() }?.let(YearMonth::parse) ?: current)
                    .coerceIn(earliest, current)
                val cells = CalendarBuilder.cells(month, history)
                CalendarUiState(
                    loading = false,
                    hasRoutines = history.timelines.isNotEmpty(),
                    month = month,
                    cells = cells,
                    summary = CalendarBuilder.summary(cells),
                    canGoPrevious = month > earliest,
                    canGoNext = month < current,
                    detail = selected.takeIf { it != NONE }
                        ?.let(LocalDate::ofEpochDay)
                        ?.takeIf { it <= day }
                        ?.let { CalendarBuilder.detail(it, history).copy(impulses = impulseCounts) },
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CalendarUiState())

    fun previousMonth() = shiftMonth(-1)
    fun nextMonth() = shiftMonth(1)

    fun selectDay(date: LocalDate) {
        savedState[KEY_SELECTED] = date.toEpochDay()
    }

    /** Marks or unmarks [date] as a grace day (impulse score history is replayed if needed). */
    fun setGrace(date: LocalDate, grace: Boolean) {
        viewModelScope.launch {
            if (grace) graceDays.add(GraceDay(date, null)) else graceDays.remove(date)
        }
    }

    fun dismissDay() {
        savedState[KEY_SELECTED] = NONE
    }

    private fun shiftMonth(delta: Long) {
        savedState[KEY_MONTH] = state.value.month.plusMonths(delta).toString()
    }

    private fun YearMonth.coerceIn(min: YearMonth, max: YearMonth): YearMonth =
        if (this < min) min else if (this > max) max else this

    private companion object {
        const val NONE = Long.MIN_VALUE
        const val KEY_MONTH = "calendar_month"
        const val KEY_SELECTED = "calendar_selected_day"
    }
}
