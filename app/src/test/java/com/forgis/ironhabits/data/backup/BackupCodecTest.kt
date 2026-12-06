package com.forgis.ironhabits.data.backup

import com.forgis.ironhabits.domain.impulse.ImpulseDirection
import com.forgis.ironhabits.domain.impulse.ImpulsePolarity
import com.forgis.ironhabits.domain.routine.MeasureType
import com.forgis.ironhabits.domain.routine.RecurrenceType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.Instant
import java.time.LocalDate

private val DAY = LocalDate.of(2026, 11, 2)
private val NOW = Instant.parse("2026-12-02T20:15:30.123Z")

private fun sample() = BackupFile(
    exportedAt = NOW,
    appVersion = "1.0",
    preferences = BackupPreferences(dayStartMinute = 120, hapticsEnabled = true, checkInEnabled = true, checkInMinute = 1260),
    impulseHabits = listOf(
        ImpulseHabitDto(1, "Agua", "8 vasos", ImpulsePolarity.POSITIVE_ONLY, NOW, DAY, 0, false, NOW, DAY.plusDays(30)),
    ),
    impulseEvents = listOf(ImpulseEventDto(10, 1, ImpulseDirection.POSITIVE, NOW, DAY)),
    impulseSnapshots = listOf(ImpulseSnapshotDto(1, DAY, 1, 0, -12.5)),
    routines = listOf(
        RoutineDto(2, "Correr", null, MeasureType.QUANTITY, 5000.0, "m", RecurrenceType.WEEKLY_DAYS, 0b0101010, 1, DAY, NOW, 0, false),
        RoutineDto(
            6, "Meditar", null, MeasureType.BOOLEAN, 1.0, null, RecurrenceType.EVERY_N_DAYS, 0b1111111, 7, DAY, NOW, 1, false,
            timesPerInterval = 4,
        ),
    ),
    routineEntries = listOf(RoutineEntryDto(2, DAY, 2500.0, NOW)),
    counters = listOf(CounterDto(3, "Sin alcohol", null, NOW, true, 1000, NOW, 0, false)),
    counterAttempts = listOf(CounterAttemptDto(4, 3, NOW.minusSeconds(60), NOW, 60_000, "Boda")),
    graceDays = listOf(GraceDayDto(DAY.plusDays(1), "Gripe")),
    reminders = listOf(ReminderDto(5, impulseHabitId = 1, minuteOfDay = 540, daysMask = 0b1111111, enabled = true)),
)

class BackupCodecTest {

    @Test
    fun `round trip is lossless`() {
        val file = sample()
        assertEquals(file, BackupCodec.decode(BackupCodec.encode(file)))
    }

    @Test
    fun `v1 backups without timesPerInterval still decode as once per interval`() {
        val v1 = BackupCodec.encode(sample())
            .replace("\"schemaVersion\": 3", "\"schemaVersion\": 1")
            .replace(Regex(",\\s*\"timesPerInterval\": \\d+"), "")
        val routines = BackupCodec.decode(v1).routines
        assertEquals(listOf(1, 1), routines.map { it.timesPerInterval })
    }

    @Test
    fun `v2 backups decode without reset and drop their old-scale EMA snapshots`() {
        val v2 = BackupCodec.encode(sample())
            .replace("\"schemaVersion\": 3", "\"schemaVersion\": 2")
            .replace(Regex(",\\s*\"scoreResetAt\": \"[^\"]+\",\\s*\"scoreResetOn\": \"[^\"]+\""), "")
            .replace("\"score\": -12.5", "\"emaScore\": 0.115")
        val file = BackupCodec.decode(v2)
        assertEquals(emptyList<ImpulseSnapshotDto>(), file.impulseSnapshots)
        assertEquals(null, file.impulseHabits.single().scoreResetAt)
        assertEquals(null, file.impulseHabits.single().scoreResetOn)
    }

    @Test
    fun `dates are human readable ISO strings`() {
        val json = BackupCodec.encode(sample())
        assertTrue("\"exportedAt\": \"2026-12-02T20:15:30.123Z\"" in json)
        assertTrue("\"logicalDate\": \"2026-11-02\"" in json)
        assertTrue("\"polarity\": \"POSITIVE_ONLY\"" in json)
    }

