package com.forgis.ironhabits.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.forgis.ironhabits.data.backup.BackupManager
import com.forgis.ironhabits.data.datastore.AppSettings
import com.forgis.ironhabits.data.datastore.GlobalReminderSettings
import com.forgis.ironhabits.data.datastore.SettingsDataStore
import com.forgis.ironhabits.data.repository.OfflineHabitRepository
import com.forgis.ironhabits.data.local.entity.FrequencyType
import com.forgis.ironhabits.data.local.entity.HabitEntity
import com.forgis.ironhabits.data.local.entity.HabitLogEntity
import com.forgis.ironhabits.data.local.entity.HabitType
import com.forgis.ironhabits.data.local.entity.LifestyleEntity
import com.forgis.ironhabits.data.local.entity.LifestyleLogEntity
import com.forgis.ironhabits.data.local.entity.ReminderEntity
import com.forgis.ironhabits.domain.usecase.HabitProgressEvaluator
import com.forgis.ironhabits.domain.util.toLogicalDate
import com.forgis.ironhabits.notifications.AlarmScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class HabitUiState(
    val habits: List<HabitEntity> = emptyList(),
    val habitLogs: List<HabitLogEntity> = emptyList(),
    val lifestyles: List<LifestyleEntity> = emptyList(),
    val lifestyleLogs: List<LifestyleLogEntity> = emptyList(),
    val reminders: List<ReminderEntity> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val today: LocalDate = Instant.now().toLogicalDate(180)
)

