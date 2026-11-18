package com.forgis.ironhabits.data.backup

import kotlinx.serialization.Serializable

@Serializable
data class HabitBackupPayload(
    val version: Int,
    val exportedAtUtc: String,
    val cutoffMinutes: Int,
    val globalReminder: BackupGlobalReminder,
    val habits: List<BackupHabit>,
    val habitLogs: List<BackupHabitLog>,
    val lifestyles: List<BackupLifestyle>,
    val lifestyleLogs: List<BackupLifestyleLog>,
    val reminders: List<BackupReminder>
)

@Serializable
data class BackupGlobalReminder(
    val isEnabled: Boolean,
    val hour: Int,
    val minute: Int
)

@Serializable
data class BackupHabit(
    val id: Long,
    val name: String,
    val iconName: String,
    val accentColorHex: Long,
    val type: String,
    val targetValue: Double,
    val unitLabel: String?,
    val frequencyType: String,
    val daysOfWeekMask: Int?,
    val timesPerWeek: Int?,
    val intervalDays: Int?,
    val createdDate: String,
    val isArchived: Boolean,
    val sortOrder: Int
)

@Serializable
data class BackupHabitLog(
    val id: Long,
    val habitId: Long,
    val logicalDate: String,
    val currentValue: Double,
    val note: String?,
    val updatedAtUtc: Long
)

@Serializable
data class BackupLifestyle(
    val id: Long,
    val name: String,
    val iconName: String,
    val createdDate: String,
    val isArchived: Boolean,
    val sortOrder: Int
)

@Serializable
data class BackupLifestyleLog(
    val id: Long,
    val lifestyleId: Long,
    val logicalDate: String,
    val count: Int,
    val updatedAtUtc: Long
)

@Serializable
data class BackupReminder(
    val id: Long,
    val habitId: Long?,
    val title: String,
    val note: String?,
    val hour: Int,
    val minute: Int,
    val isOneTime: Boolean,
    val triggerDate: String?,
    val daysOfWeekMask: Int,
    val isEnabled: Boolean,
    val createdAtUtc: Long
)
