package com.forgis.ironhabits.data.backup

import com.forgis.ironhabits.domain.impulse.ImpulseDirection
import com.forgis.ironhabits.domain.impulse.ImpulsePolarity
import com.forgis.ironhabits.domain.routine.MeasureType
import com.forgis.ironhabits.domain.routine.RecurrenceType
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.time.Instant
import java.time.LocalDate

/*
 * Full-fidelity backup format. It mirrors the Room tables one to one (ids included) so a restore
 * reproduces the database exactly. Dates are ISO-8601 strings, enums are stored by name.
 *
 * Compatibility: bump [BackupFile.SCHEMA_VERSION] on any breaking change and keep decoding older
 * versions in BackupCodec.
 */

@Serializable
data class BackupFile(
    val format: String = FORMAT,
    val schemaVersion: Int = SCHEMA_VERSION,
    @Serializable(with = InstantIso::class) val exportedAt: Instant,
    val appVersion: String,
    val preferences: BackupPreferences,
    val impulseHabits: List<ImpulseHabitDto> = emptyList(),
    val impulseEvents: List<ImpulseEventDto> = emptyList(),
    val impulseSnapshots: List<ImpulseSnapshotDto> = emptyList(),
    val routines: List<RoutineDto> = emptyList(),
    val routineEntries: List<RoutineEntryDto> = emptyList(),
    val counters: List<CounterDto> = emptyList(),
    val counterAttempts: List<CounterAttemptDto> = emptyList(),
    val graceDays: List<GraceDayDto> = emptyList(),
    val reminders: List<ReminderDto> = emptyList(),
) {
    companion object {
        const val FORMAT = "ironhabits-backup"
        /**
         * v2: `routines[].timesPerInterval` ("K times every N days"). v1 files still decode, the
         * field defaulting to 1; the bump makes older apps reject v2 files with a clear error.
         */
        const val SCHEMA_VERSION = 2
    }
}

@Serializable
data class BackupPreferences(
    val dayStartMinute: Int,
    val hapticsEnabled: Boolean,
    val checkInEnabled: Boolean,
    val checkInMinute: Int,
)

@Serializable
data class ImpulseHabitDto(
    val id: Long,
    val name: String,
    val description: String? = null,
    val polarity: ImpulsePolarity,
    @Serializable(with = InstantIso::class) val createdAt: Instant,
    @Serializable(with = LocalDateIso::class) val createdOn: LocalDate,
    val sortOrder: Int,
    val archived: Boolean,
)

@Serializable
data class ImpulseEventDto(
    val id: Long,
    val habitId: Long,
    val direction: ImpulseDirection,
    @Serializable(with = InstantIso::class) val timestamp: Instant,
    @Serializable(with = LocalDateIso::class) val logicalDate: LocalDate,
)

@Serializable
data class ImpulseSnapshotDto(
    val habitId: Long,
    @Serializable(with = LocalDateIso::class) val logicalDate: LocalDate,
    val posCount: Int,
    val negCount: Int,
    val emaScore: Double,
)

@Serializable
data class RoutineDto(
    val id: Long,
    val name: String,
    val description: String? = null,
    val measureType: MeasureType,
    val targetValue: Double,
    val unitLabel: String? = null,
    val recurrenceType: RecurrenceType,
    val weekDaysMask: Int,
    val intervalDays: Int,
    @Serializable(with = LocalDateIso::class) val startDate: LocalDate,
    @Serializable(with = InstantIso::class) val createdAt: Instant,
    val sortOrder: Int,
    val archived: Boolean,
    /** Added after schema v1 with a default, so older backups still decode as "once". */
    val timesPerInterval: Int = 1,
)

@Serializable
data class RoutineEntryDto(
    val routineId: Long,
    @Serializable(with = LocalDateIso::class) val logicalDate: LocalDate,
    val value: Double,
    @Serializable(with = InstantIso::class) val updatedAt: Instant,
)

@Serializable
data class CounterDto(
    val id: Long,
    val name: String,
    val description: String? = null,
    @Serializable(with = InstantIso::class) val startedAt: Instant,
    val resettable: Boolean,
    val bestDurationMillis: Long,
    @Serializable(with = InstantIso::class) val createdAt: Instant,
    val sortOrder: Int,
    val archived: Boolean,
)

@Serializable
data class CounterAttemptDto(
    val id: Long,
    val counterId: Long,
    @Serializable(with = InstantIso::class) val startTimestamp: Instant,
    @Serializable(with = InstantIso::class) val endTimestamp: Instant,
    val durationMillis: Long,
    val note: String? = null,
)

@Serializable
data class GraceDayDto(
    @Serializable(with = LocalDateIso::class) val logicalDate: LocalDate,
    val note: String? = null,
)

@Serializable
data class ReminderDto(
    val id: Long,
    val impulseHabitId: Long? = null,
    val routineId: Long? = null,
    val minuteOfDay: Int,
    val daysMask: Int,
    val enabled: Boolean,
)

object LocalDateIso : KSerializer<LocalDate> {
    override val descriptor = PrimitiveSerialDescriptor("LocalDateIso", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: LocalDate) = encoder.encodeString(value.toString())
    override fun deserialize(decoder: Decoder): LocalDate = LocalDate.parse(decoder.decodeString())
}

object InstantIso : KSerializer<Instant> {
    override val descriptor = PrimitiveSerialDescriptor("InstantIso", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: Instant) = encoder.encodeString(value.toString())
    override fun deserialize(decoder: Decoder): Instant = Instant.parse(decoder.decodeString())
}
