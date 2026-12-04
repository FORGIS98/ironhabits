package com.forgis.ironhabits.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.forgis.ironhabits.domain.routine.MeasureType
import com.forgis.ironhabits.domain.routine.RecurrenceType
import java.time.Instant
import java.time.LocalDate

/**
 * Recurrence is flattened into three columns:
 * - [recurrenceType] discriminator,
 * - [weekDaysMask] (bit 0 = Monday) used by `WEEKLY_DAYS`,
 * - [intervalDays] and [timesPerInterval] used by `EVERY_N_DAYS` ("times in every N days").
 */
@Entity(tableName = "routines")
data class RoutineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String? = null,
    val measureType: MeasureType,
    /** BOOLEAN → 1, DURATION → seconds, QUANTITY → units. */
    val targetValue: Double,
    /** Display unit for QUANTITY routines (e.g. "m", "saltos"). */
    val unitLabel: String? = null,
    val recurrenceType: RecurrenceType,
    val weekDaysMask: Int = 0,
    val intervalDays: Int = 1,
    /** Added in DB v2; rows created before default to 1 ("once every N days"). */
    @ColumnInfo(defaultValue = "1") val timesPerInterval: Int = 1,
    val startDate: LocalDate,
    val createdAt: Instant,
    val sortOrder: Int = 0,
    val archived: Boolean = false,
)

/** Accumulated progress of a routine on one logical day (one row per routine and day). */
@Entity(
    tableName = "routine_entries",
    primaryKeys = ["routineId", "logicalDate"],
    foreignKeys = [
        ForeignKey(
            entity = RoutineEntity::class,
            parentColumns = ["id"],
            childColumns = ["routineId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["logicalDate"])],
)
data class RoutineEntryEntity(
    val routineId: Long,
    val logicalDate: LocalDate,
    val value: Double,
    val updatedAt: Instant,
)
