package com.forgis.ironhabits.data.repository

import com.forgis.ironhabits.data.local.dao.RoutineDao
import com.forgis.ironhabits.data.local.entity.RoutineEntity
import com.forgis.ironhabits.domain.routine.MeasureType
import com.forgis.ironhabits.domain.routine.Recurrence
import com.forgis.ironhabits.domain.routine.RecurrenceType
import com.forgis.ironhabits.domain.routine.Routine
import com.forgis.ironhabits.domain.routine.RoutineDraft
import com.forgis.ironhabits.domain.routine.RoutineRepository
import com.forgis.ironhabits.domain.routine.WeekDaysMask
import com.forgis.ironhabits.domain.time.LogicalDateProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RoutineRepositoryImpl @Inject constructor(
    private val dao: RoutineDao,
    private val dates: LogicalDateProvider,
) : RoutineRepository {

    override fun observeRoutines(): Flow<List<Routine>> =
        dao.observeActiveRoutines().map { list -> list.map { it.toDomain() } }

    override suspend fun getRoutine(id: Long): Routine? = dao.getRoutine(id)?.toDomain()

    override suspend fun create(draft: RoutineDraft): Long {
        val now = dates.now()
        val today = dates.logicalDateOf(now)
        return dao.insertRoutine(
            draft.applyTo(
                RoutineEntity(
                    name = "",
                    measureType = draft.measureType,
                    targetValue = 1.0,
                    recurrenceType = RecurrenceType.DAILY,
                    startDate = maxOf(draft.startDate ?: today, today),
                    createdAt = now,
                    sortOrder = dao.nextSortOrder(),
                ),
            ),
        )
    }

    override suspend fun update(id: Long, draft: RoutineDraft) {
        val current = dao.getRoutine(id) ?: return
        val today = dates.today()
        // Only a routine that has not started yet can be rescheduled; moving a running one would
        // rewrite its history.
        val startDate = draft.startDate?.takeIf { current.startDate > today }?.let { maxOf(it, today) }
        dao.updateRoutine(draft.applyTo(current).let { if (startDate != null) it.copy(startDate = startDate) else it })
    }

    override suspend fun delete(id: Long) = dao.deleteRoutine(id)

    override fun observeValuesBetween(from: LocalDate, to: LocalDate): Flow<Map<Long, Map<LocalDate, Double>>> =
        dao.observeEntriesBetween(from, to).map { rows ->
            rows.groupBy { it.routineId }.mapValues { (_, entries) -> entries.associate { it.logicalDate to it.value } }
        }

    override fun observeValue(routineId: Long, date: LocalDate): Flow<Double> =
        dao.observeValue(routineId, date).map { it ?: 0.0 }.distinctUntilChanged()

    override suspend fun setValue(routineId: Long, date: LocalDate, value: Double) =
        dao.setValue(routineId, date, value, dates.now())

    override suspend fun addProgress(routineId: Long, date: LocalDate, delta: Double) =
        dao.addProgress(routineId, date, delta, dates.now())

    private fun RoutineDraft.applyTo(entity: RoutineEntity): RoutineEntity {
        val type: RecurrenceType
        var mask = WeekDaysMask.ALL
        var interval = 1
        var times = 1
        when (val r = recurrence) {
            Recurrence.Daily -> type = RecurrenceType.DAILY
            is Recurrence.WeeklyDays -> { type = RecurrenceType.WEEKLY_DAYS; mask = WeekDaysMask.toMask(r.days) }
            is Recurrence.EveryNDays -> { type = RecurrenceType.EVERY_N_DAYS; interval = r.n; times = r.times }
        }
        return entity.copy(
            name = name.trim(),
            description = description?.trim()?.ifEmpty { null },
            measureType = measureType,
            targetValue = if (measureType == MeasureType.BOOLEAN) 1.0 else targetValue,
            unitLabel = unitLabel?.trim()?.ifEmpty { null }.takeIf { measureType == MeasureType.QUANTITY },
            recurrenceType = type,
            weekDaysMask = mask,
            intervalDays = interval,
            timesPerInterval = times,
        )
    }

    private fun RoutineEntity.toDomain() = Routine(
        id = id,
        name = name,
        description = description,
        measureType = measureType,
        targetValue = targetValue,
        unitLabel = unitLabel,
        recurrence = when (recurrenceType) {
            RecurrenceType.DAILY -> Recurrence.Daily
            RecurrenceType.WEEKLY_DAYS -> WeekDaysMask.fromMask(weekDaysMask)
                .takeIf { it.isNotEmpty() }?.let { Recurrence.WeeklyDays(it) } ?: Recurrence.Daily
            RecurrenceType.EVERY_N_DAYS -> intervalDays.coerceAtLeast(1).let { n ->
                Recurrence.EveryNDays(n, timesPerInterval.coerceIn(1, n))
            }
        },
        startDate = startDate,
        sortOrder = sortOrder,
    )
}
