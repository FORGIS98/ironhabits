package com.forgis.ironhabits.data.repository

import com.forgis.ironhabits.data.local.dao.CounterDao
import com.forgis.ironhabits.data.local.entity.CounterAttemptEntity
import com.forgis.ironhabits.data.local.entity.CounterEntity
import com.forgis.ironhabits.domain.counter.Counter
import com.forgis.ironhabits.domain.counter.CounterAttempt
import com.forgis.ironhabits.domain.counter.CounterDraft
import com.forgis.ironhabits.domain.counter.CounterRepository
import com.forgis.ironhabits.domain.time.TimeSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CounterRepositoryImpl @Inject constructor(
    private val dao: CounterDao,
    private val time: TimeSource,
) : CounterRepository {

    override fun observeCounters(): Flow<List<Counter>> =
        dao.observeActiveCounters().map { list -> list.map { it.toDomain() } }

    override fun observeCounter(id: Long): Flow<Counter?> = dao.observeCounter(id).map { it?.toDomain() }

    override suspend fun getCounter(id: Long): Counter? = dao.getCounter(id)?.toDomain()

    override suspend fun create(draft: CounterDraft): Long {
        val now = time.now()
        return dao.insertCounter(
            CounterEntity(
                name = draft.name.trim(),
                description = draft.description?.trim()?.ifEmpty { null },
                startedAt = minOf(draft.startedAt, now),
                resettable = draft.resettable,
                createdAt = now,
                sortOrder = dao.nextSortOrder(),
            ),
        )
    }

    override suspend fun update(id: Long, draft: CounterDraft) {
        val current = dao.getCounter(id) ?: return
        dao.updateCounter(
            current.copy(
                name = draft.name.trim(),
                description = draft.description?.trim()?.ifEmpty { null },
                startedAt = minOf(draft.startedAt, time.now()),
                resettable = draft.resettable,
            ),
        )
    }

    override suspend fun delete(id: Long) = dao.deleteCounter(id)

    override fun observeAttempts(counterId: Long): Flow<List<CounterAttempt>> =
        dao.observeAttempts(counterId).map { list -> list.map { it.toDomain() } }

    override fun observeAverageDurations(): Flow<Map<Long, Long>> =
        dao.observeAverageDurations().map { rows -> rows.associate { it.counterId to it.averageMillis } }

    override suspend fun reset(counterId: Long, note: String?): Boolean =
        dao.reset(counterId, time.now(), note?.trim()?.ifEmpty { null })

    override suspend fun undoLastReset(counterId: Long): Boolean = dao.undoLastReset(counterId)

    private fun CounterEntity.toDomain() =
        Counter(id, name, description, startedAt, resettable, bestDurationMillis, sortOrder)

    private fun CounterAttemptEntity.toDomain() =
        CounterAttempt(id, counterId, startTimestamp, endTimestamp, durationMillis, note)
}
