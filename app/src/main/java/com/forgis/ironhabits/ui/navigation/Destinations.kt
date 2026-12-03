package com.forgis.ironhabits.ui.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.forgis.ironhabits.R
import kotlinx.serialization.Serializable

@Serializable data object ImpulsesRoute
@Serializable data object RoutinesRoute
@Serializable data object CountersRoute
@Serializable data object AnalyticsRoute
@Serializable data object SettingsRoute
@Serializable data object GraceDaysRoute
@Serializable data object AiReportRoute

/** Full-screen create/edit. `habitId == NEW` creates a new habit. */
@Serializable data class ImpulseEditorRoute(val habitId: Long = NEW) {
    companion object { const val NEW = 0L }
}

@Serializable data class RoutineEditorRoute(val routineId: Long = NEW) {
    companion object { const val NEW = 0L }
}

@Serializable data class RoutineTimerRoute(val routineId: Long)

@Serializable data class CounterEditorRoute(val counterId: Long = NEW) {
    companion object { const val NEW = 0L }
}

@Serializable data class CounterDetailRoute(val counterId: Long)

/** The four bottom-bar tabs. [addLabel] is non-null for tabs whose top bar offers a `+` action. */
enum class TopLevelDestination(
    val route: Any,
    @StringRes val label: Int,
    @DrawableRes val icon: Int,
    @StringRes val addLabel: Int?,
) {
    IMPULSES(ImpulsesRoute, R.string.tab_impulses, R.drawable.ic_bolt, R.string.action_add_impulse),
    ROUTINES(RoutinesRoute, R.string.tab_routines, R.drawable.ic_checklist, R.string.action_add_routine),
    COUNTERS(CountersRoute, R.string.tab_counters, R.drawable.ic_hourglass_empty, R.string.action_add_counter),
    ANALYTICS(AnalyticsRoute, R.string.tab_analytics, R.drawable.ic_monitoring, null),
}
