package com.forgis.ironhabits.domain.counter

import kotlinx.coroutines.flow.Flow
import java.time.Instant

data class Counter(
    val id: Long,
    val name: String,
    val description: String?,
    val startedAt: Instant,
    val resettable: Boolean,
    val bestDurationMillis: Long,
    val sortOrder: Int,
)

data class CounterDraft(
    val name: String,
    val description: String?,
    val startedAt: Instant,
    val resettable: Boolean,
)

data class CounterAttempt(
    val id: Long,
    val counterId: Long,
    val start: Instant,
    val end: Instant,
    val durationMillis: Long,
    val note: String?,
)

interface CounterRepository {
    fun observeCounters(): Flow<List<Counter>>
    fun observeCounter(id: Long): Flow<Counter?>
    suspend fun getCounter(id: Long): Counter?
    suspend fun create(draft: CounterDraft): Long
    suspend fun update(id: Long, draft: CounterDraft)
    suspend fun delete(id: Long)

    fun observeAttempts(counterId: Long): Flow<List<CounterAttempt>>

    /** Mean length in millis of the finished attempts, by counter id. Counters never reset are absent. */
    fun observeAverageDurations(): Flow<Map<Long, Long>>

    /** Ends the current run now, archives it as an attempt and restarts from now. */
    suspend fun reset(counterId: Long, note: String?): Boolean

    /** Reverts the latest reset: restores the previous start and drops that attempt. */
    suspend fun undoLastReset(counterId: Long): Boolean
}
