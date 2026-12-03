package com.forgis.ironhabits.ui.routines

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.forgis.ironhabits.domain.routine.CompletionEvaluator
import com.forgis.ironhabits.domain.routine.RoutineRepository
import com.forgis.ironhabits.domain.time.LogicalDateProvider
import com.forgis.ironhabits.ui.haptics.HapticEvent
import com.forgis.ironhabits.ui.navigation.RoutineTimerRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class TimerUiState(
    val loaded: Boolean = false,
    val missing: Boolean = false,
    val name: String = "",
    val targetSeconds: Double = 1.0,
    /** Progress already stored for the session's logical day. */
    val savedSeconds: Double = 0.0,
    val sessionMillis: Long = 0,
    val running: Boolean = false,
    val finished: Boolean = false,
) {
    val totalSeconds: Double get() = savedSeconds + sessionMillis / 1000.0
    val ratio: Double get() = totalSeconds / targetSeconds
}

/**
 * Stopwatch for duration routines. Wall-clock based (start instant + accumulated pauses), stored in
 * [SavedStateHandle], so it keeps counting while the app is in background and survives process death.
 * Time is credited to the logical day on which the session was opened.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class RoutineTimerViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    private val repository: RoutineRepository,
    private val dates: LogicalDateProvider,
) : ViewModel() {

    private val routineId = savedState.toRoute<RoutineTimerRoute>().routineId
    private val sessionDate: LocalDate =
        savedState.get<Long>(KEY_DATE)?.let(LocalDate::ofEpochDay)
            ?: dates.today().also { savedState[KEY_DATE] = it.toEpochDay() }

    private val runningSince = savedState.getStateFlow<Long?>(KEY_SINCE, null)
    private val accumulated = savedState.getStateFlow(KEY_ACCUMULATED, 0L)
    private val finished = MutableStateFlow(false)

    private val routine = flow { emit(repository.getRoutine(routineId)) }
    private val ticker = runningSince.flatMapLatest { since ->
        if (since == null) flowOf(Unit) else flow { while (true) { emit(Unit); delay(TICK_MS) } }
    }

    private val _haptics = MutableSharedFlow<HapticEvent>(extraBufferCapacity = 2)
    val haptics: SharedFlow<HapticEvent> = _haptics.asSharedFlow()

    val state: StateFlow<TimerUiState> = combine(
        routine,
        repository.observeValue(routineId, sessionDate),
        combine(runningSince, accumulated, ticker) { since, acc, _ -> since to acc },
        finished,
    ) { routine, saved, (since, acc), done ->
        if (routine == null) {
            TimerUiState(loaded = true, missing = true, finished = true)
        } else {
            TimerUiState(
                loaded = true,
                name = routine.name,
                targetSeconds = routine.targetValue,
                savedSeconds = saved,
                sessionMillis = acc + (since?.let { dates.now().toEpochMilli() - it } ?: 0L).coerceAtLeast(0),
                running = since != null,
                finished = done,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, TimerUiState())

    init {
        // One celebratory haptic when the running session pushes the day over the target.
        viewModelScope.launch {
            state.collect { s ->
                val notified = savedState.get<Boolean>(KEY_NOTIFIED) == true
                if (s.running && !notified && CompletionEvaluator.isCompleted(s.totalSeconds, s.targetSeconds)) {
                    savedState[KEY_NOTIFIED] = true
                    _haptics.tryEmit(HapticEvent.DAY_COMPLETED)
                }
            }
        }
    }

    fun start() {
        if (runningSince.value == null) savedState[KEY_SINCE] = dates.now().toEpochMilli()
    }

    fun pause() {
        val since = runningSince.value ?: return
        savedState[KEY_ACCUMULATED] = accumulated.value + (dates.now().toEpochMilli() - since).coerceAtLeast(0)
        savedState[KEY_SINCE] = null
    }

    /** Credits the session to the day's total and closes the timer. */
    fun finish() {
        pause()
        val millis = accumulated.value
        viewModelScope.launch {
            if (millis >= 1_000) repository.addProgress(routineId, sessionDate, millis / 1000.0)
            savedState[KEY_ACCUMULATED] = 0L
            finished.value = true
        }
    }

    fun discard() {
        savedState[KEY_SINCE] = null
        savedState[KEY_ACCUMULATED] = 0L
        finished.value = true
    }

    private companion object {
        const val TICK_MS = 200L
        const val KEY_DATE = "timer_session_date"
        const val KEY_SINCE = "timer_running_since"
        const val KEY_ACCUMULATED = "timer_accumulated"
        const val KEY_NOTIFIED = "timer_target_notified"
    }
}
