package com.forgis.ironhabits.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.forgis.ironhabits.ui.screens.detail.HabitDetailScreen
import com.forgis.ironhabits.ui.screens.editor.HabitEditorScreen
import com.forgis.ironhabits.ui.screens.home.HomeScreen
import com.forgis.ironhabits.ui.screens.lifestyle.LifestyleScreen
import com.forgis.ironhabits.ui.screens.reminders.RemindersScreen
import com.forgis.ironhabits.ui.screens.settings.SettingsScreen
import com.forgis.ironhabits.ui.viewmodel.HabitViewModel

private data class AppDestination(
    val route: String,
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)

private val destinations = listOf(
    AppDestination("habits", "Hábitos", Icons.Default.CheckCircle),
    AppDestination("reminders", "Recordatorios", Icons.Default.Alarm),
    AppDestination("lifestyle", "Estilo de Vida", Icons.Default.Favorite),
    AppDestination("settings", "Ajustes", Icons.Default.Settings)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IronHabitsApp(viewModel: HabitViewModel = hiltViewModel()) {
    val navController = rememberNavController()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val message by viewModel.message.collectAsStateWithLifecycle()
    val entry by navController.currentBackStackEntryAsState()
    val route = entry?.destination?.route ?: "habits"
    val selectedDestination = when {
        route.startsWith("detail") || route.startsWith("editor") -> "habits"
        else -> route
    }
    LaunchedEffect(message) {
        message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    Scaffold(
        topBar = {
            if (route.startsWith("detail") || route.startsWith("editor")) {
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            when {
                                route.startsWith("detail") -> "Detalle del hábito"
                                route.startsWith("editor") -> "Hábito"
                                else -> ""
                            }
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = { navController.popBackStack() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                        }
                    }
                )
            }
        },
        bottomBar = {
            NavigationBar {
                destinations.forEach { destination ->
                    NavigationBarItem(
                        selected = selectedDestination == destination.route,
                        onClick = {
                            navController.navigate(destination.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(destination.icon, contentDescription = destination.label) },
                        label = { Text(destination.label) }
                    )
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "habits",
            modifier = Modifier.padding(innerPadding)
        ) {
            composable("habits") {
                HomeScreen(
                    state = state,
                    evaluator = viewModel.progressEvaluator,
                    onAddHabit = { navController.navigate("editor/0") },
                    onOpenDetail = { navController.navigate("detail/${it.id}") },
                    onIncrement = viewModel::incrementHabit,
                    onRelapse = viewModel::recordRelapse,
                    onSaveNote = viewModel::saveNote
                )
            }
            composable("reminders") {
                RemindersScreen(
                    state = state,
                    onSave = { reminder, title, note, hour, minute, oneTime, date, days, habitId, done ->
                        viewModel.saveReminder(
                            reminder, title, note, hour, minute, oneTime, date, days, habitId, done
                        )
                    },
                    onToggle = viewModel::setReminderEnabled,
                    onDelete = viewModel::deleteReminder
                )
            }
            composable("lifestyle") {
                LifestyleScreen(
                    state = state,
                    onSave = { lifestyle, name, icon, done ->
                        viewModel.saveLifestyle(lifestyle, name, icon, done)
                    },
                    onCountChange = viewModel::changeLifestyleCount,
                    onDelete = viewModel::deleteLifestyle
                )
            }
            composable("settings") {
                SettingsScreen(
                    state = state,
                    viewModel = viewModel,
                    snackbarHostState = snackbarHostState
                )
            }
            composable(
                route = "detail/{habitId}",
                arguments = listOf(navArgument("habitId") { type = NavType.LongType })
            ) { backStack ->
                HabitDetailScreen(
                    habitId = backStack.arguments?.getLong("habitId") ?: 0L,
                    state = state,
                    evaluator = viewModel.progressEvaluator,
                    onEdit = { navController.navigate("editor/${it.id}") }
                )
            }
            composable(
                route = "editor/{habitId}",
                arguments = listOf(navArgument("habitId") { type = NavType.LongType })
            ) { backStack ->
                HabitEditorScreen(
                    habitId = backStack.arguments?.getLong("habitId") ?: 0L,
                    state = state,
                    viewModel = viewModel,
                    onDone = { navController.popBackStack() }
                )
            }
        }
    }
}
