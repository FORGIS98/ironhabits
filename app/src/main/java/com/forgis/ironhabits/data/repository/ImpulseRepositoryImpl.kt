package com.forgis.ironhabits.data.repository

import com.forgis.ironhabits.data.local.dao.ImpulseDao
import com.forgis.ironhabits.data.local.entity.ImpulseDailySnapshotEntity
import com.forgis.ironhabits.data.local.entity.ImpulseEventEntity
import com.forgis.ironhabits.data.local.entity.ImpulseHabitEntity
import com.forgis.ironhabits.domain.impulse.DailyImpulseCount
import com.forgis.ironhabits.domain.impulse.ImpulseDaySnapshot
import com.forgis.ironhabits.domain.impulse.ImpulseDirection
import com.forgis.ironhabits.domain.impulse.ImpulseHabit
import com.forgis.ironhabits.domain.impulse.ImpulseHabitDraft
import com.forgis.ironhabits.domain.impulse.ImpulseRepository
import com.forgis.ironhabits.domain.impulse.ImpulseTap
import com.forgis.ironhabits.domain.time.LogicalDateProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ImpulseRepositoryImpl @Inject constructor(
    private val dao: ImpulseDao,
    private val dates: LogicalDateProvider,
) : ImpulseRepository {

    override fun observeHabits(): Flow<List<ImpulseHabit>> =
        dao.observeActiveHabits().map { list -> list.map { it.toDomain() } }

    override suspend fun getHabits(): List<ImpulseHabit> =
        dao.getAllHabits().map { it.toDomain() }

    override suspend fun getHabit(id: Long): ImpulseHabit? = dao.getHabit(id)?.toDomain()

    override suspend fun create(draft: ImpulseHabitDraft): Long {
        val now = dates.now()
        return dao.insertHabit(
            ImpulseHabitEntity(
                name = draft.name.trim(),
                description = draft.description?.trim()?.ifEmpty { null },
                polarity = draft.polarity,
                createdAt = now,
                createdOn = dates.logicalDateOf(now),
                sortOrder = dao.nextSortOrder(),
            ),
        )
    }

    override suspend fun update(id: Long, draft: ImpulseHabitDraft) {
        val current = dao.getHabit(id) ?: return
        dao.updateHabit(
            current.copy(
                name = draft.name.trim(),
                description = draft.description?.trim()?.ifEmpty { null },
                polarity = draft.polarity,
            ),
        )
    }

    override suspend fun delete(id: Long) = dao.deleteHabit(id)

    override suspend fun reorder(ids: List<Long>) = dao.reorder(ids)

    override suspend fun recordTap(habitId: Long, direction: ImpulseDirection) {
        val now = dates.now()
        dao.insertEvent(ImpulseEventEntity(habitId = habitId, direction = direction, timestamp = now, logicalDate = dates.logicalDateOf(now)))
    }

    override suspend fun undoLastTap(habitId: Long, direction: ImpulseDirection): Boolean =
        dao.deleteLatestEvent(habitId, direction, dates.today()) > 0

    override suspend fun resetScore(habitId: Long) {
        val now = dates.now()
        dao.resetScore(habitId, now, dates.logicalDateOf(now))
    }

    override fun observeCountsBetween(from: LocalDate, to: LocalDate): Flow<Map<Long, Map<LocalDate, DailyImpulseCount>>> =
        dao.observeCountsBetween(from, to).map { rows ->
            rows.groupBy { it.habitId }.mapValues { (_, perHabit) ->
                perHabit.associate { it.logicalDate to DailyImpulseCount(it.positive, it.negative) }
            }
        }

    override suspend fun getDailyCounts(habitId: Long, from: LocalDate, to: LocalDate): Map<LocalDate, DailyImpulseCount> =
        dao.getDailyCounts(habitId, from, to).associate { it.logicalDate to DailyImpulseCount(it.positive, it.negative) }

    override fun observeTapsOn(date: LocalDate): Flow<Map<Long, List<ImpulseTap>>> =
        dao.observeEventsOn(date).map { events ->
            events.groupBy({ it.habitId }, { ImpulseTap(it.direction, it.timestamp) })
        }

    override suspend fun getTaps(habitId: Long, from: LocalDate, to: LocalDate): Map<LocalDate, List<ImpulseTap>> =
        dao.getEvents(habitId, from, to).groupBy({ it.logicalDate }, { ImpulseTap(it.direction, it.timestamp) })

    override fun observeLatestSnapshots(): Flow<Map<Long, ImpulseDaySnapshot>> =
        dao.observeLatestSnapshots().map { list -> list.associate { it.habitId to it.toDomain() } }

    override suspend fun getLatestSnapshot(habitId: Long): ImpulseDaySnapshot? =
        dao.getLatestSnapshot(habitId)?.toDomain()

    override suspend fun getSnapshotBefore(habitId: Long, date: LocalDate): ImpulseDaySnapshot? =
        dao.getSnapshotBefore(habitId, date)?.toDomain()

    override fun observeSnapshotsSince(habitId: Long, from: LocalDate): Flow<List<ImpulseDaySnapshot>> =
        dao.observeSnapshotsSince(habitId, from).map { list -> list.map { it.toDomain() } }

    override suspend fun replaceSnapshotsFrom(habitId: Long, from: LocalDate, snapshots: List<ImpulseDaySnapshot>) =
        dao.replaceSnapshotsFrom(
            habitId,
            from,
            snapshots.map { ImpulseDailySnapshotEntity(habitId, it.date, it.positive, it.negative, it.score) },
        )

    private fun ImpulseHabitEntity.toDomain() =
        ImpulseHabit(id, name, description, polarity, createdOn, sortOrder, scoreResetAt, scoreResetOn)

    private fun ImpulseDailySnapshotEntity.toDomain() =
        ImpulseDaySnapshot(logicalDate, posCount, negCount, score)
}