    @Nested
    inner class Rejections {
        @Test
        fun `not json`() {
            assertThrows<BackupException.NotABackup> { BackupCodec.decode("hello") }
        }

        @Test
        fun `json of another app`() {
            assertThrows<BackupException.NotABackup> { BackupCodec.decode("""{"format":"other","schemaVersion":1}""") }
        }

        @Test
        fun `newer schema`() {
            val json = BackupCodec.encode(sample()).replace("\"schemaVersion\": 3", "\"schemaVersion\": 4")
            assertEquals(4, assertThrows<BackupException.UnsupportedVersion> { BackupCodec.decode(json) }.version)
        }

        @Test
        fun `unknown field or bad enum`() {
            val extra = BackupCodec.encode(sample()).replace("\"appVersion\"", "\"surprise\": 1, \"appVersion\"")
            assertThrows<BackupException.Invalid> { BackupCodec.decode(extra) }
            val badEnum = BackupCodec.encode(sample()).replace("POSITIVE_ONLY", "SIDEWAYS")
            assertThrows<BackupException.Invalid> { BackupCodec.decode(badEnum) }
        }

        @Test
        fun `bad date`() {
            val json = BackupCodec.encode(sample()).replace("2026-11-03", "2026-13-40")
            assertThrows<BackupException.Invalid> { BackupCodec.decode(json) }
        }
    }

    @Nested
    inner class Validation {
        @Test
        fun `valid sample has no issues`() {
            assertEquals(emptyList<String>(), BackupValidator.validate(sample()))
        }

        @Test
        fun `broken references are reported`() {
            val file = sample().copy(
                impulseEvents = listOf(ImpulseEventDto(10, 99, ImpulseDirection.POSITIVE, NOW, DAY)),
                routineEntries = listOf(RoutineEntryDto(42, DAY, 1.0, NOW)),
                counterAttempts = listOf(CounterAttemptDto(4, 77, NOW, NOW, 0, null)),
            )
            val issues = BackupValidator.validate(file)
            assertEquals(3, issues.size, issues.toString())
            assertTrue(issues.all { "references a missing" in it })
        }

        @Test
        fun `duplicates and out-of-range values are reported`() {
            val habit = sample().impulseHabits.single()
            val file = sample().copy(
                impulseHabits = listOf(habit, habit.copy(scoreResetOn = null)),
                impulseSnapshots = listOf(ImpulseSnapshotDto(1, DAY, 0, 0, 21.3)),
                routines = sample().routines.map { it.copy(targetValue = 0.0, weekDaysMask = 0, timesPerInterval = 9) },
                reminders = listOf(ReminderDto(5, impulseHabitId = 1, routineId = 2, minuteOfDay = 1440, daysMask = 0, enabled = true)),
                preferences = sample().preferences.copy(dayStartMinute = -1),
            )
            val issues = BackupValidator.validate(file)
            listOf("Duplicate impulseHabits.id", "scoreResetAt and scoreResetOn", "score out of", "targetValue", "timesPerInterval", "WEEKLY_DAYS", "exactly one", "minuteOfDay", "daysMask", "dayStartMinute")
                .forEach { key -> assertTrue(issues.any { key in it }, "Missing '$key' in $issues") }
        }

        @Test
        fun `codec surfaces validation issues`() {
            val json = BackupCodec.encode(sample().copy(impulseEvents = listOf(ImpulseEventDto(10, 99, ImpulseDirection.NEGATIVE, NOW, DAY))))
            val error = assertThrows<BackupException.Invalid> { BackupCodec.decode(json) }
            assertTrue(error.issues.single().startsWith("impulseEvents[0].habitId=99"))
        }
    }

    @Test
    fun `mapping to entities and back is lossless`() {
        val file = sample()
        val db = BackupMapping.toSnapshot(file)
        assertEquals(file, BackupMapping.toFile(db, file.preferences, file.exportedAt, file.appVersion))
    }

    @Test
    fun `auto backup keeps the newest files only`() {
        assertEquals("ironhabits-auto-2026-12-02.json", AutoBackupFiles.nameFor(LocalDate.of(2026, 12, 2)))
        val names = (1..10).map { AutoBackupFiles.nameFor(LocalDate.of(2026, 11, it)) } + listOf("notes.txt", "ironhabits-backup-2026-01-01.json")
        assertEquals((1..3).map { AutoBackupFiles.nameFor(LocalDate.of(2026, 11, it)) }.sortedDescending(), AutoBackupFiles.toPrune(names))
    }
}
