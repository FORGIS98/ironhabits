package com.forgis.ironhabits.data.backup

import com.forgis.ironhabits.data.local.dao.DatabaseSnapshot
import com.forgis.ironhabits.data.local.entity.CounterAttemptEntity
import com.forgis.ironhabits.data.local.entity.CounterEntity
import com.forgis.ironhabits.data.local.entity.GraceDayEntity
import com.forgis.ironhabits.data.local.entity.ImpulseDailySnapshotEntity
import com.forgis.ironhabits.data.local.entity.ImpulseEventEntity
import com.forgis.ironhabits.data.local.entity.ImpulseHabitEntity
import com.forgis.ironhabits.data.local.entity.ReminderEntity
import com.forgis.ironhabits.data.local.entity.RoutineEntity
import com.forgis.ironhabits.data.local.entity.RoutineEntryEntity
import java.time.Instant

/** 1:1 mapping between Room rows and backup DTOs. */
internal object BackupMapping {

    fun toFile(db: DatabaseSnapshot, preferences: BackupPreferences, exportedAt: Instant, appVersion: String) = BackupFile(
        exportedAt = exportedAt,
        appVersion = appVersion,
        preferences = preferences,
        impulseHabits = db.habits.map {
            ImpulseHabitDto(
                it.id, it.name, it.description, it.polarity, it.createdAt, it.createdOn, it.sortOrder, it.archived,
                it.scoreResetAt, it.scoreResetOn,
            )
        },
        impulseEvents = db.events.map { ImpulseEventDto(it.id, it.habitId, it.direction, it.timestamp, it.logicalDate) },
        impulseSnapshots = db.snapshots.map {
            ImpulseSnapshotDto(it.habitId, it.logicalDate, it.posCount, it.negCount, it.score)
        },
        routines = db.routines.map {
            RoutineDto(
                it.id, it.name, it.description, it.measureType, it.targetValue, it.unitLabel, it.recurrenceType,
                it.weekDaysMask, it.intervalDays, it.startDate, it.createdAt, it.sortOrder, it.archived,
                it.timesPerInterval,
            )
        },
        routineEntries = db.entries.map { RoutineEntryDto(it.routineId, it.logicalDate, it.value, it.updatedAt) },
        counters = db.counters.map {
            CounterDto(
                it.id, it.name, it.description, it.startedAt, it.resettable, it.bestDurationMillis,
                it.createdAt, it.sortOrder, it.archived,
            )
        },
        counterAttempts = db.attempts.map {
            CounterAttemptDto(it.id, it.counterId, it.startTimestamp, it.endTimestamp, it.durationMillis, it.note)
        },
        graceDays = db.graceDays.map { GraceDayDto(it.logicalDate, it.note) },
        reminders = db.reminders.map {
            ReminderDto(it.id, it.impulseHabitId, it.routineId, it.minuteOfDay, it.daysMask, it.enabled)
        },
    )

    fun toSnapshot(file: BackupFile) = DatabaseSnapshot(
        habits = file.impulseHabits.map {
            ImpulseHabitEntity(
                it.id, it.name, it.description, it.polarity, it.createdAt, it.createdOn, it.sortOrder, it.archived,
                it.scoreResetAt, it.scoreResetOn,
            )
        },
        events = file.impulseEvents.map { ImpulseEventEntity(it.id, it.habitId, it.direction, it.timestamp, it.logicalDate) },
        snapshots = file.impulseSnapshots.map {
            ImpulseDailySnapshotEntity(it.habitId, it.logicalDate, it.posCount, it.negCount, it.score)
        },
        routines = file.routines.map {
            RoutineEntity(
                it.id, it.name, it.description, it.measureType, it.targetValue, it.unitLabel, it.recurrenceType,
                it.weekDaysMask, it.intervalDays, timesPerInterval = it.timesPerInterval, startDate = it.startDate,
                createdAt = it.createdAt, sortOrder = it.sortOrder, archived = it.archived,
            )
        },
        entries = file.routineEntries.map { RoutineEntryEntity(it.routineId, it.logicalDate, it.value, it.updatedAt) },
        counters = file.counters.map {
            CounterEntity(
                it.id, it.name, it.description, it.startedAt, it.resettable, it.bestDurationMillis,
                it.createdAt, it.sortOrder, it.archived,
            )
        },
        attempts = file.counterAttempts.map {
            CounterAttemptEntity(it.id, it.counterId, it.startTimestamp, it.endTimestamp, it.durationMillis, it.note)
        },
        graceDays = file.graceDays.map { GraceDayEntity(it.logicalDate, it.note) },
        reminders = file.reminders.map {
            ReminderEntity(it.id, it.impulseHabitId, it.routineId, it.minuteOfDay, it.daysMask, it.enabled)
        },
    )
}

/** Naming and retention of the rolling auto-backup files. */
object AutoBackupFiles {
    const val PREFIX = "ironhabits-auto-"
    const val EXTENSION = ".json"
    const val KEEP = 7

    fun nameFor(date: java.time.LocalDate) = "$PREFIX$date$EXTENSION"

    /** Auto-backup files to delete so that only the newest [KEEP] remain (ISO names sort by date). */
    fun toPrune(names: List<String>): List<String> =
        names.filter { it.startsWith(PREFIX) && it.endsWith(EXTENSION) }
            .sortedDescending()
            .drop(KEEP)
}
