package com.forgis.ironhabits.data.repository

import com.forgis.ironhabits.data.local.dao.ReminderDao
import com.forgis.ironhabits.data.local.entity.ReminderEntity
import com.forgis.ironhabits.domain.reminder.Reminder
import com.forgis.ironhabits.domain.reminder.ReminderDraft
import com.forgis.ironhabits.domain.reminder.ReminderRepository
import com.forgis.ironhabits.domain.reminder.ReminderTarget
import com.forgis.ironhabits.domain.routine.WeekDaysMask
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReminderRepositoryImpl @Inject constructor(
    private val dao: ReminderDao,
) : ReminderRepository {

    override fun observeFor(target: ReminderTarget): Flow<List<Reminder>> = when (target) {
        is ReminderTarget.Impulse -> dao.observeForImpulse(target.habitId)
        is ReminderTarget.Routine -> dao.observeForRoutine(target.routineId)
    }.map { list -> list.mapNotNull { it.toDomain() } }

    override suspend fun getFor(target: ReminderTarget): List<Reminder> = when (target) {
        is ReminderTarget.Impulse -> dao.getForImpulse(target.habitId)
        is ReminderTarget.Routine -> dao.getForRoutine(target.routineId)
    }.mapNotNull { it.toDomain() }

    override suspend fun get(id: Long): Reminder? = dao.get(id)?.toDomain()

    override suspend fun getEnabled(): List<Reminder> = dao.getEnabled().mapNotNull { it.toDomain() }

    override suspend fun replaceFor(target: ReminderTarget, drafts: List<ReminderDraft>): List<Reminder> {
        val rows = drafts.filter { it.days.isNotEmpty() }.map { it.toEntity(target) }
        when (target) {
            is ReminderTarget.Impulse -> dao.replaceForImpulse(target.habitId, rows)
            is ReminderTarget.Routine -> dao.replaceForRoutine(target.routineId, rows)
        }
        return getFor(target)
    }

    private fun ReminderDraft.toEntity(target: ReminderTarget) = ReminderEntity(
        impulseHabitId = (target as? ReminderTarget.Impulse)?.habitId,
        routineId = (target as? ReminderTarget.Routine)?.routineId,
        minuteOfDay = time.hour * 60 + time.minute,
        daysMask = WeekDaysMask.toMask(days),
        enabled = enabled,
    )

    /** Rows violating the "exactly one target" invariant are ignored rather than crashing. */
    private fun ReminderEntity.toDomain(): Reminder? {
        val target = when {
            impulseHabitId != null && routineId == null -> ReminderTarget.Impulse(impulseHabitId)
            routineId != null && impulseHabitId == null -> ReminderTarget.Routine(routineId)
            else -> return null
        }
        val minute = minuteOfDay.coerceIn(0, 24 * 60 - 1)
        return Reminder(id, target, LocalTime.of(minute / 60, minute % 60), WeekDaysMask.fromMask(daysMask), enabled)
    }
}
