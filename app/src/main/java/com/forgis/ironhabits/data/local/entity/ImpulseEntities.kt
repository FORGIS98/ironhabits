package com.forgis.ironhabits.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.forgis.ironhabits.domain.impulse.ImpulseDirection
import com.forgis.ironhabits.domain.impulse.ImpulsePolarity
import java.time.Instant
import java.time.LocalDate

@Entity(tableName = "impulse_habits")
data class ImpulseHabitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String? = null,
    val polarity: ImpulsePolarity,
    val createdAt: Instant,
    /** Logical date of creation: replay starts here and its idle close is frozen. */
    val createdOn: LocalDate,
    val sortOrder: Int = 0,
    val archived: Boolean = false,
)

/**
 * One tap on `+` or `-`. [logicalDate] is resolved at write time via `LogicalDateProvider`, so
 * later changes to the day-start setting never rewrite history.
 */
@Entity(
    tableName = "impulse_events",
    foreignKeys = [
        ForeignKey(
            entity = ImpulseHabitEntity::class,
            parentColumns = ["id"],
            childColumns = ["habitId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["habitId", "logicalDate"])],
)
data class ImpulseEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val habitId: Long,
    val direction: ImpulseDirection,
    val timestamp: Instant,
    val logicalDate: LocalDate,
)

/** Closed-day EMA snapshot. Feeds the analytics chart and seeds the next rollover. */
@Entity(
    tableName = "impulse_daily_snapshots",
    primaryKeys = ["habitId", "logicalDate"],
    foreignKeys = [
        ForeignKey(
            entity = ImpulseHabitEntity::class,
            parentColumns = ["id"],
            childColumns = ["habitId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class ImpulseDailySnapshotEntity(
    val habitId: Long,
    val logicalDate: LocalDate,
    val posCount: Int,
    val negCount: Int,
    val emaScore: Double,
)

/** Projection for `GROUP BY logicalDate` count queries. */
data class ImpulseDayCountRow(
    val logicalDate: LocalDate,
    val positive: Int,
    val negative: Int,
)
