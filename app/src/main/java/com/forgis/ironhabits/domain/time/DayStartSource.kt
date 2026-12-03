package com.forgis.ironhabits.domain.time

import kotlinx.coroutines.flow.StateFlow
import java.time.LocalTime

/** Exposes the user-configured wall-clock time at which a new logical day begins. */
interface DayStartSource {
    val dayStart: StateFlow<LocalTime>
}
