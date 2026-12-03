package com.forgis.ironhabits.ui.routines

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.forgis.ironhabits.domain.routine.RoutineRepository
import com.forgis.ironhabits.ui.navigation.RoutineEditorRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class RoutineEditorState(
    val isNew: Boolean,
    val loaded: Boolean,
    val form: RoutineForm = RoutineForm(),
    val finished: Boolean = false,
) {
    val canSave: Boolean get() = loaded && form.toDraftOrNull() != null
}

@HiltViewModel
class RoutineEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: RoutineRepository,
) : ViewModel() {

    private val routineId = savedStateHandle.toRoute<RoutineEditorRoute>().routineId
    private val isNew = routineId == RoutineEditorRoute.NEW

    private val _state = MutableStateFlow(RoutineEditorState(isNew = isNew, loaded = isNew))
    val state: StateFlow<RoutineEditorState> = _state.asStateFlow()

    init {
        if (!isNew) {
            viewModelScope.launch {
                val routine = repository.getRoutine(routineId)
                _state.update {
                    if (routine == null) it.copy(finished = true) else it.copy(loaded = true, form = RoutineForm.from(routine))
                }
            }
        }
    }

    fun update(transform: (RoutineForm) -> RoutineForm) = _state.update { it.copy(form = transform(it.form)) }

    fun save() {
        val draft = _state.value.form.toDraftOrNull() ?: return
        viewModelScope.launch {
            if (isNew) repository.create(draft) else repository.update(routineId, draft)
            _state.update { it.copy(finished = true) }
        }
    }

    fun delete() {
        if (isNew) return
        viewModelScope.launch {
            repository.delete(routineId)
            _state.update { it.copy(finished = true) }
        }
    }
}
