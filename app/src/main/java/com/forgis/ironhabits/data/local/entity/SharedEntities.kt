package com.forgis.ironhabits.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate

/** Day exempt from penalties (illness, travel...): no implicit impulse step, routines become N/A. */
@Entity(tableName = "grace_days")
data class GraceDayEntity(
    @PrimaryKey val logicalDate: LocalDate,
    val note: String? = null,
)

/**
 * Per-habit reminder. Exactly one of [impulseHabitId] / [routineId] is set (enforced by the
 * repository). The global daily check-in lives in preferences, not here.
 */
@Entity(
    tableName = "reminders",
    foreignKeys = [
        ForeignKey(
            entity = ImpulseHabitEntity::class,
            parentColumns = ["id"],
            childColumns = ["impulseHabitId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = RoutineEntity::class,
            parentColumns = ["id"],
            childColumns = ["routineId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["impulseHabitId"]), Index(value = ["routineId"])],
)
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val impulseHabitId: Long? = null,
    val routineId: Long? = null,
    /** Local wall-clock time, minutes since 00:00 (0..1439). */
    val minuteOfDay: Int,
    /** Same bit layout as `WeekDaysMask` (bit 0 = Monday). */
    val daysMask: Int,
    val enabled: Boolean = true,
)
