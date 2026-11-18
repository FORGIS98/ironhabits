package com.forgis.ironhabits.domain.usecase

import com.forgis.ironhabits.data.local.entity.FrequencyType
import com.forgis.ironhabits.data.local.entity.HabitEntity
import com.forgis.ironhabits.data.local.entity.HabitLogEntity
import com.forgis.ironhabits.data.local.entity.HabitType
import com.forgis.ironhabits.domain.model.DayEvaluation
import com.forgis.ironhabits.domain.model.HabitWithStats
import com.forgis.ironhabits.domain.model.HabitStreak
import com.forgis.ironhabits.domain.model.HeatmapCell
import com.forgis.ironhabits.domain.model.WeeklyDayCell
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import javax.inject.Inject

class HabitProgressEvaluator @Inject constructor() {
    fun habitWithStats(
        habit: HabitEntity,
        todayLogicalDate: LocalDate,
        logs: Iterable<HabitLogEntity>
    ): HabitWithStats {
        val logList = logs.toList()
        val todayLog = logList.firstOrNull { it.logicalDate == todayLogicalDate }
        val streak = streak(habit, todayLogicalDate, logList)
        return HabitWithStats(
            habit = habit,
            todayValue = todayLog?.currentValue ?: 0.0,
            todayEvaluation = evaluate(habit, todayLogicalDate, todayLogicalDate, logList),
            currentStreak = streak.current,
            bestStreak = streak.best
        )
    }

    fun weeklyDays(
        habit: HabitEntity,
        todayLogicalDate: LocalDate,
        logs: Iterable<HabitLogEntity>
    ): List<WeeklyDayCell> {
        val logList = logs.toList()
        val logsByDate = logList.associateBy { it.logicalDate }
        return (6 downTo 0).map { offset ->
            val date = todayLogicalDate.minusDays(offset.toLong())
            WeeklyDayCell(
                date = date,
                evaluation = evaluate(habit, date, todayLogicalDate, logsByDate),
                currentValue = logsByDate[date]?.currentValue ?: 0.0,
                isToday = date == todayLogicalDate
            )
        }
    }

    fun heatmap(
        habit: HabitEntity,
        todayLogicalDate: LocalDate,
        logs: Iterable<HabitLogEntity>,
        weekCount: Int = 16
    ): List<HeatmapCell> {
        require(weekCount > 0) { "weekCount must be greater than zero" }
        val logList = logs.toList()
        val logsByDate = logList.associateBy { it.logicalDate }
        val firstMonday = todayLogicalDate.with(DayOfWeek.MONDAY)
            .minusWeeks((weekCount - 1).toLong())
        return (0 until weekCount * 7).map { offset ->
            val date = firstMonday.plusDays(offset.toLong())
            val evaluation = evaluate(habit, date, todayLogicalDate, logsByDate)
            val value = logsByDate[date]?.currentValue ?: 0.0
            val intensity = when (evaluation) {
                DayEvaluation.COMPLETED, DayEvaluation.SHIELD_ACTIVE -> 1f
                DayEvaluation.PARTIAL -> (value / habit.targetValue).toFloat().coerceIn(0f, 1f)
                else -> 0f
            }
            HeatmapCell(date, evaluation, intensity)
        }
    }

    fun evaluate(
        habit: HabitEntity,
        date: LocalDate,
        todayLogicalDate: LocalDate,
        logs: Iterable<HabitLogEntity>
    ): DayEvaluation = evaluate(habit, date, todayLogicalDate, logs.associateBy { it.logicalDate })

    private fun evaluate(
        habit: HabitEntity,
        date: LocalDate,
        todayLogicalDate: LocalDate,
        logsByDate: Map<LocalDate, HabitLogEntity>
    ): DayEvaluation {
        if (date.isBefore(habit.createdDate)) return DayEvaluation.NOT_APPLICABLE
        if (date.isAfter(todayLogicalDate)) return DayEvaluation.NOT_DUE
        val value = logsByDate[date]?.currentValue ?: 0.0

        if (habit.type == HabitType.ABSTINENCE) {
            return when {
                value > 0.0 -> DayEvaluation.RELAPSED
                date == todayLogicalDate -> DayEvaluation.SHIELD_ACTIVE
                else -> DayEvaluation.COMPLETED
            }
        }
        if (habit.frequencyType == FrequencyType.TIMES_PER_WEEK) {
            return if (value >= habit.targetValue) {
                DayEvaluation.COMPLETED
            } else if (date == todayLogicalDate) {
                DayEvaluation.DUE_TODAY
            } else {
                DayEvaluation.NOT_DUE
            }
        }
        if (habit.frequencyType == FrequencyType.EVERY_N_DAYS && value >= habit.targetValue) {
            return DayEvaluation.COMPLETED
        }

        val due = when (habit.frequencyType) {
            FrequencyType.DAILY, FrequencyType.TIMES_PER_WEEK -> true
            FrequencyType.SPECIFIC_DAYS -> {
                val mask = requireNotNull(habit.daysOfWeekMask) {
                    "daysOfWeekMask is required for SPECIFIC_DAYS habits"
                }
                require(mask in 1..127) { "daysOfWeekMask must be between 1 and 127" }
                mask and (1 shl (date.dayOfWeek.value - 1)) != 0
            }
            FrequencyType.EVERY_N_DAYS -> {
                val interval = requireNotNull(habit.intervalDays) {
                    "intervalDays is required for EVERY_N_DAYS habits"
                }
                require(interval > 0) { "intervalDays must be greater than zero" }
                val lastCompletion = logsByDate.values
                    .asSequence()
                    .filter { it.logicalDate.isBefore(date) && it.currentValue >= habit.targetValue }
                    .maxOfOrNull { it.logicalDate }
                    ?: habit.createdDate
                ChronoUnit.DAYS.between(lastCompletion, date) >= interval
            }
        }
        if (!due) return DayEvaluation.NOT_DUE
        if (value >= habit.targetValue) return DayEvaluation.COMPLETED
        if (date == todayLogicalDate) {
            if (habit.type == HabitType.QUANTIFIABLE && value > 0.0) return DayEvaluation.PARTIAL
            return DayEvaluation.DUE_TODAY
        }
        return DayEvaluation.FAILED
    }

