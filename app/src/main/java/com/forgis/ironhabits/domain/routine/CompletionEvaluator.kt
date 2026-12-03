package com.forgis.ironhabits.domain.routine

/** Turns raw progress into a [DayStatus] using the 25 % / 100 % thresholds. */
object CompletionEvaluator {

    /** Progress strictly above this ratio counts as partial. */
    const val PARTIAL_THRESHOLD = 0.25

    /** Absorbs floating-point noise from accumulated timer seconds. */
    private const val EPSILON = 1e-9

    fun ratio(value: Double, target: Double): Double {
        require(target > 0.0) { "Target must be positive" }
        return (value / target).coerceAtLeast(0.0)
    }

    fun isCompleted(value: Double, target: Double): Boolean =
        ratio(value, target) >= 1.0 - EPSILON

    /**
     * @param isClosed `false` only for the current logical day; a required day with too little
     * progress is [DayStatus.PENDING] until it closes, then [DayStatus.FAILED].
     */
    fun status(
        requirement: DayRequirement,
        value: Double,
        target: Double,
        isClosed: Boolean,
    ): DayStatus {
        val r = ratio(value, target)
        val completed = r >= 1.0 - EPSILON
        return when {
            completed -> DayStatus.COMPLETED
            requirement != DayRequirement.REQUIRED -> DayStatus.NOT_APPLICABLE
            r > PARTIAL_THRESHOLD + EPSILON -> DayStatus.PARTIAL
            isClosed -> DayStatus.FAILED
            else -> DayStatus.PENDING
        }
    }
}
