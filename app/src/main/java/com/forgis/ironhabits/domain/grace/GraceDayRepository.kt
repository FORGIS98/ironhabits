package com.forgis.ironhabits.domain.grace

import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/** A day exempt from penalties (illness, travel...). */
data class GraceDay(val date: LocalDate, val note: String?)

interface GraceDayRepository {
    fun observeDates(): Flow<Set<LocalDate>>
    fun observeAll(): Flow<List<GraceDay>>
    suspend fun getDatesBetween(from: LocalDate, to: LocalDate): Set<LocalDate>
    suspend fun add(day: GraceDay)
    suspend fun remove(date: LocalDate)
}
