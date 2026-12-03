package com.forgis.ironhabits.domain.grace

import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

interface GraceDayRepository {
    fun observeDates(): Flow<Set<LocalDate>>
    suspend fun getDatesBetween(from: LocalDate, to: LocalDate): Set<LocalDate>
}
