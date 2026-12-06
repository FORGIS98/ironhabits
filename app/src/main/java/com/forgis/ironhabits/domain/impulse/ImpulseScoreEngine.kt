package com.forgis.ironhabits.domain.impulse

import java.time.LocalDate
import kotlin.math.pow

/**
 * Score engine for impulse habits.
 *
 * The score starts at [INITIAL_SCORE] and is kept in `[MIN_SCORE, MAX_SCORE]`. Every step moves it
 * by `Δv = STEP_BASE^score`, so steps are large when the score is low (≈3.36 at the floor) and
 * small when it is high (≈0.58 at the ceiling):
 *
 * - explicit `+` tap: `min(MAX, s + Δv)`; explicit `-` tap: `max(MIN, s - Δv)`;
 * - closing an idle day applies the same formula as an implicit step against the habit's only
 *   button: positive-only habits step down on days without a `+`, negative-only habits step up on
 *   days without a `-`. Bidirectional habits only move on explicit taps.
 *
 * Taps of a day are applied in the order they happened (the formula is not linear, so order
 * matters) and the implicit step, if any, is applied when the day closes.
 *
 * The engine is pure and stateless. Scores are always recomputed from the stored taps rather than
 * stepped backwards, so undoing a tap restores the exact previous value with no numeric drift.
 */
object ImpulseScoreEngine {

    const val MIN_SCORE = -47.27
    const val MAX_SCORE = 21.27
    const val INITIAL_SCORE = 0.0
    const val STEP_BASE = 0.9747

    /** Magnitude of a step taken from [score]. */
    fun stepSize(score: Double): Double = STEP_BASE.pow(score)

    fun step(score: Double, direction: ImpulseDirection): Double = when (direction) {
        ImpulseDirection.POSITIVE -> minOf(MAX_SCORE, score + stepSize(score))
        ImpulseDirection.NEGATIVE -> maxOf(MIN_SCORE, score - stepSize(score))
    }

    fun applyTaps(score: Double, taps: List<ImpulseTap>): Double =
        taps.fold(score) { s, tap -> step(s, tap.direction) }

    /**
     * Implicit step applied when a day closes with [count] taps, or `null` if the day was active
     * for this [polarity] (or the habit is bidirectional).
     */
    fun idleStep(polarity: ImpulsePolarity, count: DailyImpulseCount): ImpulseDirection? = when (polarity) {
        ImpulsePolarity.BIDIRECTIONAL -> null
        ImpulsePolarity.POSITIVE_ONLY -> ImpulseDirection.NEGATIVE.takeIf { count.positive == 0 }
        ImpulsePolarity.NEGATIVE_ONLY -> ImpulseDirection.POSITIVE.takeIf { count.negative == 0 }
    }

    /**
     * Score at the end of a logical day that started at [start].
     *
     * @param skipIdleStep `true` on grace days and fresh-start days (creation or manual reset): the
     * day's taps still count, but no implicit step is applied when it closes.
     */
    fun closeDay(
        start: Double,
        taps: List<ImpulseTap>,
        polarity: ImpulsePolarity,
        skipIdleStep: Boolean,
    ): Double {
        val afterTaps = applyTaps(start, taps)
        if (skipIdleStep) return afterTaps
        val implicit = idleStep(polarity, DailyImpulseCount.of(taps)) ?: return afterTaps
        return step(afterTaps, implicit)
    }

    /** First day whose score is computed from scratch: the last manual reset, or creation. */
    fun scoringStart(habit: ImpulseHabit): LocalDate = habit.scoreResetOn ?: habit.createdOn

    /** `true` on days that start again from [INITIAL_SCORE] with no implicit step on close. */
    fun isFreshStart(habit: ImpulseHabit, day: LocalDate): Boolean =
        day == habit.createdOn || day == habit.scoreResetOn

    /** Taps of [day] that count toward the score: on the reset day, only those after the reset. */
    fun scoredTaps(habit: ImpulseHabit, day: LocalDate, taps: List<ImpulseTap>): List<ImpulseTap> {
        val resetAt = habit.scoreResetAt
        return if (resetAt != null && day == habit.scoreResetOn) taps.filter { it.timestamp > resetAt } else taps
    }

    /**
     * Live score on the still-open [today]: the last closed day plus today's taps. An idle open day
     * gets no implicit step yet, that only happens once it closes.
     *
     * @param lastClosed latest snapshot of the habit; ignored unless it is from before today and
     * not older than the last manual reset.
     */
    fun currentScore(
        habit: ImpulseHabit,
        today: LocalDate,
        lastClosed: ImpulseDaySnapshot?,
        todayTaps: List<ImpulseTap>,
    ): Double {
        val seed = lastClosed
            ?.takeIf { !isFreshStart(habit, today) && it.date < today && it.date >= scoringStart(habit) }
            ?.score
            ?: INITIAL_SCORE
        return applyTaps(seed, scoredTaps(habit, today, todayTaps))
    }

    /**
     * Recomputes snapshots for every logical day in `[from, toInclusive]`, chaining from
     * [initialScore] (the score at the end of `from - 1`). Fresh-start days ignore the chain.
     *
     * Used both by the daily rollover (range = missing closed days) and to rebuild history after a
     * retroactive change (grace days, polarity).
     */
    fun replay(
        habit: ImpulseHabit,
        from: LocalDate,
        toInclusive: LocalDate,
        initialScore: Double,
        taps: Map<LocalDate, List<ImpulseTap>>,
        graceDays: Set<LocalDate>,
    ): List<ImpulseDaySnapshot> {
        if (from > toInclusive) return emptyList()
        val result = ArrayList<ImpulseDaySnapshot>()
        var score = initialScore
        var day = from
        while (day <= toInclusive) {
            val fresh = isFreshStart(habit, day)
            val dayTaps = scoredTaps(habit, day, taps[day].orEmpty())
            score = closeDay(
                start = if (fresh) INITIAL_SCORE else score,
                taps = dayTaps,
                polarity = habit.polarity,
                skipIdleStep = fresh || day in graceDays,
            )
            val count = DailyImpulseCount.of(dayTaps)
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
