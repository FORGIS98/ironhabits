package com.forgis.ironhabits.domain.impulse

import java.time.Instant
import java.time.LocalDate

/** Which buttons an impulse habit exposes and how idle days are interpreted. */
enum class ImpulsePolarity {
    /** `+` and `-`. Idle days leave the score untouched. */
    BIDIRECTIONAL,

    /** Only `+`. Every closed day without a `+` is an implicit `-` step (drifts toward red). */
    POSITIVE_ONLY,

    /** Only `-`. Every closed day without a `-` (a clean day) is an implicit `+` step (drifts toward blue). */
    NEGATIVE_ONLY,
}

enum class ImpulseDirection { POSITIVE, NEGATIVE }

/** One explicit tap, in the order it happened. The score engine replays these in sequence. */
data class ImpulseTap(val direction: ImpulseDirection, val timestamp: Instant)

/** Aggregated taps for one logical day. */
data class DailyImpulseCount(val positive: Int = 0, val negative: Int = 0) {
    init {
        require(positive >= 0 && negative >= 0) { "Counts cannot be negative" }
    }

    val hasActivity: Boolean get() = positive > 0 || negative > 0

    companion object {
        val EMPTY = DailyImpulseCount()

        fun of(taps: List<ImpulseTap>) = DailyImpulseCount(
            positive = taps.count { it.direction == ImpulseDirection.POSITIVE },
            negative = taps.count { it.direction == ImpulseDirection.NEGATIVE },
        )
    }
}

/** Closed-day result, persisted 1:1 as `impulse_daily_snapshots`. Counts are the taps that scored. */
data class ImpulseDaySnapshot(
    val date: LocalDate,
    val positive: Int,
    val negative: Int,
    val score: Double,
)

/**
 * Seven contiguous colour bands over the score range, worst to best. [of] is the only source of
 * truth for the boundaries: `-1.0` is [ORANGE] and `+1.0` is [GREEN], so the very first tap from
 * the neutral `0.0` always leaves [YELLOW].
 */
enum class ImpulseScoreLevel {
    DARK_RED, RED, ORANGE, YELLOW, GREEN, LIGHT_BLUE, BRIGHT_BLUE;

    companion object {
        fun of(score: Double): ImpulseScoreLevel = when {
            score < -20.0 -> DARK_RED
            score < -10.0 -> RED
            score <= -1.0 -> ORANGE
            score < 1.0 -> YELLOW
            score < 5.0 -> GREEN
            score < 10.0 -> LIGHT_BLUE
            else -> BRIGHT_BLUE
        }
    }
}
