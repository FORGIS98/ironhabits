package com.forgis.ironhabits.ui.screens.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.forgis.ironhabits.data.local.entity.FrequencyType
import com.forgis.ironhabits.data.local.entity.HabitEntity
import com.forgis.ironhabits.data.local.entity.HabitType
import com.forgis.ironhabits.domain.model.DayEvaluation
import com.forgis.ironhabits.domain.usecase.HabitProgressEvaluator
import com.forgis.ironhabits.ui.components.NoteBottomSheet
import com.forgis.ironhabits.ui.theme.HabitMuted
import com.forgis.ironhabits.ui.theme.HabitSurface
import com.forgis.ironhabits.ui.viewmodel.HabitUiState
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

private enum class HabitView(val label: String) {
    TODAY("Hoy"),
    WEEK("Semanal"),
    MONTH("Mensual")
}

private enum class HabitFilter(val label: String) {
    ALL("Todos"),
    PENDING("Pendientes hoy"),
    COMPLETED("Completados"),
    ABSTINENCE("Abstinencia"),
    QUANTIFIABLE("Cuantificables")
}

@Composable
fun HomeScreen(
    state: HabitUiState,
    evaluator: HabitProgressEvaluator,
    onAddHabit: () -> Unit,
    onOpenDetail: (HabitEntity) -> Unit,
    onIncrement: (Long, LocalDate) -> Unit,
    onRelapse: (Long) -> Unit,
    onSaveNote: (Long, LocalDate, String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedView by remember { mutableStateOf(HabitView.TODAY) }
    var selectedFilter by remember { mutableStateOf(HabitFilter.ALL) }
    var filterMenu by remember { mutableStateOf(false) }
    var noteHabit by remember { mutableStateOf<HabitEntity?>(null) }
    var relapseHabit by remember { mutableStateOf<HabitEntity?>(null) }
    val haptics = LocalHapticFeedback.current
    val visibleHabits = state.habits.filter { habit ->
        when (selectedFilter) {
            HabitFilter.ALL -> true
            HabitFilter.PENDING -> evaluator.evaluate(
                habit, state.today, state.today, state.habitLogs.filter { it.habitId == habit.id }
            ) in setOf(DayEvaluation.DUE_TODAY, DayEvaluation.PARTIAL)
            HabitFilter.COMPLETED -> evaluator.evaluate(
                habit, state.today, state.today, state.habitLogs.filter { it.habitId == habit.id }
            ) in setOf(DayEvaluation.COMPLETED, DayEvaluation.SHIELD_ACTIVE)
            HabitFilter.ABSTINENCE -> habit.type == HabitType.ABSTINENCE
            HabitFilter.QUANTIFIABLE -> habit.type == HabitType.QUANTIFIABLE
        }
    }

    Column(modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("IRONHABITS", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    state.today.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.forLanguageTag("es"))
                        .replaceFirstChar { it.uppercase() } + ", " +
                        state.today.format(java.time.format.DateTimeFormatter.ofPattern("d MMM", Locale.forLanguageTag("es"))),
                    color = HabitMuted,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Box {
                IconButton(onClick = { filterMenu = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Filtrar hábitos")
                }
                DropdownMenu(expanded = filterMenu, onDismissRequest = { filterMenu = false }) {
                    HabitFilter.entries.forEach { filter ->
                        DropdownMenuItem(
                            text = { Text(filter.label) },
                            onClick = {
                                selectedFilter = filter
                                filterMenu = false
                            },
                            trailingIcon = {
                                if (filter == selectedFilter) Icon(Icons.Default.Check, null)
                            }
                        )
                    }
                }
            }
            IconButton(onClick = onAddHabit) { Icon(Icons.Default.Add, contentDescription = "Añadir hábito") }
        }
        PrimaryTabRow(selectedTabIndex = selectedView.ordinal) {
            HabitView.entries.forEach { view ->
                Tab(
                    selected = selectedView == view,
                    onClick = { selectedView = view },
                    text = { Text(view.label) }
                )
            }
        }
        if (visibleHabits.isEmpty()) {
            Column(
                Modifier.fillMaxSize().padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(if (state.habits.isEmpty()) "Empieza con un hábito pequeño" else "No hay hábitos en este filtro")
                Spacer(Modifier.height(8.dp))
                Text(
                    if (state.habits.isEmpty()) "Crea tu primer hábito y construye una rutina a tu ritmo."
                    else "Prueba con otro filtro para ver el resto.",
                    color = HabitMuted
                )
                if (state.habits.isEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = onAddHabit) { Text("Crear hábito") }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (selectedFilter == HabitFilter.ALL) {
                    item {
                        FilterChips(selectedFilter) { selectedFilter = it }
                    }
                }
                items(visibleHabits, key = { it.id }) { habit ->
                    val logs = state.habitLogs.filter { it.habitId == habit.id }
                    when (selectedView) {
                        HabitView.TODAY -> TodayHabitCard(
                            habit, state.today, logs, evaluator,
                            onIncrement = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onIncrement(habit.id, state.today)
                            },
                            onRelapse = { relapseHabit = habit },
                            onNote = { noteHabit = habit },
                            onClick = { onOpenDetail(habit) }
                        )
                        HabitView.WEEK -> WeeklyHabitCard(
                            habit, state.today, logs, evaluator,
                            onDateTap = { date ->
                                if (habit.type == HabitType.ABSTINENCE && date == state.today) {
                                    relapseHabit = habit
                                } else if (habit.type != HabitType.ABSTINENCE) {
                                    onIncrement(habit.id, date)
                                }
                            },
                            onNote = { noteHabit = habit },
                            onClick = { onOpenDetail(habit) }
                        )
                        HabitView.MONTH -> MonthlyHabitCard(
                            habit, state.today, logs, evaluator,
                            onToday = {
                                if (habit.type == HabitType.ABSTINENCE) relapseHabit = habit
                                else onIncrement(habit.id, state.today)
                            },
                            onClick = { onOpenDetail(habit) }
                        )
                    }
                }
            }
        }
    }

    noteHabit?.let { habit ->
        var note by remember(habit.id) {
            mutableStateOf(state.habitLogs.firstOrNull {
                it.habitId == habit.id && it.logicalDate == state.today
            }?.note.orEmpty())
        }
        NoteBottomSheet(
            title = habit.name,
            note = note,
            onNoteChange = { note = it },
            onSave = {
                onSaveNote(habit.id, state.today, note)
                noteHabit = null
            },
            onDismiss = { noteHabit = null }
        )
    }
    relapseHabit?.let { habit ->
        AlertDialog(
            onDismissRequest = { relapseHabit = null },
            title = { Text("Registrar recaída") },
            text = { Text("¿Quieres registrar una recaída de «${habit.name}» hoy?") },
            confirmButton = {
                Button(onClick = {
                    onRelapse(habit.id)
                    relapseHabit = null
                }) { Text("Confirmar") }
            },
            dismissButton = { OutlinedButton(onClick = { relapseHabit = null }) { Text("Cancelar") } }
        )
    }
}

