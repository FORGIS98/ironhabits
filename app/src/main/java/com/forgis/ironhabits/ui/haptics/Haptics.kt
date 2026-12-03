package com.forgis.ironhabits.ui.haptics

import androidx.compose.runtime.staticCompositionLocalOf

/** Semantic haptic events. Each one has its own, distinguishable vibration signature. */
enum class HapticEvent {
    /** `+` on an impulse: a single crisp click. */
    POSITIVE,

    /** `-` on an impulse: a heavier, lower double thud. */
    NEGATIVE,

    /** Progress logged on a routine without completing it: a light tick. */
    PARTIAL_PROGRESS,

    /** A routine reached 100 % or the whole day got completed: a short rising flourish. */
    DAY_COMPLETED,

    /** Neutral UI feedback (tab switch, toggle). */
    SELECTION,
}

/** Centralised haptics. Composables obtain it through [LocalHaptics]. */
fun interface Haptics {
    fun perform(event: HapticEvent)

    companion object {
        /** No-op implementation for previews and tests. */
        val None = Haptics { }
    }
}

val LocalHaptics = staticCompositionLocalOf { Haptics.None }
