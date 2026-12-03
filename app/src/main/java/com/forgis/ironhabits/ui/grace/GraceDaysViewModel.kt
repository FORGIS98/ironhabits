package com.forgis.ironhabits.ui.grace

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.forgis.ironhabits.domain.grace.GraceDay
import com.forgis.ironhabits.domain.grace.GraceDayRepository
import com.forgis.ironhabits.domain.grace.ManageGraceDaysUseCase
import com.forgis.ironhabits.domain.time.LogicalDateProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class GraceDaysUiState(
    val loading: Boolean = true,
    val today: LocalDate = LocalDate.MIN,
    /** Today and later, soonest first. */
    val upcoming: List<GraceDay> = emptyList(),
    /** Before today, most recent first. */
    val past: List<GraceDay> = emptyList(),
)

@HiltViewModel
class GraceDaysViewModel @Inject constructor(
    repository: GraceDayRepository,
    private val manage: ManageGraceDaysUseCase,
    private val dates: LogicalDateProvider,
) : ViewModel() {

    val state: StateFlow<GraceDaysUiState> = combine(repository.observeAll(), dates.observeToday()) { days, today ->
        GraceDaysUiState(
            loading = false,
            today = today,
            upcoming = days.filter { it.date >= today }.sortedBy { it.date },
            past = days.filter { it.date < today }.sortedByDescending { it.date },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GraceDaysUiState(today = dates.today()))

    fun add(date: LocalDate, note: String) {
        viewModelScope.launch { manage.add(GraceDay(date, note)) }
    }

    fun remove(day: GraceDay) {
        viewModelScope.launch { manage.remove(day.date) }
    }

    fun restore(day: GraceDay) {
        viewModelScope.launch { manage.add(day) }
    }
}
