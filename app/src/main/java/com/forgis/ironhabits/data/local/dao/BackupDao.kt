package com.forgis.ironhabits.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import com.forgis.ironhabits.data.local.entity.CounterAttemptEntity
import com.forgis.ironhabits.data.local.entity.CounterEntity
import com.forgis.ironhabits.data.local.entity.GraceDayEntity
import com.forgis.ironhabits.data.local.entity.ImpulseDailySnapshotEntity
import com.forgis.ironhabits.data.local.entity.ImpulseEventEntity
import com.forgis.ironhabits.data.local.entity.ImpulseHabitEntity
import com.forgis.ironhabits.data.local.entity.ReminderEntity
import com.forgis.ironhabits.data.local.entity.RoutineEntity
import com.forgis.ironhabits.data.local.entity.RoutineEntryEntity

/** Whole-database dump and restore for JSON backups. */
@Dao
interface BackupDao {

    @Query("SELECT * FROM impulse_habits ORDER BY id") suspend fun habits(): List<ImpulseHabitEntity>
    @Query("SELECT * FROM impulse_events ORDER BY id") suspend fun events(): List<ImpulseEventEntity>
    @Query("SELECT * FROM impulse_daily_snapshots ORDER BY habitId, logicalDate") suspend fun snapshots(): List<ImpulseDailySnapshotEntity>
    @Query("SELECT * FROM routines ORDER BY id") suspend fun routines(): List<RoutineEntity>
    @Query("SELECT * FROM routine_entries ORDER BY routineId, logicalDate") suspend fun entries(): List<RoutineEntryEntity>
    @Query("SELECT * FROM counters ORDER BY id") suspend fun counters(): List<CounterEntity>
    @Query("SELECT * FROM counter_attempts ORDER BY id") suspend fun attempts(): List<CounterAttemptEntity>
    @Query("SELECT * FROM grace_days ORDER BY logicalDate") suspend fun graceDays(): List<GraceDayEntity>
    @Query("SELECT * FROM reminders ORDER BY id") suspend fun reminders(): List<ReminderEntity>

    @Insert suspend fun insertHabits(rows: List<ImpulseHabitEntity>)
    @Insert suspend fun insertEvents(rows: List<ImpulseEventEntity>)
    @Insert suspend fun insertSnapshots(rows: List<ImpulseDailySnapshotEntity>)
    @Insert suspend fun insertRoutines(rows: List<RoutineEntity>)
    @Insert suspend fun insertEntries(rows: List<RoutineEntryEntity>)
    @Insert suspend fun insertCounters(rows: List<CounterEntity>)
    @Insert suspend fun insertAttempts(rows: List<CounterAttemptEntity>)
    @Insert suspend fun insertGraceDays(rows: List<GraceDayEntity>)
    @Insert suspend fun insertReminders(rows: List<ReminderEntity>)

    // Parents cascade to their children; the child tables are cleared explicitly anyway.
    @Query("DELETE FROM reminders") suspend fun clearReminders()
    @Query("DELETE FROM impulse_events") suspend fun clearEvents()
    @Query("DELETE FROM impulse_daily_snapshots") suspend fun clearSnapshots()
    @Query("DELETE FROM impulse_habits") suspend fun clearHabits()
    @Query("DELETE FROM routine_entries") suspend fun clearEntries()
    @Query("DELETE FROM routines") suspend fun clearRoutines()
    @Query("DELETE FROM counter_attempts") suspend fun clearAttempts()
    @Query("DELETE FROM counters") suspend fun clearCounters()
    @Query("DELETE FROM grace_days") suspend fun clearGraceDays()

    /** Empties every table. */
    @Transaction
    suspend fun clearAll() {
        clearReminders(); clearEvents(); clearSnapshots(); clearHabits()
        clearEntries(); clearRoutines(); clearAttempts(); clearCounters(); clearGraceDays()
    }

    /** All-or-nothing: on any failure the previous data stays untouched. */
    @Transaction
    suspend fun replaceAll(snapshot: DatabaseSnapshot) {
        clearAll()
        with(snapshot) {
            insertHabits(habits); insertEvents(events); insertSnapshots(snapshots)
            insertRoutines(routines); insertEntries(entries)
            insertCounters(counters); insertAttempts(attempts)
            insertGraceDays(graceDays); insertReminders(reminders)
        }
    }
}

data class DatabaseSnapshot(
    val habits: List<ImpulseHabitEntity>,
    val events: List<ImpulseEventEntity>,
    val snapshots: List<ImpulseDailySnapshotEntity>,
    val routines: List<RoutineEntity>,
    val entries: List<RoutineEntryEntity>,
    val counters: List<CounterEntity>,
    val attempts: List<CounterAttemptEntity>,
    val graceDays: List<GraceDayEntity>,
    val reminders: List<ReminderEntity>,
)