    fun streak(
        habit: HabitEntity,
        todayLogicalDate: LocalDate,
        logs: Iterable<HabitLogEntity>
    ): HabitStreak {
        if (habit.createdDate.isAfter(todayLogicalDate)) return HabitStreak(0, 0)
        val logList = logs.toList()
        val logsByDate = logList.associateBy { it.logicalDate }
        if (habit.type == HabitType.ABSTINENCE) {
            val relapseDates = logList.asSequence()
                .filter { it.currentValue > 0.0 && !it.logicalDate.isAfter(todayLogicalDate) }
                .map { it.logicalDate }
                .toSet()
            val lastRelapse = relapseDates.maxOrNull()
            val current = if (lastRelapse == todayLogicalDate) 0 else {
                ChronoUnit.DAYS.between(lastRelapse?.plusDays(1) ?: habit.createdDate, todayLogicalDate)
                    .toInt() + 1
            }
            var best = 0
            var run = 0
            var date = habit.createdDate
            while (!date.isAfter(todayLogicalDate)) {
                if (date in relapseDates) {
                    run = 0
                } else {
                    run++
                    best = maxOf(best, run)
                }
                date = date.plusDays(1)
            }
            return HabitStreak(current.coerceAtLeast(0), best)
        }

        if (habit.frequencyType == FrequencyType.TIMES_PER_WEEK) {
            return weeklyStreak(habit, todayLogicalDate, logList)
        }

        var current = 0
        var best = 0
        var date = habit.createdDate
        while (!date.isAfter(todayLogicalDate)) {
            when (evaluate(habit, date, todayLogicalDate, logsByDate)) {
                DayEvaluation.COMPLETED -> {
                    current++
                    best = maxOf(best, current)
                }
                DayEvaluation.FAILED, DayEvaluation.RELAPSED -> current = 0
                DayEvaluation.PARTIAL,
                DayEvaluation.DUE_TODAY,
                DayEvaluation.SHIELD_ACTIVE,
                DayEvaluation.NOT_DUE,
                DayEvaluation.NOT_APPLICABLE -> Unit
            }
            date = date.plusDays(1)
        }
        return HabitStreak(current, best)
    }

    fun frequencyLabel(habit: HabitEntity): String = when (habit.frequencyType) {
        FrequencyType.DAILY -> "Todos los días"
        FrequencyType.TIMES_PER_WEEK -> "${requireNotNull(habit.timesPerWeek)}x por semana"
        FrequencyType.SPECIFIC_DAYS -> {
            val mask = requireNotNull(habit.daysOfWeekMask)
            require(mask in 1..127) { "daysOfWeekMask must be between 1 and 127" }
            DAY_LABELS.filterIndexed { index, _ -> mask and (1 shl index) != 0 }
                .joinToString(", ")
        }
        FrequencyType.EVERY_N_DAYS -> "Cada ${requireNotNull(habit.intervalDays)} días"
    }

    private fun weeklyStreak(
        habit: HabitEntity,
        today: LocalDate,
        logs: List<HabitLogEntity>
    ): HabitStreak {
        val target = requireNotNull(habit.timesPerWeek) {
            "timesPerWeek is required for TIMES_PER_WEEK habits"
        }
        require(target in 1..7) { "timesPerWeek must be between 1 and 7" }
        val completedDates = logs.asSequence()
            .filter { it.currentValue >= habit.targetValue }
            .map { it.logicalDate }
            .toSet()
        var weekStart = habit.createdDate.with(DayOfWeek.MONDAY)
        var current = 0
        var best = 0
        while (!weekStart.isAfter(today)) {
            val weekEnd = weekStart.plusDays(6)
            val count = (0..6).asSequence()
                .map { weekStart.plusDays(it.toLong()) }
                .filter { !it.isBefore(habit.createdDate) && !it.isAfter(today) }
                .count { it in completedDates }
            if (weekEnd.isBefore(today)) {
                if (count >= target) {
                    current++
                    best = maxOf(best, current)
                } else {
                    current = 0
                }
            } else if (count >= target) {
                current++
                best = maxOf(best, current)
            }
            weekStart = weekStart.plusWeeks(1)
        }
        return HabitStreak(current, best)
    }

    private companion object {
        val DAY_LABELS = listOf("Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom")
    }
}
