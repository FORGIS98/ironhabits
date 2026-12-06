package com.forgis.ironhabits.ui.analytics

import androidx.annotation.StringRes
import com.forgis.ironhabits.R
import com.forgis.ironhabits.domain.impulse.ImpulseDaySnapshot
import com.forgis.ironhabits.domain.impulse.ImpulseHabit
import com.forgis.ironhabits.domain.impulse.ImpulseScoreEngine
import com.forgis.ironhabits.domain.impulse.ImpulseScoreLevel
import com.forgis.ironhabits.domain.impulse.ImpulseTap
import java.time.LocalDate

enum class TrendRange(val days: Long?, @StringRes val label: Int) {
    WEEK(7, R.string.analytics_range_7d),
    MONTH(30, R.string.analytics_range_30d),
    QUARTER(90, R.string.analytics_range_90d),
    ALL(null, R.string.analytics_range_all),
}

data class ScorePoint(val date: LocalDate, val score: Double)

data class TrendStats(
    val current: Double,
    /** Current minus the first point of the range. */
    val change: Double,
    /** Share of days in the range at green or better. */
    val positiveShare: Double,
)

data class HabitOption(val id: Long, val name: String)

data class ImpulseTrendUiState(
    val loading: Boolean = true,
    val habits: List<HabitOption> = emptyList(),
    val selectedId: Long? = null,
    val range: TrendRange = TrendRange.MONTH,
    val points: List<ScorePoint> = emptyList(),
    val stats: TrendStats? = null,
)

internal object ImpulseTrendBuilder {

    fun rangeStart(range: TrendRange, today: LocalDate, createdOn: LocalDate): LocalDate {
        val start = range.days?.let { today.minusDays(it - 1) } ?: createdOn
        return maxOf(start, createdOn).coerceAtMost(today)
    }

    /** Closed-day snapshots in `[from, today)` plus today's live preview as the last point. */
    fun points(
        habit: ImpulseHabit,
        snapshots: List<ImpulseDaySnapshot>,
        from: LocalDate,
        today: LocalDate,
        todayTaps: List<ImpulseTap>,
    ): List<ScorePoint> {
        val closed = snapshots.filter { it.date >= from && it.date < today }.sortedBy { it.date }
        val lastClosed = closed.lastOrNull() ?: snapshots.filter { it.date < today }.maxByOrNull { it.date }
        val live = ImpulseScoreEngine.currentScore(habit, today, lastClosed, todayTaps)
        return closed.map { ScorePoint(it.date, it.score) } + ScorePoint(today, live)
    }

    fun stats(points: List<ScorePoint>): TrendStats? {
        if (points.isEmpty()) return null
        return TrendStats(
            current = points.last().score,
            change = points.last().score - points.first().score,
            positiveShare = points.count { ImpulseScoreLevel.of(it.score) >= ImpulseScoreLevel.GREEN }.toDouble() / points.size,
        )
    }
}
