package com.forgis.ironhabits.ui.counters

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.forgis.ironhabits.domain.counter.CounterDraft
import com.forgis.ironhabits.domain.counter.CounterRepository
import com.forgis.ironhabits.domain.time.TimeSource
import com.forgis.ironhabits.ui.navigation.CounterEditorRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import javax.inject.Inject

data class CounterEditorState(
    val isNew: Boolean,
    val loaded: Boolean,
    val name: String = "",
    val description: String = "",
    val date: LocalDate = LocalDate.MIN,
    val time: LocalTime = LocalTime.MIDNIGHT,
    val resettable: Boolean = false,
    val maxDate: LocalDate = LocalDate.MAX,
    val isFuture: Boolean = false,
    val finished: Boolean = false,
) {
    val canSave: Boolean get() = loaded && name.isNotBlank() && !isFuture
}

@HiltViewModel
class CounterEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: CounterRepository,
    private val timeSource: TimeSource,
) : ViewModel() {

    private val counterId = savedStateHandle.toRoute<CounterEditorRoute>().counterId
    private val isNew = counterId == CounterEditorRoute.NEW

    private val _state = MutableStateFlow(initialState())
    val state: StateFlow<CounterEditorState> = _state.asStateFlow()

    init {
        if (!isNew) {
            viewModelScope.launch {
                val counter = repository.getCounter(counterId)
                _state.update {
                    if (counter == null) {
                        it.copy(finished = true)
                    } else {
                        val start = LocalDateTime.ofInstant(counter.startedAt, timeSource.zone())
                        it.copy(
                            loaded = true,
                            name = counter.name,
                            description = counter.description.orEmpty(),
                            date = start.toLocalDate(),
                            time = start.toLocalTime().truncatedTo(ChronoUnit.MINUTES),
                            resettable = counter.resettable,
                        ).validated()
                    }
                }
            }
        }
    }

    private fun initialState(): CounterEditorState {
        val now = LocalDateTime.ofInstant(timeSource.now(), timeSource.zone())
        return CounterEditorState(
            isNew = isNew,
            loaded = isNew,
            date = now.toLocalDate(),
            time = now.toLocalTime().truncatedTo(ChronoUnit.MINUTES),
            maxDate = now.toLocalDate(),
        )
    }

    fun onNameChange(value: String) = _state.update { it.copy(name = value) }
    fun onDescriptionChange(value: String) = _state.update { it.copy(description = value) }
    fun onDateChange(value: LocalDate) = _state.update { it.copy(date = value).validated() }
    fun onTimeChange(value: LocalTime) = _state.update { it.copy(time = value).validated() }
    fun onResettableChange(value: Boolean) = _state.update { it.copy(resettable = value) }

    fun save() {
        val s = _state.value
        if (!s.canSave) return
        viewModelScope.launch {
            val draft = CounterDraft(s.name, s.description, s.startInstant(), s.resettable)
            if (isNew) repository.create(draft) else repository.update(counterId, draft)
            _state.update { it.copy(finished = true) }
        }
    }

    fun delete() {
        if (isNew) return
        viewModelScope.launch {
            repository.delete(counterId)
            _state.update { it.copy(finished = true) }
        }
    }

    private fun CounterEditorState.startInstant(): Instant =
        LocalDateTime.of(date, time).atZone(timeSource.zone()).toInstant()

    private fun CounterEditorState.validated(): CounterEditorState {
        val now = timeSource.now()
        // Allow up to the current minute: the picker has minute precision.
        return copy(
            isFuture = startInstant().isAfter(now.plusSeconds(60)),
            maxDate = LocalDateTime.ofInstant(now, timeSource.zone()).toLocalDate(),
        )
    }
}
