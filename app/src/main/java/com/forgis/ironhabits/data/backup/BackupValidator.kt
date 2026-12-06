package com.forgis.ironhabits.data.backup

import com.forgis.ironhabits.domain.impulse.ImpulseScoreEngine
import com.forgis.ironhabits.domain.routine.RecurrenceType
import com.forgis.ironhabits.domain.routine.WeekDaysMask

/**
 * Semantic checks the JSON schema alone cannot express: unique keys, referential integrity and
 * value ranges. Messages are technical (English) and shown verbatim as diagnostic detail.
 */
object BackupValidator {

    private const val MAX_ISSUES = 20
    private const val MINUTES_PER_DAY = 24 * 60

    fun validate(file: BackupFile): List<String> {
        val issues = mutableListOf<String>()
        fun check(condition: Boolean, message: () -> String) {
            if (!condition && issues.size < MAX_ISSUES) issues += message()
        }

        with(file.preferences) {
            check(dayStartMinute in 0 until MINUTES_PER_DAY) { "preferences.dayStartMinute out of range: $dayStartMinute" }
            check(checkInMinute in 0 until MINUTES_PER_DAY) { "preferences.checkInMinute out of range: $checkInMinute" }
        }

        val habitIds = file.impulseHabits.map { it.id }
        val routineIds = file.routines.map { it.id }
        val counterIds = file.counters.map { it.id }
        checkUnique("impulseHabits.id", habitIds, ::check)
        checkUnique("impulseEvents.id", file.impulseEvents.map { it.id }, ::check)
        checkUnique("impulseSnapshots(habitId, logicalDate)", file.impulseSnapshots.map { it.habitId to it.logicalDate }, ::check)
        checkUnique("routines.id", routineIds, ::check)
        checkUnique("routineEntries(routineId, logicalDate)", file.routineEntries.map { it.routineId to it.logicalDate }, ::check)
        checkUnique("counters.id", counterIds, ::check)
        checkUnique("counterAttempts.id", file.counterAttempts.map { it.id }, ::check)
        checkUnique("graceDays.logicalDate", file.graceDays.map { it.logicalDate }, ::check)
        checkUnique("reminders.id", file.reminders.map { it.id }, ::check)

        val habits = habitIds.toSet()
        val routines = routineIds.toSet()
        val counters = counterIds.toSet()

        file.impulseHabits.forEachIndexed { i, h ->
            check(h.id > 0) { "impulseHabits[$i].id must be positive" }
            check(h.name.isNotBlank()) { "impulseHabits[$i].name is blank" }
            check((h.scoreResetAt == null) == (h.scoreResetOn == null)) {
                "impulseHabits[$i] must set both scoreResetAt and scoreResetOn, or neither"
            }
        }
        file.impulseEvents.forEachIndexed { i, e ->
            check(e.habitId in habits) { "impulseEvents[$i].habitId=${e.habitId} references a missing habit" }
        }
        file.impulseSnapshots.forEachIndexed { i, s ->
            check(s.habitId in habits) { "impulseSnapshots[$i].habitId=${s.habitId} references a missing habit" }
            check(s.posCount >= 0 && s.negCount >= 0) { "impulseSnapshots[$i] has negative counts" }
            check(s.score.isFinite() && s.score in ImpulseScoreEngine.MIN_SCORE..ImpulseScoreEngine.MAX_SCORE) {
                "impulseSnapshots[$i].score out of [${ImpulseScoreEngine.MIN_SCORE}, ${ImpulseScoreEngine.MAX_SCORE}]: ${s.score}"
            }
        }
        file.routines.forEachIndexed { i, r ->
            check(r.id > 0) { "routines[$i].id must be positive" }
            check(r.name.isNotBlank()) { "routines[$i].name is blank" }
            check(r.targetValue.isFinite() && r.targetValue > 0) { "routines[$i].targetValue must be > 0: ${r.targetValue}" }
            check(r.intervalDays >= 1) { "routines[$i].intervalDays must be >= 1: ${r.intervalDays}" }
            check(r.timesPerInterval in 1..r.intervalDays) {
                "routines[$i].timesPerInterval must be in 1..intervalDays: ${r.timesPerInterval}"
            }
            check(r.weekDaysMask in 0..WeekDaysMask.ALL) { "routines[$i].weekDaysMask out of range: ${r.weekDaysMask}" }
            check(r.recurrenceType != RecurrenceType.WEEKLY_DAYS || r.weekDaysMask != 0) {
                "routines[$i] is WEEKLY_DAYS without any day"
            }
        }
        file.routineEntries.forEachIndexed { i, e ->
            check(e.routineId in routines) { "routineEntries[$i].routineId=${e.routineId} references a missing routine" }
            check(e.value.isFinite() && e.value > 0) { "routineEntries[$i].value must be > 0: ${e.value}" }
        }
        file.counters.forEachIndexed { i, c ->
            check(c.id > 0) { "counters[$i].id must be positive" }
            check(c.name.isNotBlank()) { "counters[$i].name is blank" }
            check(c.bestDurationMillis >= 0) { "counters[$i].bestDurationMillis is negative" }
        }
        file.counterAttempts.forEachIndexed { i, a ->
            check(a.counterId in counters) { "counterAttempts[$i].counterId=${a.counterId} references a missing counter" }
            check(!a.endTimestamp.isBefore(a.startTimestamp)) { "counterAttempts[$i] ends before it starts" }
            check(a.durationMillis >= 0) { "counterAttempts[$i].durationMillis is negative" }
        }
        file.reminders.forEachIndexed { i, r ->
            val targets = listOfNotNull(r.impulseHabitId, r.routineId).size
            check(targets == 1) { "reminders[$i] must reference exactly one habit or routine" }
            r.impulseHabitId?.let { id -> check(id in habits) { "reminders[$i].impulseHabitId=$id references a missing habit" } }
            r.routineId?.let { id -> check(id in routines) { "reminders[$i].routineId=$id references a missing routine" } }
            check(r.minuteOfDay in 0 until MINUTES_PER_DAY) { "reminders[$i].minuteOfDay out of range: ${r.minuteOfDay}" }
            check(r.daysMask in 1..WeekDaysMask.ALL) { "reminders[$i].daysMask out of range: ${r.daysMask}" }
        }
        return issues
    }

    private fun <T> checkUnique(name: String, keys: List<T>, check: (Boolean, () -> String) -> Unit) {
        val duplicates = keys.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
        check(duplicates.isEmpty()) { "Duplicate $name: ${duplicates.take(3).joinToString()}" }
    }
}
