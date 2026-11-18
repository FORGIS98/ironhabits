package com.forgis.ironhabits.data.backup

import androidx.room.withTransaction
import com.forgis.ironhabits.data.datastore.GlobalReminderSettings
import com.forgis.ironhabits.data.datastore.SettingsDataStore
import com.forgis.ironhabits.data.local.AppDatabase
import com.forgis.ironhabits.data.local.entity.FrequencyType
import com.forgis.ironhabits.data.local.entity.HabitEntity
import com.forgis.ironhabits.data.local.entity.HabitLogEntity
import com.forgis.ironhabits.data.local.entity.HabitType
import com.forgis.ironhabits.data.local.entity.LifestyleEntity
import com.forgis.ironhabits.data.local.entity.LifestyleLogEntity
import com.forgis.ironhabits.data.local.entity.ReminderEntity
import com.forgis.ironhabits.notifications.AlarmScheduler
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json

@Singleton
class BackupManager @Inject constructor(
    private val database: AppDatabase,
    private val settingsDataStore: SettingsDataStore,
    private val alarmScheduler: AlarmScheduler
) {
    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
    }

    suspend fun exportToJson(): String {
        val settings = settingsDataStore.settings.first()
        val payload = database.withTransaction {
            HabitBackupPayload(
                version = BACKUP_VERSION,
                exportedAtUtc = Instant.now().toString(),
                cutoffMinutes = settings.cutoffMinutes,
                globalReminder = BackupGlobalReminder(
                    isEnabled = settings.globalReminder.isEnabled,
                    hour = settings.globalReminder.hour,
                    minute = settings.globalReminder.minute
                ),
                habits = database.habitDao().getAllHabits().map {
                    BackupHabit(
                        id = it.id,
                        name = it.name,
                        iconName = it.iconName,
                        accentColorHex = it.accentColorHex,
                        type = it.type.name,
                        targetValue = it.targetValue,
                        unitLabel = it.unitLabel,
                        frequencyType = it.frequencyType.name,
                        daysOfWeekMask = it.daysOfWeekMask,
                        timesPerWeek = it.timesPerWeek,
                        intervalDays = it.intervalDays,
                        createdDate = it.createdDate.toString(),
                        isArchived = it.isArchived,
                        sortOrder = it.sortOrder
                    )
                },
                habitLogs = database.habitDao().getAllLogs().map {
                    BackupHabitLog(
                        id = it.id,
                        habitId = it.habitId,
                        logicalDate = it.logicalDate.toString(),
                        currentValue = it.currentValue,
                        note = it.note,
                        updatedAtUtc = it.updatedAtUtc
                    )
                },
                lifestyles = database.lifestyleDao().getAllLifestyles().map {
                    BackupLifestyle(
                        id = it.id,
                        name = it.name,
                        iconName = it.iconName,
                        createdDate = it.createdDate.toString(),
                        isArchived = it.isArchived,
                        sortOrder = it.sortOrder
                    )
                },
                lifestyleLogs = database.lifestyleDao().getAllLogs().map {
                    BackupLifestyleLog(
                        id = it.id,
                        lifestyleId = it.lifestyleId,
                        logicalDate = it.logicalDate.toString(),
                        count = it.count,
                        updatedAtUtc = it.updatedAtUtc
                    )
                },
                reminders = database.reminderDao().getAllUnifiedReminders().map {
                    BackupReminder(
                        id = it.id,
                        habitId = it.habitId,
                        title = it.title,
                        note = it.note,
                        hour = it.hour,
                        minute = it.minute,
                        isOneTime = it.isOneTime,
                        triggerDate = it.triggerDate?.toString(),
                        daysOfWeekMask = it.daysOfWeekMask,
                        isEnabled = it.isEnabled,
                        createdAtUtc = it.createdAtUtc
                    )
                }
            )
        }
        return json.encodeToString(HabitBackupPayload.serializer(), payload)
    }

    suspend fun importFromJson(contents: String) {
        val payload = json.decodeFromString(HabitBackupPayload.serializer(), contents)
        validate(payload)
        val habits = payload.habits.map { it.toEntity() }
        val habitLogs = payload.habitLogs.map { it.toEntity() }
        val lifestyles = payload.lifestyles.map { it.toEntity() }
        val lifestyleLogs = payload.lifestyleLogs.map { it.toEntity() }
        val reminders = payload.reminders.map { it.toEntity() }
        val previousReminders = database.reminderDao().getAllUnifiedReminders()

        database.withTransaction {
            database.habitDao().deleteAllLogs()
            database.lifestyleDao().deleteAllLogs()
            database.reminderDao().deleteAllUnifiedReminders()
            database.habitDao().deleteAllHabits()
            database.lifestyleDao().deleteAllLifestyles()
            database.habitDao().insertHabits(habits)
            database.habitDao().insertLogs(habitLogs)
            database.lifestyleDao().insertLifestyles(lifestyles)
            database.lifestyleDao().insertLogs(lifestyleLogs)
            database.reminderDao().insertUnifiedReminders(reminders)
        }
        settingsDataStore.setCutoffMinutes(payload.cutoffMinutes)
        settingsDataStore.setGlobalReminder(
            GlobalReminderSettings(
                isEnabled = payload.globalReminder.isEnabled,
                hour = payload.globalReminder.hour,
                minute = payload.globalReminder.minute
            )
        )
        previousReminders.forEach(alarmScheduler::cancelReminder)
        alarmScheduler.scheduleAll()
    }

    private fun validate(payload: HabitBackupPayload) {
        require(payload.version == BACKUP_VERSION) {
            "Versión de copia no compatible: ${payload.version}"
        }
        Instant.parse(payload.exportedAtUtc)
        require(payload.cutoffMinutes in 0..MAX_CUTOFF_MINUTES) {
            "cutoffMinutes debe estar entre 0 y $MAX_CUTOFF_MINUTES"
        }
        require(payload.globalReminder.hour in 0..23 && payload.globalReminder.minute in 0..59) {
            "La hora del recordatorio global no es válida"
        }
        requireUniquePositiveIds(payload.habits.map { it.id }, "hábito")
        requireUniquePositiveIds(payload.habitLogs.map { it.id }, "registro")
        requireUniquePositiveIds(payload.lifestyles.map { it.id }, "estilo de vida")
        requireUniquePositiveIds(payload.lifestyleLogs.map { it.id }, "registro de estilo de vida")
        requireUniquePositiveIds(payload.reminders.map { it.id }, "recordatorio")
        payload.habits.forEach { habit ->
            HabitType.valueOf(habit.type)
            val frequency = FrequencyType.valueOf(habit.frequencyType)
            val type = HabitType.valueOf(habit.type)
            LocalDate.parse(habit.createdDate)
            require(habit.name.isNotBlank())
            require(
                habit.targetValue.isFinite() &&
                    (if (type == HabitType.QUANTIFIABLE) habit.targetValue > 1.0 else habit.targetValue == 1.0)
            )
            when (frequency) {
                FrequencyType.SPECIFIC_DAYS -> require(habit.daysOfWeekMask in 1..127)
                FrequencyType.TIMES_PER_WEEK -> require(habit.timesPerWeek in 1..7)
                FrequencyType.EVERY_N_DAYS -> require(habit.intervalDays != null && habit.intervalDays > 0)
                FrequencyType.DAILY -> Unit
            }
        }
        payload.habitLogs.forEach {
            LocalDate.parse(it.logicalDate)
            require(it.currentValue.isFinite() && it.currentValue >= 0.0)
            require(payload.habits.any { habit -> habit.id == it.habitId })
        }
        require(payload.habitLogs.map { it.habitId to it.logicalDate }.distinct().size == payload.habitLogs.size) {
            "Un hábito no puede tener más de un registro por día"
        }
        payload.lifestyles.forEach {
            LocalDate.parse(it.createdDate)
            require(it.name.isNotBlank())
        }
        payload.lifestyleLogs.forEach {
            LocalDate.parse(it.logicalDate)
            require(it.count >= 0)
            require(payload.lifestyles.any { lifestyle -> lifestyle.id == it.lifestyleId })
        }
        require(
            payload.lifestyleLogs.map { it.lifestyleId to it.logicalDate }.distinct().size ==
                payload.lifestyleLogs.size
        ) { "Un estilo de vida no puede tener más de un registro por día" }
        payload.reminders.forEach {
            require(it.title.isNotBlank())
            require(it.hour in 0..23 && it.minute in 0..59)
            require(it.daysOfWeekMask in 1..127)
            it.triggerDate?.let(LocalDate::parse)
            require(it.habitId == null || payload.habits.any { habit -> habit.id == it.habitId })
        }
    }

    private fun requireUniquePositiveIds(ids: List<Long>, label: String) {
        require(ids.all { it > 0 } && ids.distinct().size == ids.size) {
            "Los IDs de $label deben ser positivos y únicos"
        }
    }

    private fun BackupHabit.toEntity() = HabitEntity(
        id = id,
        name = name,
        iconName = iconName,
        accentColorHex = accentColorHex,
        type = HabitType.valueOf(type),
        targetValue = targetValue,
        unitLabel = unitLabel,
        frequencyType = FrequencyType.valueOf(frequencyType),
        daysOfWeekMask = daysOfWeekMask,
        timesPerWeek = timesPerWeek,
        intervalDays = intervalDays,
        createdDate = LocalDate.parse(createdDate),
        isArchived = isArchived,
        sortOrder = sortOrder
    )

    private fun BackupHabitLog.toEntity() = HabitLogEntity(
        id = id,
        habitId = habitId,
        logicalDate = LocalDate.parse(logicalDate),
        currentValue = currentValue,
        note = note,
        updatedAtUtc = updatedAtUtc
    )

    private fun BackupLifestyle.toEntity() = LifestyleEntity(
        id = id,
        name = name,
        iconName = iconName,
        createdDate = LocalDate.parse(createdDate),
        isArchived = isArchived,
        sortOrder = sortOrder
    )

    private fun BackupLifestyleLog.toEntity() = LifestyleLogEntity(
        id = id,
        lifestyleId = lifestyleId,
        logicalDate = LocalDate.parse(logicalDate),
        count = count,
        updatedAtUtc = updatedAtUtc
    )

    private fun BackupReminder.toEntity() = ReminderEntity(
        id = id,
        habitId = habitId,
        title = title,
        note = note,
        hour = hour,
        minute = minute,
        isOneTime = isOneTime,
        triggerDate = triggerDate?.let(LocalDate::parse),
        daysOfWeekMask = daysOfWeekMask,
        isEnabled = isEnabled,
        createdAtUtc = createdAtUtc
    )

    private companion object {
        const val BACKUP_VERSION = 2
        const val MAX_CUTOFF_MINUTES = 1439
    }
}
