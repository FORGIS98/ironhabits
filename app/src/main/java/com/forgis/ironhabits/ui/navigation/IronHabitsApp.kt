package com.forgis.ironhabits.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.forgis.ironhabits.ui.analytics.AnalyticsScreen
import com.forgis.ironhabits.ui.components.IronBottomBar
import com.forgis.ironhabits.ui.components.IronTopBar
import com.forgis.ironhabits.ui.counters.CounterDetailScreen
import com.forgis.ironhabits.ui.counters.CounterEditorScreen
import com.forgis.ironhabits.ui.counters.CountersScreen
import com.forgis.ironhabits.ui.haptics.HapticEvent
import com.forgis.ironhabits.ui.haptics.LocalHaptics
import com.forgis.ironhabits.ui.grace.GraceDaysScreen
import com.forgis.ironhabits.ui.impulses.ImpulseEditorScreen
import com.forgis.ironhabits.ui.report.AiReportScreen
import com.forgis.ironhabits.ui.impulses.ImpulsesScreen
import com.forgis.ironhabits.ui.routines.RoutineEditorScreen
import com.forgis.ironhabits.ui.routines.RoutineTimerScreen
import com.forgis.ironhabits.ui.routines.RoutinesScreen
import com.forgis.ironhabits.ui.settings.SettingsScreen

private const val FADE_MS = 180

/** Root composable: shared top bar + bottom bar for the four tabs; editors and details are full screen. */
@Composable
fun IronHabitsApp(navController: NavHostController = rememberNavController()) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination
    // Before the graph is attached the start tab is implied, avoiding a frame without bars.
    val currentTab = if (destination == null) TopLevelDestination.IMPULSES else destination.topLevel()
    val haptics = LocalHaptics.current

    Scaffold(
        topBar = {
            currentTab?.let { tab ->
                IronTopBar(
                    title = tab.label,
                    addLabel = tab.addLabel,
                    onAdd = { navController.navigateToCreate(tab) },
                    onSettings = { navController.navigate(SettingsRoute) { launchSingleTop = true } },
                )
            }
        },
        bottomBar = {
            currentTab?.let { tab ->
                IronBottomBar(
                    selected = tab,
                    onSelect = { target ->
                        if (target != tab) haptics.perform(HapticEvent.SELECTION)
                        navController.navigateToTab(target)
                    },
                )
            }
        },
        // Full-screen destinations (Settings) manage their own insets.
        contentWindowInsets = if (currentTab != null) ScaffoldDefaults.contentWindowInsets else WindowInsets(0),
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = ImpulsesRoute,
            modifier = Modifier.padding(padding),
            enterTransition = { fadeIn(tween(FADE_MS)) },
            exitTransition = { fadeOut(tween(FADE_MS)) },
        ) {
            val back: () -> Unit = { navController.popBackStack() }

            composable<ImpulsesRoute> {
                ImpulsesScreen(onEdit = { navController.navigate(ImpulseEditorRoute(it)) })
            }
            composable<RoutinesRoute> {
                RoutinesScreen(
                    onEdit = { navController.navigate(RoutineEditorRoute(it)) },
                    onStartTimer = { navController.navigate(RoutineTimerRoute(it)) },
                )
            }
            composable<CountersRoute> {
                CountersScreen(onOpen = { navController.navigate(CounterDetailRoute(it)) })
            }
            composable<AnalyticsRoute> { AnalyticsScreen() }

            composable<SettingsRoute>(enterTransition = { slideIn() }, popExitTransition = { slideOut() }) {
                SettingsScreen(
                    onBack = back,
                    onOpenGraceDays = { navController.navigate(GraceDaysRoute) { launchSingleTop = true } },
                    onOpenReport = { navController.navigate(AiReportRoute) { launchSingleTop = true } },
                )
            }
            composable<GraceDaysRoute>(enterTransition = { slideIn() }, popExitTransition = { slideOut() }) {
                GraceDaysScreen(onBack = back)
            }
            composable<AiReportRoute>(enterTransition = { slideIn() }, popExitTransition = { slideOut() }) {
                AiReportScreen(onBack = back)
            }
            composable<ImpulseEditorRoute>(enterTransition = { riseIn() }, popExitTransition = { sinkOut() }) {
                ImpulseEditorScreen(onDone = back)
            }
            composable<RoutineEditorRoute>(enterTransition = { riseIn() }, popExitTransition = { sinkOut() }) {
                RoutineEditorScreen(onDone = back)
            }
            composable<RoutineTimerRoute>(enterTransition = { riseIn() }, popExitTransition = { sinkOut() }) {
                RoutineTimerScreen(onDone = back)
            }
            composable<CounterEditorRoute>(enterTransition = { riseIn() }, popExitTransition = { sinkOut() }) {
                CounterEditorScreen(onDone = back)
            }
            composable<CounterDetailRoute>(enterTransition = { slideIn() }, popExitTransition = { slideOut() }) {
                CounterDetailScreen(onBack = back, onEdit = { navController.navigate(CounterEditorRoute(it)) })
            }
        }
    }
}

private fun slideIn() = slideInHorizontally(tween(260)) { it / 3 } + fadeIn(tween(260))
private fun slideOut() = slideOutHorizontally(tween(220)) { it / 3 } + fadeOut(tween(220))
private fun riseIn() = slideInVertically(tween(280)) { it / 8 } + fadeIn(tween(220))
private fun sinkOut() = slideOutVertically(tween(220)) { it / 8 } + fadeOut(tween(180))

private fun NavHostController.navigateToCreate(tab: TopLevelDestination) {
    when (tab) {
        TopLevelDestination.IMPULSES -> navigate(ImpulseEditorRoute())
        TopLevelDestination.ROUTINES -> navigate(RoutineEditorRoute())
        TopLevelDestination.COUNTERS -> navigate(CounterEditorRoute())
        TopLevelDestination.ANALYTICS -> Unit
    }
}

private fun NavDestination.topLevel(): TopLevelDestination? =
    TopLevelDestination.entries.firstOrNull { tab -> hierarchy.any { it.hasRoute(tab.route::class) } }

/** Standard bottom-navigation semantics: one back stack per tab, state saved and restored. */
private fun NavHostController.navigateToTab(tab: TopLevelDestination) {
    navigate(tab.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
