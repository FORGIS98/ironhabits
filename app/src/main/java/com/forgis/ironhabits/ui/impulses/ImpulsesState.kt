package com.forgis.ironhabits.ui.impulses

import com.forgis.ironhabits.domain.impulse.DailyImpulseCount
import com.forgis.ironhabits.domain.impulse.ImpulseDaySnapshot
import com.forgis.ironhabits.domain.impulse.ImpulseHabit
import com.forgis.ironhabits.domain.impulse.ImpulsePolarity
import com.forgis.ironhabits.domain.impulse.ImpulseScoreEngine
import com.forgis.ironhabits.domain.impulse.ImpulseScoreLevel
import com.forgis.ironhabits.domain.impulse.ImpulseTap
import java.time.LocalDate

data class ImpulseCardUi(
    val id: Long,
    val name: String,
    val polarity: ImpulsePolarity,
    val today: DailyImpulseCount,
    val week: DailyImpulseCount,
    /** Live score including today's taps. */
    val score: Double,
) {
    val level: ImpulseScoreLevel get() = ImpulseScoreLevel.of(score)
    val positiveEnabled: Boolean get() = polarity != ImpulsePolarity.NEGATIVE_ONLY
    val negativeEnabled: Boolean get() = polarity != ImpulsePolarity.POSITIVE_ONLY
}

data class ImpulsesUiState(
    val loading: Boolean = true,
    val items: List<ImpulseCardUi> = emptyList(),
)

internal object ImpulsesStateBuilder {

    /**
     * @param counts habitId → date → counts for the last 7 logical days (today included).
     * @param latestSnapshots last closed-day score per habit; the live score builds on it.
     * @param todayTaps today's taps per habit, in the order they happened.
     */
    fun build(
        today: LocalDate,
        habits: List<ImpulseHabit>,
        counts: Map<Long, Map<LocalDate, DailyImpulseCount>>,
        latestSnapshots: Map<Long, ImpulseDaySnapshot>,
        todayTaps: Map<Long, List<ImpulseTap>>,
    ): ImpulsesUiState = ImpulsesUiState(
        loading = false,
        items = habits.map { habit ->
            val perDay = counts[habit.id].orEmpty()
            val todayCount = perDay[today] ?: DailyImpulseCount.EMPTY
            val weekStart = today.minusDays(6)
            val week = perDay.filterKeys { it in weekStart..today }.values
                .fold(DailyImpulseCount.EMPTY) { acc, c -> DailyImpulseCount(acc.positive + c.positive, acc.negative + c.negative) }
            ImpulseCardUi(
                id = habit.id,
                name = habit.name,
                polarity = habit.polarity,
                today = todayCount,
                week = week,
                score = ImpulseScoreEngine.currentScore(habit, today, latestSnapshots[habit.id], todayTaps[habit.id].orEmpty()),
            )
        },
    )
}
