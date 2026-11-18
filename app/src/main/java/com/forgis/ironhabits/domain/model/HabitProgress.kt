package com.forgis.ironhabits.domain.model

import com.forgis.ironhabits.data.local.entity.HabitEntity
import com.forgis.ironhabits.data.local.entity.LifestyleEntity
import java.time.LocalDate

data class HabitStreak(
    val current: Int,
    val best: Int
)

data class HabitWithStats(
    val habit: HabitEntity,
    val todayValue: Double,
    val todayEvaluation: DayEvaluation,
    val currentStreak: Int,
    val bestStreak: Int
)

data class WeeklyDayCell(
    val date: LocalDate,
    val evaluation: DayEvaluation,
    val currentValue: Double,
    val isToday: Boolean
)

data class HeatmapCell(
    val date: LocalDate,
    val evaluation: DayEvaluation,
    val intensity: Float
)

data class LifestyleWithTodayCount(
    val lifestyle: LifestyleEntity,
    val todayCount: Int
)

enum class DayEvaluation {
    COMPLETED,
    PARTIAL,
    DUE_TODAY,
    FAILED,
    RELAPSED,
    SHIELD_ACTIVE,
    NOT_DUE,
    NOT_APPLICABLE
}
