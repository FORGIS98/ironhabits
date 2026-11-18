package com.forgis.ironhabits.domain.usecase

import com.forgis.ironhabits.data.local.entity.FrequencyType
import com.forgis.ironhabits.data.local.entity.HabitEntity
import com.forgis.ironhabits.data.local.entity.HabitLogEntity
import com.forgis.ironhabits.data.local.entity.HabitType
import com.forgis.ironhabits.domain.model.DayEvaluation
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class HabitProgressEvaluatorTest {
    private val evaluator = HabitProgressEvaluator()
    private val created = LocalDate.parse("2026-11-02")

    @Test
    fun quantifiableHabitDistinguishesPartialCompletionAndClosedFailure() {
        val habit = habit(type = HabitType.QUANTIFIABLE, target = 5.0)
        val date = created.plusDays(1)

        assertEquals(
            DayEvaluation.PARTIAL,
            evaluator.evaluate(habit, created.plusDays(2), created.plusDays(2), listOf(log(created.plusDays(2), 2.0)))
        )
        assertEquals(
            DayEvaluation.FAILED,
            evaluator.evaluate(habit, date, created.plusDays(2), emptyList())
        )
        assertEquals(
            DayEvaluation.FAILED,
            evaluator.evaluate(habit, date, created.plusDays(2), listOf(log(date, 2.0)))
        )
    }

    @Test
    fun specificDaysAreTransparentInStreaks() {
        val habit = habit(frequency = FrequencyType.SPECIFIC_DAYS, daysMask = 0b0000101)
        val logs = listOf(log(created, 1.0), log(created.plusDays(2), 1.0))

        assertEquals(
            DayEvaluation.NOT_DUE,
            evaluator.evaluate(habit, created.plusDays(1), created.plusDays(2), logs)
        )
        assertEquals(2, evaluator.streak(habit, created.plusDays(2), logs).current)
    }

    @Test
    fun abstinenceTodayShowsActiveShieldAndRelapseResetsCurrentStreak() {
        val habit = habit(type = HabitType.ABSTINENCE)
        val today = created.plusDays(3)

        assertEquals(DayEvaluation.SHIELD_ACTIVE, evaluator.evaluate(habit, today, today, emptyList()))
        assertEquals(
            0,
            evaluator.streak(habit, today, listOf(log(today, 1.0))).current
        )
    }

    @Test
    fun timesPerWeekStreakUsesNaturalMondayToSundayWeeks() {
        val habit = habit(frequency = FrequencyType.TIMES_PER_WEEK, timesPerWeek = 2)
        val logs = listOf(
            log(created, 1.0),
            log(created.plusDays(2), 1.0),
            log(created.plusDays(7), 1.0),
            log(created.plusDays(9), 1.0)
        )

        assertEquals(2, evaluator.streak(habit, created.plusDays(10), logs).current)
    }

    @Test
    fun rollingScheduleAllowsEarlyCompletionAndStartsTheNextRestWindowFromIt() {
        val habit = habit(frequency = FrequencyType.EVERY_N_DAYS, intervalDays = 3)
        val earlyDate = created.plusDays(1)
        val earlyLog = log(earlyDate, 1.0)

        assertEquals(
            DayEvaluation.NOT_DUE,
            evaluator.evaluate(habit, earlyDate, earlyDate, emptyList())
        )
        assertEquals(
            DayEvaluation.COMPLETED,
            evaluator.evaluate(habit, earlyDate, earlyDate, listOf(earlyLog))
        )
        assertEquals(
            DayEvaluation.NOT_DUE,
            evaluator.evaluate(habit, earlyDate.plusDays(2), earlyDate.plusDays(2), listOf(earlyLog))
        )
    }

    private fun habit(
        type: HabitType = HabitType.BOOLEAN,
        target: Double = 1.0,
        frequency: FrequencyType = FrequencyType.DAILY,
        daysMask: Int? = null,
        timesPerWeek: Int? = null,
        intervalDays: Int? = null
    ) = HabitEntity(
        name = "Test",
        iconName = "Check",
        accentColorHex = 0xFF4CAF50,
        type = type,
        targetValue = target,
        frequencyType = frequency,
        daysOfWeekMask = daysMask,
        timesPerWeek = timesPerWeek,
        intervalDays = intervalDays,
        createdDate = created
    )

    private fun log(date: LocalDate, value: Double) = HabitLogEntity(
        habitId = 1,
        logicalDate = date,
        currentValue = value,
        updatedAtUtc = 0
    )
}
