package com.forgis.ironhabits.ui.routines

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.forgis.ironhabits.domain.routine.RoutineRepository
import com.forgis.ironhabits.domain.time.LogicalDateProvider
import com.forgis.ironhabits.domain.reminder.ReminderDraft
import com.forgis.ironhabits.domain.reminder.ReminderRepository
import com.forgis.ironhabits.domain.reminder.ReminderScheduler
import com.forgis.ironhabits.domain.reminder.ReminderTarget
import com.forgis.ironhabits.domain.reminder.toDraft
import com.forgis.ironhabits.ui.navigation.RoutineEditorRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class RoutineEditorState(
    val isNew: Boolean,
    val today: LocalDate,
    val loaded: Boolean,
    val form: RoutineForm = RoutineForm(),
    val reminders: List<ReminderDraft> = emptyList(),
    val finished: Boolean = false,
) {
    val canSave: Boolean get() = loaded && form.toDraftOrNull() != null
}

@HiltViewModel
class RoutineEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: RoutineRepository,
    private val reminders: ReminderRepository,
    private val scheduler: ReminderScheduler,
    dates: LogicalDateProvider,
) : ViewModel() {

    private val routineId = savedStateHandle.toRoute<RoutineEditorRoute>().routineId
    private val isNew = routineId == RoutineEditorRoute.NEW

    private val today = dates.today()

    private val _state = MutableStateFlow(
        RoutineEditorState(
            isNew = isNew,
            today = today,
            loaded = isNew,
            form = RoutineForm(startDate = today.takeIf { isNew }),
        ),
    )
    val state: StateFlow<RoutineEditorState> = _state.asStateFlow()

    init {
        if (!isNew) {
            viewModelScope.launch {
                val routine = repository.getRoutine(routineId)
                val stored = reminders.getFor(ReminderTarget.Routine(routineId)).map { it.toDraft() }
                _state.update {
                    if (routine == null) {
                        it.copy(finished = true)
                    } else {
                        it.copy(loaded = true, form = RoutineForm.from(routine, today), reminders = stored)
                    }
                }
            }
        }
    }

    fun update(transform: (RoutineForm) -> RoutineForm) = _state.update { it.copy(form = transform(it.form)) }

    fun onRemindersChange(value: List<ReminderDraft>) = _state.update { it.copy(reminders = value) }

    fun save() {
        val current = _state.value
        val draft = current.form.toDraftOrNull() ?: return
        viewModelScope.launch {
            val id = if (isNew) repository.create(draft) else routineId.also { repository.update(it, draft) }
            scheduler.replace(ReminderTarget.Routine(id), current.reminders)
            _state.update { it.copy(finished = true) }
        }
    }

    fun delete() {
        if (isNew) return
        viewModelScope.launch {
            scheduler.clear(ReminderTarget.Routine(routineId))
            repository.delete(routineId)
            _state.update { it.copy(finished = true) }
        }
    }
}
