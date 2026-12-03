package com.forgis.ironhabits.domain.impulse

import java.time.LocalDate

/** Which buttons an impulse habit exposes and how inactivity is interpreted. */
enum class ImpulsePolarity {
    /** `+` and `-`. Inactivity drifts toward neutral. */
    BIDIRECTIONAL,

    /** Only `+`. Inactivity is penalised (drifts toward red). */
    POSITIVE_ONLY,

    /** Only `-`. Inactivity (abstinence) is rewarded (drifts toward green). */
    NEGATIVE_ONLY,
}

enum class ImpulseDirection { POSITIVE, NEGATIVE }

/** Aggregated taps for one logical day. */
data class DailyImpulseCount(val positive: Int = 0, val negative: Int = 0) {
    init {
        require(positive >= 0 && negative >= 0) { "Counts cannot be negative" }
    }

    val hasActivity: Boolean get() = positive > 0 || negative > 0

    companion object {
        val EMPTY = DailyImpulseCount()
    }
}

/** Closed-day result, persisted 1:1 as `impulse_daily_snapshots`. */
data class ImpulseDaySnapshot(
    val date: LocalDate,
    val positive: Int,
    val negative: Int,
    val score: Double,
)