@Composable
private fun FilterChips(selected: HabitFilter, onSelected: (HabitFilter) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        HabitFilter.entries.forEach { filter ->
            FilterChip(
                selected = selected == filter,
                onClick = { onSelected(filter) },
                label = { Text(filter.label) }
            )
        }
    }
}

@Composable
private fun TodayHabitCard(
    habit: HabitEntity,
    today: LocalDate,
    logs: List<com.forgis.ironhabits.data.local.entity.HabitLogEntity>,
    evaluator: HabitProgressEvaluator,
    onIncrement: () -> Unit,
    onRelapse: () -> Unit,
    onNote: () -> Unit,
    onClick: () -> Unit
) {
    val stats = evaluator.habitWithStats(habit, today, logs)
    val value = stats.todayValue
    val status = stats.todayEvaluation
    HabitCardSurface(onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            HabitIcon(habit, Modifier.padding(end = 12.dp))
            Column(Modifier.weight(1f)) {
                Text(habit.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(evaluator.frequencyLabel(habit), style = MaterialTheme.typography.bodySmall, color = HabitMuted)
            }
            IconButton(onClick = onNote) {
                Box {
                    Icon(Icons.Default.EditNote, contentDescription = "Nota diaria")
                    if (logs.firstOrNull { it.logicalDate == today }?.note?.isNotBlank() == true) {
                        Box(
                            Modifier.align(Alignment.TopEnd).size(6.dp).clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                }
            }
            when (habit.type) {
                HabitType.ABSTINENCE -> OutlinedButton(onClick = onRelapse, shape = RoundedCornerShape(12.dp)) {
                    Icon(Icons.Default.Shield, contentDescription = null, tint = Color(0xFF66BB6A))
                    Spacer(Modifier.width(4.dp))
                    Text(if (status == DayEvaluation.RELAPSED) "Recaída" else "Escudo")
                }
                HabitType.BOOLEAN -> OutlinedButton(
                    onClick = onIncrement,
                    enabled = status != DayEvaluation.NOT_DUE,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(if (status == DayEvaluation.COMPLETED) "✓" else "○")
                }
                HabitType.QUANTIFIABLE -> OutlinedButton(
                    onClick = onIncrement,
                    enabled = status != DayEvaluation.NOT_DUE,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("+ ${value.toInt()}/${habit.targetValue.toInt()}")
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("🔥 ${stats.currentStreak}     ⭐ ${stats.bestStreak}", style = MaterialTheme.typography.bodySmall, color = HabitMuted)
    }
}

@Composable
private fun WeeklyHabitCard(
    habit: HabitEntity,
    today: LocalDate,
    logs: List<com.forgis.ironhabits.data.local.entity.HabitLogEntity>,
    evaluator: HabitProgressEvaluator,
    onDateTap: (LocalDate) -> Unit,
    onNote: () -> Unit,
    onClick: () -> Unit
) {
    val days = evaluator.weeklyDays(habit, today, logs)
    HabitCardSurface(onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            HabitIcon(habit, Modifier.padding(end = 10.dp))
            Column(Modifier.weight(1f)) {
                Text(habit.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(evaluator.frequencyLabel(habit), style = MaterialTheme.typography.labelSmall, color = HabitMuted)
            }
            IconButton(onClick = onNote) { Icon(Icons.Default.EditNote, contentDescription = "Nota diaria") }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            days.forEach { day ->
                val date = day.date
                val value = day.currentValue
                val status = day.evaluation
                val indicator = when {
                    habit.type == HabitType.QUANTIFIABLE -> value.toInt().toString()
                    status == DayEvaluation.COMPLETED || status == DayEvaluation.SHIELD_ACTIVE -> "✓"
                    status == DayEvaluation.RELAPSED || status == DayEvaluation.FAILED -> "×"
                    else -> "○"
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.clickable(
                        enabled = status != DayEvaluation.NOT_DUE &&
                            status != DayEvaluation.NOT_APPLICABLE &&
                            (habit.type != HabitType.ABSTINENCE || date == today)
                    ) { onDateTap(date) }.padding(horizontal = 2.dp)
                ) {
                    Text(
                        date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.forLanguageTag("es"))
                            .take(2).replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (day.isToday) MaterialTheme.colorScheme.primary else HabitMuted
                    )
                    Spacer(Modifier.height(4.dp))
                    Box(
                        Modifier.size(34.dp).clip(RoundedCornerShape(10.dp))
                            .background(evaluationColor(status, habit).copy(alpha = 0.30f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(indicator, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        val streak = evaluator.streak(habit, today, logs)
        Text("🔥 ${streak.current}     ⭐ ${streak.best}", style = MaterialTheme.typography.bodySmall, color = HabitMuted)
    }
}

@Composable
private fun MonthlyHabitCard(
    habit: HabitEntity,
    today: LocalDate,
    logs: List<com.forgis.ironhabits.data.local.entity.HabitLogEntity>,
    evaluator: HabitProgressEvaluator,
    onToday: () -> Unit,
    onClick: () -> Unit
) {
    val streak = evaluator.streak(habit, today, logs)
    val weeks = evaluator.heatmap(habit, today, logs).chunked(7)
    HabitCardSurface(onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            HabitIcon(habit, Modifier.padding(end = 10.dp))
            Column(Modifier.weight(1f)) {
                Text(habit.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(evaluator.frequencyLabel(habit), style = MaterialTheme.typography.labelSmall, color = HabitMuted)
            }
            OutlinedButton(onClick = onToday) { Text("+ Hoy") }
        }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(
                Modifier.padding(end = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf("L", "M", "X", "J", "V", "S", "D").forEach {
                    Text(it, style = MaterialTheme.typography.labelSmall, color = HabitMuted)
                }
            }
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                weeks.forEach { week ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        val monthLabel = week.firstOrNull { it.date.dayOfMonth == 1 }
                            ?.date?.month?.getDisplayName(TextStyle.SHORT, Locale.forLanguageTag("es"))
                            ?.lowercase(Locale.forLanguageTag("es"))
                            .orEmpty()
                        Text(monthLabel, style = MaterialTheme.typography.labelSmall, color = HabitMuted)
                        week.forEach { cell ->
                            val status = cell.evaluation
                            val future = cell.date.isAfter(today)
                            Box(
                                Modifier.size(12.dp).clip(RoundedCornerShape(3.dp))
                                    .background(
                                        if (future || cell.date.isBefore(habit.createdDate)) HabitSurface
                                        else evaluationColor(status, habit).copy(
                                            alpha = if (cell.intensity > 0f) cell.intensity else 0.35f
                                        )
                                    )
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("🔥 ${streak.current}     ⭐ ${streak.best}", style = MaterialTheme.typography.bodySmall, color = HabitMuted)
    }
}

@Composable
private fun HabitCardSurface(
    onClick: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = HabitSurface)
    ) {
        Column(Modifier.padding(16.dp), content = content)
    }
}

@Composable
private fun HabitIcon(habit: HabitEntity, modifier: Modifier = Modifier) {
    val color = Color(habit.accentColorHex.toInt())
    Box(
        modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(color.copy(alpha = 0.17f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(habitIcon(habit.iconName), contentDescription = null, tint = color)
    }
}

private fun habitIcon(name: String): ImageVector = when (name) {
    "FitnessCenter" -> Icons.Default.FitnessCenter
    "WaterDrop" -> Icons.Default.WaterDrop
    "MenuBook" -> Icons.AutoMirrored.Filled.MenuBook
    "Spa" -> Icons.Default.Spa
    "Star" -> Icons.Default.Star
    "Shield" -> Icons.Default.Shield
    "CheckCircle" -> Icons.Default.CheckCircle
    else -> Icons.Default.Favorite
}

@Composable
private fun evaluationColor(status: DayEvaluation, habit: HabitEntity): Color = when (status) {
    DayEvaluation.COMPLETED -> Color(habit.accentColorHex.toInt())
    DayEvaluation.SHIELD_ACTIVE -> Color(0xFF4CAF50)
    DayEvaluation.PARTIAL -> Color(0xFFFFB74D)
    DayEvaluation.FAILED, DayEvaluation.RELAPSED -> Color(0xFFE57373)
    DayEvaluation.DUE_TODAY -> MaterialTheme.colorScheme.surfaceVariant
    DayEvaluation.NOT_DUE, DayEvaluation.NOT_APPLICABLE -> HabitSurface
}
