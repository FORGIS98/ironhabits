package com.forgis.ironhabits.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.Instant

@Entity(tableName = "counters")
data class CounterEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String? = null,
    /** Start of the current run (reset moves it to "now"). */
    val startedAt: Instant,
    /** Abstinence mode: shows the reset button and keeps attempt history. */
    val resettable: Boolean,
    /** Longest finished attempt. The UI shows max(this, current elapsed). */
    val bestDurationMillis: Long = 0,
    val createdAt: Instant,
    val sortOrder: Int = 0,
    val archived: Boolean = false,
)

@Entity(
    tableName = "counter_attempts",
    foreignKeys = [
        ForeignKey(
            entity = CounterEntity::class,
            parentColumns = ["id"],
            childColumns = ["counterId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["counterId"])],
)
data class CounterAttemptEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val counterId: Long,
    val startTimestamp: Instant,
    val endTimestamp: Instant,
    val durationMillis: Long,
    val note: String? = null,
)
