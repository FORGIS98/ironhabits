package com.forgis.ironhabits.domain.routine

import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

data class Routine(
    val id: Long,
    val name: String,
    val description: String?,
    val measureType: MeasureType,
    /** BOOLEAN → 1, DURATION → seconds, QUANTITY → units. */
    val targetValue: Double,
    val unitLabel: String?,
    val recurrence: Recurrence,
    val startDate: LocalDate,
    val sortOrder: Int,
) {
    val schedule: RoutineSchedule get() = RoutineSchedule(recurrence, startDate, targetValue)
}

data class RoutineDraft(
    val name: String,
    val description: String?,
    val measureType: MeasureType,
    val targetValue: Double,
    val unitLabel: String?,
    val recurrence: Recurrence,
    /**
     * First day the routine counts. Never earlier than today: on create, `null` means today; on
     * update, `null` keeps the stored date, and a routine that has already started keeps it too.
     */
    val startDate: LocalDate? = null,
)

interface RoutineRepository {
    fun observeRoutines(): Flow<List<Routine>>
    suspend fun getRoutine(id: Long): Routine?

    /** Creates the routine starting on [RoutineDraft.startDate], or today if unset. */
    suspend fun create(draft: RoutineDraft): Long
    suspend fun update(id: Long, draft: RoutineDraft)
    suspend fun delete(id: Long)

    /** Stores [ids] as the new display order (first = top). */
    suspend fun reorder(ids: List<Long>)

    /** routineId → (logical date → accumulated value) within `[from, to]`. */
    fun observeValuesBetween(from: LocalDate, to: LocalDate): Flow<Map<Long, Map<LocalDate, Double>>>
    fun observeValue(routineId: Long, date: LocalDate): Flow<Double>

    /** Sets the total progress of a day; a value ≤ 0 clears the entry. */
    suspend fun setValue(routineId: Long, date: LocalDate, value: Double)
}
