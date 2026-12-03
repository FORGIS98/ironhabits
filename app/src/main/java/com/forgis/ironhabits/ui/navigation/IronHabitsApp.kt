package com.forgis.ironhabits.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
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
import com.forgis.ironhabits.ui.counters.CountersScreen
import com.forgis.ironhabits.ui.haptics.HapticEvent
import com.forgis.ironhabits.ui.haptics.LocalHaptics
import com.forgis.ironhabits.ui.impulses.ImpulsesScreen
import com.forgis.ironhabits.ui.routines.RoutinesScreen
import com.forgis.ironhabits.ui.settings.SettingsScreen

private const val FADE_MS = 180

/**
 * Root composable: shared top bar + bottom bar for the four tabs, full-screen Settings.
 *
 * @param onAdd invoked by the top-bar `+` of the current tab; `null` hides the action.
 * Creation flows are attached in Phase 3.
 */
@Composable
fun IronHabitsApp(
    navController: NavHostController = rememberNavController(),
    onAdd: ((TopLevelDestination) -> Unit)? = null,
) {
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
                    addLabel = tab.addLabel.takeIf { onAdd != null },
                    onAdd = { onAdd?.invoke(tab) },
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
            composable<ImpulsesRoute> { ImpulsesScreen() }
            composable<RoutinesRoute> { RoutinesScreen() }
            composable<CountersRoute> { CountersScreen() }
            composable<AnalyticsRoute> { AnalyticsScreen() }
            composable<SettingsRoute>(
                enterTransition = { slideInHorizontally(tween(260)) { it / 3 } + fadeIn(tween(260)) },
                popExitTransition = { slideOutHorizontally(tween(220)) { it / 3 } + fadeOut(tween(220)) },
            ) {
                SettingsScreen(onBack = { navController.popBackStack() })
            }
        }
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
