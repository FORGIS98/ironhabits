package com.forgis.ironhabits.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate

enum class HabitType {
    BOOLEAN,
    QUANTIFIABLE,
    ABSTINENCE
}

enum class FrequencyType {
    DAILY,
    SPECIFIC_DAYS,
    TIMES_PER_WEEK,
    EVERY_N_DAYS
}

@Entity(tableName = "habits")
data class HabitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val iconName: String,
    val accentColorHex: Long,
    val type: HabitType,
    val targetValue: Double = 1.0,
    val unitLabel: String? = null,
    val frequencyType: FrequencyType,
    val daysOfWeekMask: Int? = null,
    val timesPerWeek: Int? = null,
    val intervalDays: Int? = null,
    val createdDate: LocalDate,
    val isArchived: Boolean = false,
    val sortOrder: Int = 0
)

@Entity(
    tableName = "habit_logs",
    foreignKeys = [
        ForeignKey(
            entity = HabitEntity::class,
            parentColumns = ["id"],
            childColumns = ["habitId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["habitId", "logicalDate"], unique = true)]
)
data class HabitLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val habitId: Long,
    val logicalDate: LocalDate,
    val currentValue: Double = 0.0,
    val note: String? = null,
    val updatedAtUtc: Long
)

@Entity(tableName = "lifestyles")
data class LifestyleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val iconName: String,
    val createdDate: LocalDate,
    val isArchived: Boolean = false,
    val sortOrder: Int = 0
)

@Entity(
    tableName = "lifestyle_logs",
    foreignKeys = [
        ForeignKey(
            entity = LifestyleEntity::class,
            parentColumns = ["id"],
            childColumns = ["lifestyleId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["lifestyleId", "logicalDate"], unique = true)]
)
data class LifestyleLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val lifestyleId: Long,
    val logicalDate: LocalDate,
    val count: Int = 0,
    val updatedAtUtc: Long
)

@Entity(
    tableName = "reminders",
    foreignKeys = [
        ForeignKey(
            entity = HabitEntity::class,
            parentColumns = ["id"],
            childColumns = ["habitId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["habitId"])]
)
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val habitId: Long? = null,
    val title: String,
    val note: String? = null,
    val hour: Int,
    val minute: Int,
    val isOneTime: Boolean = false,
    val triggerDate: LocalDate? = null,
    val daysOfWeekMask: Int = 127,
    val isEnabled: Boolean = true,
    val createdAtUtc: Long
)
