package com.forgis.ironhabits.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.forgis.ironhabits.data.local.entity.CounterAttemptEntity
import com.forgis.ironhabits.data.local.entity.CounterEntity
import kotlinx.coroutines.flow.Flow
import java.time.Duration
import java.time.Instant

/** Mean length of a counter's finished attempts. */
data class CounterAverageRow(val counterId: Long, val averageMillis: Long)

@Dao
interface CounterDao {

    @Query("SELECT * FROM counters WHERE archived = 0 ORDER BY sortOrder, id")
    fun observeActiveCounters(): Flow<List<CounterEntity>>

    @Query("SELECT * FROM counters ORDER BY sortOrder, id")
    suspend fun getAllCounters(): List<CounterEntity>

    @Query("SELECT * FROM counters WHERE id = :id")
    suspend fun getCounter(id: Long): CounterEntity?

    @Insert
    suspend fun insertCounter(counter: CounterEntity): Long

    @Update
    suspend fun updateCounter(counter: CounterEntity)

    @Query("DELETE FROM counters WHERE id = :id")
    suspend fun deleteCounter(id: Long)

    @Insert
    suspend fun insertAttempt(attempt: CounterAttemptEntity): Long

    @Query("SELECT * FROM counter_attempts WHERE counterId = :counterId ORDER BY endTimestamp DESC")
    fun observeAttempts(counterId: Long): Flow<List<CounterAttemptEntity>>

    @Query(
        "SELECT counterId, CAST(AVG(durationMillis) AS INTEGER) AS averageMillis " +
            "FROM counter_attempts GROUP BY counterId",
    )
    fun observeAverageDurations(): Flow<List<CounterAverageRow>>

    @Query("SELECT * FROM counter_attempts ORDER BY id")
    suspend fun getAllAttempts(): List<CounterAttemptEntity>

    /**
     * Abstinence reset: archives the running attempt, updates the record and restarts at [now].
     * Returns `false` if the counter does not exist or is not resettable.
     */
    @Transaction
    suspend fun reset(counterId: Long, now: Instant, note: String?): Boolean {
        val counter = getCounter(counterId) ?: return false
        if (!counter.resettable) return false
        val duration = Duration.between(counter.startedAt, now).toMillis().coerceAtLeast(0)
        insertAttempt(
            CounterAttemptEntity(
                counterId = counterId,
                startTimestamp = counter.startedAt,
                endTimestamp = now,
                durationMillis = duration,
                note = note,
            ),
        )
        updateCounter(
            counter.copy(
                startedAt = now,
                bestDurationMillis = maxOf(counter.bestDurationMillis, duration),
            ),
        )
        return true
    }

    @Query("SELECT * FROM counters WHERE id = :id")
    fun observeCounter(id: Long): Flow<CounterEntity?>

    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM counters")
    suspend fun nextSortOrder(): Int

    @Query("SELECT * FROM counter_attempts WHERE counterId = :counterId ORDER BY endTimestamp DESC, id DESC LIMIT 1")
    suspend fun getLatestAttempt(counterId: Long): CounterAttemptEntity?

    @Query("DELETE FROM counter_attempts WHERE id = :id")
    suspend fun deleteAttempt(id: Long)

    @Query("SELECT COALESCE(MAX(durationMillis), 0) FROM counter_attempts WHERE counterId = :counterId")
    suspend fun maxAttemptDuration(counterId: Long): Long

    /** Reverts the latest reset (mistaken tap): restores its start and recomputes the record. */
    @Transaction
    suspend fun undoLastReset(counterId: Long): Boolean {
        val counter = getCounter(counterId) ?: return false
        val attempt = getLatestAttempt(counterId) ?: return false
        deleteAttempt(attempt.id)
        updateCounter(
            counter.copy(
                startedAt = attempt.startTimestamp,
                bestDurationMillis = maxAttemptDuration(counterId),
            ),
        )
        return true
    }
}
