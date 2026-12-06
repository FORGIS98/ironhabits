package com.forgis.ironhabits.ui.impulses

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.forgis.ironhabits.domain.impulse.ImpulseHabitDraft
import com.forgis.ironhabits.domain.impulse.ImpulsePolarity
import com.forgis.ironhabits.domain.impulse.ImpulseRepository
import com.forgis.ironhabits.domain.impulse.ImpulseRolloverUseCase
import com.forgis.ironhabits.domain.reminder.ReminderDraft
import com.forgis.ironhabits.domain.reminder.ReminderRepository
import com.forgis.ironhabits.domain.reminder.ReminderScheduler
import com.forgis.ironhabits.domain.reminder.ReminderTarget
import com.forgis.ironhabits.domain.reminder.toDraft
import com.forgis.ironhabits.ui.navigation.ImpulseEditorRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ImpulseEditorState(
    val isNew: Boolean,
    val loaded: Boolean,
    val name: String = "",
    val description: String = "",
    val polarity: ImpulsePolarity = ImpulsePolarity.BIDIRECTIONAL,
    val originalPolarity: ImpulsePolarity? = null,
    val reminders: List<ReminderDraft> = emptyList(),
    val finished: Boolean = false,
    /** Set once the score was reset from this screen, to confirm it to the user. */
    val scoreReset: Boolean = false,
) {
    val canSave: Boolean get() = loaded && name.isNotBlank()
    val polarityChanged: Boolean get() = originalPolarity != null && originalPolarity != polarity
}

@HiltViewModel
class ImpulseEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: ImpulseRepository,
    private val rollover: ImpulseRolloverUseCase,
    private val reminders: ReminderRepository,
    private val scheduler: ReminderScheduler,
) : ViewModel() {

    private val habitId = savedStateHandle.toRoute<ImpulseEditorRoute>().habitId
    private val isNew = habitId == ImpulseEditorRoute.NEW

    private val _state = MutableStateFlow(ImpulseEditorState(isNew = isNew, loaded = isNew))
    val state: StateFlow<ImpulseEditorState> = _state.asStateFlow()

    init {
        if (!isNew) {
            viewModelScope.launch {
                val habit = repository.getHabit(habitId)
                val stored = reminders.getFor(ReminderTarget.Impulse(habitId)).map { it.toDraft() }
                _state.update {
                    if (habit == null) {
                        it.copy(finished = true)
                    } else {
                        it.copy(
                            loaded = true,
                            name = habit.name,
                            description = habit.description.orEmpty(),
                            polarity = habit.polarity,
                            originalPolarity = habit.polarity,
                            reminders = stored,
                        )
                    }
                }
            }
        }
    }

    fun onNameChange(value: String) = _state.update { it.copy(name = value) }
    fun onDescriptionChange(value: String) = _state.update { it.copy(description = value) }
    fun onPolarityChange(value: ImpulsePolarity) = _state.update { it.copy(polarity = value) }
    fun onRemindersChange(value: List<ReminderDraft>) = _state.update { it.copy(reminders = value) }

    fun save() {
        val current = _state.value
        if (!current.canSave) return
        viewModelScope.launch {
            val draft = ImpulseHabitDraft(current.name, current.description, current.polarity)
            val id = if (isNew) {
                repository.create(draft)
            } else {
                repository.update(habitId, draft)
                if (current.polarityChanged) rollover.rebuild(habitId)
                habitId
            }
            scheduler.replace(ReminderTarget.Impulse(id), current.reminders)
            _state.update { it.copy(finished = true) }
        }
    }

    /** Restarts the score from neutral (yellow); name, type and history are kept. Applied at once. */
    fun resetScore() {
        if (isNew) return
        viewModelScope.launch {
            repository.resetScore(habitId)
            _state.update { it.copy(scoreReset = true) }
        }
    }

    fun delete() {
        if (isNew) return
        viewModelScope.launch {
            scheduler.clear(ReminderTarget.Impulse(habitId))
            repository.delete(habitId)
            _state.update { it.copy(finished = true) }
        }
    }
}
