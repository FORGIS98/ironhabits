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
}
