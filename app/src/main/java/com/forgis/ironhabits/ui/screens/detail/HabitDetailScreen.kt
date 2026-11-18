package com.forgis.ironhabits.ui.screens.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.forgis.ironhabits.data.local.entity.HabitEntity
import com.forgis.ironhabits.domain.model.DayEvaluation
import com.forgis.ironhabits.domain.usecase.HabitProgressEvaluator
import com.forgis.ironhabits.ui.components.canvas.HabitTrendCanvas
import com.forgis.ironhabits.ui.viewmodel.HabitUiState
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun HabitDetailScreen(
    habitId: Long,
    state: HabitUiState,
    evaluator: HabitProgressEvaluator,
    onEdit: (HabitEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val habit = state.habits.firstOrNull { it.id == habitId }
    if (habit == null) {
        Text("No se encontró el hábito.", modifier = modifier.padding(20.dp))
        return
    }
    val logs = state.habitLogs.filter { it.habitId == habit.id }
    val streak = evaluator.streak(habit, state.today, logs)
    val last30 = (29 downTo 0).map { state.today.minusDays(it.toLong()) }
    val resolved = last30.map { evaluator.evaluate(habit, it, state.today, logs) }
    val completed = resolved.count {
        it in setOf(DayEvaluation.COMPLETED, DayEvaluation.SHIELD_ACTIVE)
    }
    val eligible = resolved.count {
        it !in setOf(DayEvaluation.NOT_DUE, DayEvaluation.NOT_APPLICABLE, DayEvaluation.DUE_TODAY)
    }
    val compliance = if (eligible == 0) 0 else completed * 100 / eligible
    val chart = last30.map { date ->
        logs.firstOrNull { it.logicalDate == date }?.currentValue?.toFloat() ?: 0f
    }
    var month by remember(habit.id) { mutableStateOf(YearMonth.from(state.today)) }

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                Text(habit.name, style = MaterialTheme.typography.headlineSmall)
                Text(evaluator.frequencyLabel(habit), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            OutlinedButton(onClick = { onEdit(habit) }) { Text("Editar") }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            StatBlock("Racha", "🔥 ${streak.current}")
            StatBlock("Récord", "⭐ ${streak.best}")
            StatBlock("30 días", "$compliance%")
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            OutlinedButton(onClick = { month = month.minusMonths(1) }) { Text("‹") }
            Text("${month.month.name.lowercase().replaceFirstChar { it.uppercase() }} ${month.year}")
            OutlinedButton(
                onClick = { if (month.isBefore(YearMonth.from(state.today))) month = month.plusMonths(1) },
                enabled = month.isBefore(YearMonth.from(state.today))
            ) { Text("›") }
        }
        com.forgis.ironhabits.ui.components.canvas.MonthlyCalendarCanvas(
            month = month,
            today = state.today,
            statusColor = { date ->
                when (evaluator.evaluate(habit, date, state.today, logs)) {
                    DayEvaluation.COMPLETED -> Color(habit.accentColorHex.toInt())
                    DayEvaluation.SHIELD_ACTIVE -> Color(0xFF4CAF50)
                    DayEvaluation.PARTIAL -> Color(0xFFFFB74D)
                    DayEvaluation.FAILED, DayEvaluation.RELAPSED -> Color(0xFFE57373)
                    else -> Color(0xFF2F3440)
                }
            },
            onDateSelected = {},
            modifier = Modifier.fillMaxWidth()
        )
        Text("PROGRESO · ÚLTIMOS 30 DÍAS", style = MaterialTheme.typography.labelMedium)
        HabitTrendCanvas(
            values = chart,
            color = Color(habit.accentColorHex.toInt())
        )
        Text("NOTAS", style = MaterialTheme.typography.labelMedium)
        val notes = logs.filter { !it.note.isNullOrBlank() }.sortedByDescending { it.logicalDate }
        if (notes.isEmpty()) {
            Text("Aún no hay notas para este hábito.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            notes.forEach { log ->
                Column {
                    Text(log.logicalDate.toString(), style = MaterialTheme.typography.labelSmall)
                    Text(log.note.orEmpty())
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}

@Composable
private fun StatBlock(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium)
    }
}
