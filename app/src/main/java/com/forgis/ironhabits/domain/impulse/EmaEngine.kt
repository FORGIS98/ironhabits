package com.forgis.ironhabits.domain.impulse

import java.time.LocalDate
import kotlin.math.tanh

/**
 * Exponential-moving-average score engine for impulse habits.
 *
 * Score `S ∈ [-1, 1]`, starting at 0. Every closed logical day `d` produces a bounded signal
 * `X_d ∈ [-1, 1]` and the score is updated as `S_d = α·X_d + (1-α)·S_{d-1}`.
 *
 * - Activity:   `X_d = tanh(0.5 · (n⁺ - n⁻))`
 * - Inactivity: frozen on grace days and on the creation day; otherwise
 *   `0.0` (bidirectional), `-0.6` (positive-only) or `+0.6` (negative-only).
 *
 * The engine is pure and stateless: callers feed it counts and get scores back.
 */
object EmaEngine {

    const val ALPHA = 0.25
    const val SIGNAL_GAIN = 0.5
    const val INACTIVITY_MAGNITUDE = 0.6
    const val INITIAL_SCORE = 0.0

    fun activitySignal(count: DailyImpulseCount): Double =
        tanh(SIGNAL_GAIN * (count.positive - count.negative))

    fun inactivitySignal(polarity: ImpulsePolarity): Double = when (polarity) {
        ImpulsePolarity.BIDIRECTIONAL -> 0.0
        ImpulsePolarity.POSITIVE_ONLY -> -INACTIVITY_MAGNITUDE
        ImpulsePolarity.NEGATIVE_ONLY -> INACTIVITY_MAGNITUDE
    }

    fun update(previous: Double, signal: Double): Double =
        (ALPHA * signal + (1 - ALPHA) * previous).coerceIn(-1.0, 1.0)

    /**
     * Score after closing one logical day.
     *
     * @param isFrozenIfIdle `true` for grace days (and the creation day): an idle day keeps the
     * previous score. Activity on such a day is still applied normally.
     */
    fun closeDay(
        previous: Double,
        count: DailyImpulseCount,
        polarity: ImpulsePolarity,
        isFrozenIfIdle: Boolean,
    ): Double = when {
        count.hasActivity -> update(previous, activitySignal(count))
        isFrozenIfIdle -> previous
        else -> update(previous, inactivitySignal(polarity))
    }

    /**
     * Preview of the score for the still-open current day. An idle open day is not penalised
     * yet (the inactivity rule only applies once the day closes), so it shows [previous].
     */
    fun liveScore(previous: Double, today: DailyImpulseCount): Double =
        if (today.hasActivity) update(previous, activitySignal(today)) else previous

    /**
     * Recomputes snapshots for every logical day in `[from, toInclusive]`, chaining from
     * [initialScore] (the score of `from - 1`, or [INITIAL_SCORE] if `from` is the creation day).
     *
     * Used both by the daily rollover (range = missing closed days) and to rebuild history after a
     * retroactive edit.
     */
    fun replay(
        polarity: ImpulsePolarity,
        from: LocalDate,
        toInclusive: LocalDate,
        initialScore: Double,
        counts: Map<LocalDate, DailyImpulseCount>,
        graceDays: Set<LocalDate>,
        createdOn: LocalDate,
    ): List<ImpulseDaySnapshot> {
        if (from > toInclusive) return emptyList()
        val result = ArrayList<ImpulseDaySnapshot>()
        var score = initialScore
        var day = from
        while (day <= toInclusive) {
            val count = counts[day] ?: DailyImpulseCount.EMPTY
            score = closeDay(
                previous = score,
                count = count,
                polarity = polarity,
                isFrozenIfIdle = day in graceDays || day == createdOn,
            )
            result += ImpulseDaySnapshot(day, count.positive, count.negative, score)
            day = day.plusDays(1)
        }
        return result
    }

    /**
     * Closed days that still lack a snapshot: from the day after [lastSnapshotDate] (or
     * [createdOn] if none) up to yesterday. `null` when everything is up to date.
     */
    fun pendingRolloverRange(
        createdOn: LocalDate,
        lastSnapshotDate: LocalDate?,
        today: LocalDate,
    ): ClosedRange<LocalDate>? {
        val start = lastSnapshotDate?.plusDays(1) ?: createdOn
        val end = today.minusDays(1)
        return if (start <= end) start..end else null
    }
}