@HiltViewModel
class HabitViewModel @Inject constructor(
    private val repository: OfflineHabitRepository,
    private val settingsDataStore: SettingsDataStore,
    private val backupManager: BackupManager,
    private val alarmScheduler: AlarmScheduler,
    val progressEvaluator: HabitProgressEvaluator
) : ViewModel() {
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message

    private val data = combine(
        repository.activeHabits,
        repository.habitLogs,
        repository.activeLifestyles,
        repository.lifestyleLogs,
        repository.reminders
    ) { habits, habitLogs, lifestyles, lifestyleLogs, reminders ->
        HabitData(habits, habitLogs, lifestyles, lifestyleLogs, reminders)
    }

    private val clock = flow {
        while (true) {
            emit(Instant.now())
            delay(60_000)
        }
    }

    val state: StateFlow<HabitUiState> = combine(
        data,
        settingsDataStore.settings,
        clock
    ) { data, settings, now ->
        HabitUiState(
            habits = data.habits,
            habitLogs = data.habitLogs,
            lifestyles = data.lifestyles,
            lifestyleLogs = data.lifestyleLogs,
            reminders = data.reminders,
            settings = settings,
            today = now.toLogicalDate(settings.cutoffMinutes)
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HabitUiState())

    fun saveHabit(
        habit: HabitEntity?,
        name: String,
        iconName: String,
        accentColorHex: Long,
        type: HabitType,
        targetValue: Double,
        unitLabel: String,
        frequencyType: FrequencyType,
        daysOfWeekMask: Int?,
        timesPerWeek: Int?,
        intervalDays: Int?,
        onComplete: (Long) -> Unit = {}
    ) = launchAction {
        require(name.isNotBlank()) { "Escribe un nombre para el hábito." }
        require(
            targetValue.isFinite() &&
                (if (type == HabitType.QUANTIFIABLE) targetValue > 1.0 else targetValue == 1.0)
        ) { "Los objetivos cuantificables deben ser mayores que uno." }
        when (frequencyType) {
            FrequencyType.SPECIFIC_DAYS -> require(daysOfWeekMask in 1..127)
            FrequencyType.TIMES_PER_WEEK -> require(timesPerWeek in 1..7)
            FrequencyType.EVERY_N_DAYS -> require(intervalDays != null && intervalDays > 0)
            FrequencyType.DAILY -> Unit
        }
        val saved = HabitEntity(
            id = habit?.id ?: 0,
            name = name.trim(),
            iconName = iconName,
            accentColorHex = accentColorHex,
            type = type,
            targetValue = if (type != HabitType.QUANTIFIABLE) 1.0 else targetValue,
            unitLabel = unitLabel.trim().takeIf { it.isNotBlank() },
            frequencyType = frequencyType,
            daysOfWeekMask = if (frequencyType == FrequencyType.SPECIFIC_DAYS) daysOfWeekMask else null,
            timesPerWeek = if (frequencyType == FrequencyType.TIMES_PER_WEEK) timesPerWeek else null,
            intervalDays = if (frequencyType == FrequencyType.EVERY_N_DAYS) intervalDays else null,
            createdDate = habit?.createdDate ?: state.value.today,
            isArchived = habit?.isArchived ?: false,
            sortOrder = habit?.sortOrder ?: state.value.habits.size
        )
        val savedId = if (habit == null) {
            repository.insertHabit(saved)
        } else {
            repository.updateHabit(saved)
            saved.id
        }
        onComplete(savedId)
    }

    fun recordRelapse(habitId: Long) = launchAction {
        val habit = state.value.habits.firstOrNull { it.id == habitId }
            ?: error("No se encontró el hábito.")
        require(habit.type == HabitType.ABSTINENCE) { "Solo los hábitos de abstinencia registran recaídas." }
        saveHabitLog(habitId, state.value.today, 1.0)
    }

    fun incrementHabit(habitId: Long, date: LocalDate = state.value.today) = launchAction {
        val habit = state.value.habits.firstOrNull { it.id == habitId }
            ?: error("No se encontró el hábito.")
        require(!date.isBefore(habit.createdDate) && !date.isAfter(state.value.today)) {
            "Solo se pueden registrar días entre la creación del hábito y hoy."
        }
        val existing = repository.getHabitLog(habitId, date)
        if (habit.type == HabitType.ABSTINENCE) {
            require(date == state.value.today) { "Solo se puede registrar una recaída hoy." }
            saveHabitLog(habitId, date, 1.0)
        } else if (habit.type == HabitType.BOOLEAN) {
            saveHabitLog(habitId, date, if ((existing?.currentValue ?: 0.0) >= habit.targetValue) 0.0 else habit.targetValue)
        } else {
            saveHabitLog(habitId, date, (existing?.currentValue ?: 0.0) + 1.0)
        }
    }

    fun saveNote(habitId: Long, date: LocalDate, note: String) = launchAction {
        val existing = repository.getHabitLog(habitId, date)
        val now = Instant.now()
        repository.saveHabitLog(
            HabitLogEntity(
                id = existing?.id ?: 0,
                habitId = habitId,
                logicalDate = date,
                currentValue = existing?.currentValue ?: 0.0,
                note = note.trim().takeIf { it.isNotEmpty() },
                updatedAtUtc = now.toEpochMilli()
            )
        )
    }

    fun archiveHabit(habit: HabitEntity) = launchAction {
        state.value.reminders.filter { it.habitId == habit.id }.forEach(alarmScheduler::cancelReminder)
        repository.deleteRemindersForHabit(habit.id)
        repository.archiveHabit(habit.id)
    }

    fun saveLifestyle(
        lifestyle: LifestyleEntity?,
        name: String,
        iconName: String,
        onComplete: () -> Unit = {}
    ) = launchAction(onComplete) {
        require(name.isNotBlank()) { "Escribe un nombre." }
        val saved = LifestyleEntity(
            id = lifestyle?.id ?: 0,
            name = name.trim(),
            iconName = iconName,
            createdDate = lifestyle?.createdDate ?: state.value.today,
            isArchived = lifestyle?.isArchived ?: false,
            sortOrder = lifestyle?.sortOrder ?: state.value.lifestyles.size
        )
        if (lifestyle == null) repository.insertLifestyle(saved) else repository.updateLifestyle(saved)
    }

    fun changeLifestyleCount(lifestyleId: Long, delta: Int) = launchAction {
        require(delta == 1 || delta == -1)
        val existing = repository.getLifestyleLog(lifestyleId, state.value.today)
        val count = ((existing?.count ?: 0) + delta).coerceAtLeast(0)
        repository.saveLifestyleLog(
            LifestyleLogEntity(
                id = existing?.id ?: 0,
                lifestyleId = lifestyleId,
                logicalDate = state.value.today,
                count = count,
                updatedAtUtc = Instant.now().toEpochMilli()
            )
        )
    }

    fun deleteLifestyle(lifestyle: LifestyleEntity) = launchAction {
        repository.deleteLifestyle(lifestyle)
    }

    fun saveReminder(
        reminder: ReminderEntity?,
        title: String,
        note: String?,
        hour: Int,
        minute: Int,
        isOneTime: Boolean,
        triggerDate: LocalDate?,
        daysOfWeekMask: Int,
        habitId: Long? = null,
        onComplete: () -> Unit = {},
        isEnabled: Boolean = reminder?.isEnabled ?: true
    ) = launchAction(onComplete) {
        require(title.isNotBlank()) { "Escribe un título para el recordatorio." }
        require(hour in 0..23 && minute in 0..59)
        if (isEnabled && !alarmScheduler.canScheduleExactAlarms()) {
            error("Permite las alarmas exactas en Ajustes para crear recordatorios.")
        }
        require(daysOfWeekMask in 1..127)
        require(!isOneTime || triggerDate != null) { "Selecciona la fecha del recordatorio." }
        if (isOneTime) {
            val date = requireNotNull(triggerDate)
            require(!date.isBefore(LocalDate.now())) { "La fecha del recordatorio ya pasó." }
            if (date == LocalDate.now()) {
                val trigger = date.atTime(hour, minute).atZone(java.time.ZoneId.systemDefault()).toInstant()
                require(trigger.isAfter(Instant.now())) { "La hora del recordatorio ya pasó." }
            }
        }
        val saved = ReminderEntity(
            id = reminder?.id ?: 0,
            habitId = habitId,
            title = title.trim(),
            note = note?.trim()?.takeIf { it.isNotEmpty() },
            hour = hour,
            minute = minute,
            isOneTime = isOneTime,
            triggerDate = if (isOneTime) triggerDate else null,
            daysOfWeekMask = daysOfWeekMask,
            isEnabled = isEnabled,
            createdAtUtc = reminder?.createdAtUtc ?: Instant.now().toEpochMilli()
        )
        val id = repository.saveReminder(saved)
        val reminderWithId = saved.copy(id = if (saved.id == 0L) id else saved.id)
        if (reminderWithId.isEnabled) alarmScheduler.scheduleReminder(reminderWithId)
    }

    fun setReminderEnabled(reminder: ReminderEntity, enabled: Boolean) = launchAction {
        if (enabled && !alarmScheduler.canScheduleExactAlarms()) {
            error("Permite las alarmas exactas en Ajustes para activar recordatorios.")
        }
        val updated = reminder.copy(isEnabled = enabled)
        repository.saveReminder(updated)
        if (enabled) alarmScheduler.scheduleReminder(updated) else alarmScheduler.cancelReminder(updated)
    }

    fun deleteReminder(reminder: ReminderEntity) = launchAction {
        alarmScheduler.cancelReminder(reminder)
        repository.deleteReminder(reminder)
    }

    fun updateCutoff(minutes: Int) = launchAction {
        settingsDataStore.setCutoffMinutes(minutes)
    }

    fun updateGlobalReminder(settings: GlobalReminderSettings) = launchAction {
        if (settings.isEnabled && !alarmScheduler.canScheduleExactAlarms()) {
            error("Permite las alarmas exactas en Ajustes para activar el recordatorio global.")
        }
        settingsDataStore.setGlobalReminder(settings)
        alarmScheduler.scheduleGlobalReminder()
    }

    fun rescheduleAlarms() = launchAction {
        alarmScheduler.scheduleAll()
    }

    suspend fun exportBackup(): String = withContext(Dispatchers.IO) {
        backupManager.exportToJson()
    }

    fun importBackup(contents: String) = launchAction {
        withContext(Dispatchers.IO) { backupManager.importFromJson(contents) }
    }

    fun clearMessage() {
        _message.value = null
    }

    private suspend fun saveHabitLog(habitId: Long, date: LocalDate, value: Double) {
        val existing = repository.getHabitLog(habitId, date)
        repository.saveHabitLog(
            HabitLogEntity(
                id = existing?.id ?: 0,
                habitId = habitId,
                logicalDate = date,
                currentValue = value,
                note = existing?.note,
                updatedAtUtc = Instant.now().toEpochMilli()
            )
        )
    }

    private fun launchAction(onComplete: () -> Unit = {}, action: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                action()
                onComplete()
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _message.value = exception.message ?: "No se pudo completar la operación."
            }
        }
    }

    private data class HabitData(
        val habits: List<HabitEntity>,
        val habitLogs: List<HabitLogEntity>,
        val lifestyles: List<LifestyleEntity>,
        val lifestyleLogs: List<LifestyleLogEntity>,
        val reminders: List<ReminderEntity>
    )
}
