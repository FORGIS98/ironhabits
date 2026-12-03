package com.forgis.ironhabits.data.repository

import com.forgis.ironhabits.data.local.dao.GraceDayDao
import com.forgis.ironhabits.data.local.entity.GraceDayEntity
import com.forgis.ironhabits.domain.grace.GraceDay
import com.forgis.ironhabits.domain.grace.GraceDayRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GraceDayRepositoryImpl @Inject constructor(
    private val dao: GraceDayDao,
) : GraceDayRepository {

    override fun observeDates(): Flow<Set<LocalDate>> =
        dao.observeAll().map { list -> list.mapTo(HashSet()) { it.logicalDate } }

    override fun observeAll(): Flow<List<GraceDay>> =
        dao.observeAll().map { list -> list.map { GraceDay(it.logicalDate, it.note) } }

    override suspend fun getDatesBetween(from: LocalDate, to: LocalDate): Set<LocalDate> =
        dao.getDatesBetween(from, to).toSet()

    override suspend fun add(day: GraceDay) = dao.upsert(GraceDayEntity(day.date, day.note))

    override suspend fun remove(date: LocalDate) = dao.delete(date)
}
