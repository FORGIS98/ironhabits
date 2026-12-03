package com.forgis.ironhabits.ui.routines

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.forgis.ironhabits.R
import com.forgis.ironhabits.domain.routine.MeasureType
import com.forgis.ironhabits.ui.components.EditorScaffold
import com.forgis.ironhabits.ui.components.FormSection
import com.forgis.ironhabits.ui.components.IronSegmentedControl
import com.forgis.ironhabits.ui.components.IronTextField
import java.time.DayOfWeek

@Composable
fun RoutineEditorScreen(
    onDone: () -> Unit,
    viewModel: RoutineEditorViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.finished) { if (state.finished) onDone() }
    val form = state.form

    EditorScaffold(
        title = stringResource(if (state.isNew) R.string.routine_editor_new else R.string.routine_editor_edit),
        canSave = state.canSave,
        onClose = onDone,
        onSave = viewModel::save,
        deleteSubject = form.name,
        onDelete = if (state.isNew) null else viewModel::delete,
    ) {
        if (!state.loaded) return@EditorScaffold
        IronTextField(
            value = form.name,
            onValueChange = { v -> viewModel.update { it.copy(name = v) } },
            label = stringResource(R.string.field_name),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        )
        IronTextField(
            value = form.description,
            onValueChange = { v -> viewModel.update { it.copy(description = v) } },
            label = stringResource(R.string.field_description),
            singleLine = false,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        )

        FormSection(stringResource(R.string.routine_measure_title)) {
            val measures = MeasureType.entries
            IronSegmentedControl(
                options = listOf(
                    stringResource(R.string.routine_measure_boolean),
                    stringResource(R.string.routine_measure_duration),
                    stringResource(R.string.routine_measure_quantity),
                ),
                selectedIndex = measures.indexOf(form.measureType),
                onSelect = { i -> viewModel.update { it.copy(measureType = measures[i]) } },
                enabled = state.isNew,
            )
            if (!state.isNew) Hint(stringResource(R.string.routine_measure_locked))
        }

        if (form.measureType != MeasureType.BOOLEAN) {
            FormSection(stringResource(R.string.routine_target_title)) {
                val decimal = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                val error = stringResource(R.string.routine_target_invalid).takeIf { form.targetError }
                if (form.measureType == MeasureType.DURATION) {
                    IronTextField(
                        value = form.targetMinutes,
                        onValueChange = { v -> viewModel.update { it.copy(targetMinutes = v) } },
                        label = stringResource(R.string.routine_target_minutes),
                        suffix = "min",
                        isError = form.targetError,
                        supportingText = error,
                        keyboardOptions = decimal,
                    )
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        IronTextField(
                            value = form.targetQuantity,
                            onValueChange = { v -> viewModel.update { it.copy(targetQuantity = v) } },
                            label = stringResource(R.string.routine_target_quantity),
                            isError = form.targetError,
                            supportingText = error,
                            keyboardOptions = decimal,
                            modifier = Modifier.weight(1f),
                        )
                        IronTextField(
                            value = form.unitLabel,
                            onValueChange = { v -> viewModel.update { it.copy(unitLabel = v) } },
                            label = stringResource(R.string.routine_target_unit),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        FormSection(stringResource(R.string.routine_frequency_title)) {
            val kinds = RecurrenceKind.entries
            IronSegmentedControl(
                options = listOf(
                    stringResource(R.string.routine_frequency_daily),
                    stringResource(R.string.routine_frequency_weekly),
                    stringResource(R.string.routine_frequency_interval),
                ),
                selectedIndex = kinds.indexOf(form.recurrenceKind),
                onSelect = { i -> viewModel.update { it.copy(recurrenceKind = kinds[i]) } },
            )
            when (form.recurrenceKind) {
                RecurrenceKind.DAILY -> Hint(stringResource(R.string.routine_frequency_daily_desc))
                RecurrenceKind.WEEKLY -> {
                    WeekDaysPicker(form.weekDays) { days -> viewModel.update { it.copy(weekDays = days) } }
                    Hint(
                        stringResource(
                            if (form.weekDaysError) R.string.routine_frequency_weekly_empty else R.string.routine_frequency_weekly_desc,
                        ),
                        error = form.weekDaysError,
                    )
                }
                RecurrenceKind.INTERVAL -> {
                    IntervalStepper(form.intervalDays) { n -> viewModel.update { it.copy(intervalDays = n) } }
                    Hint(pluralStringResource(R.plurals.routine_interval_desc, form.intervalDays, form.intervalDays))
                }
            }
        }
    }
}

@Composable
private fun Hint(text: String, error: Boolean = false) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

@Composable
private fun WeekDaysPicker(selected: Set<DayOfWeek>, onChange: (Set<DayOfWeek>) -> Unit) {
    val initials = stringArrayResource(R.array.weekday_initials)
    val colors = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        DayOfWeek.entries.forEach { day ->
            val on = day in selected
            val background by animateColorAsState(if (on) colors.primary else colors.surfaceContainer, label = "weekday")
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .aspectRatio(1f)
                    .clip(CircleShape)
                    .background(background)
                    .border(1.dp, if (on) colors.primary else colors.outline, CircleShape)
                    .toggleable(value = on, role = Role.Checkbox) { checked ->
                        onChange(if (checked) selected + day else selected - day)
                    },
            ) {
                Text(
                    initials[day.value - 1],
                    style = MaterialTheme.typography.labelLarge,
                    color = if (on) colors.onPrimary else colors.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun IntervalStepper(value: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
        FilledTonalIconButton(
            onClick = { onChange((value - 1).coerceAtLeast(RoutineForm.MIN_INTERVAL)) },
            enabled = value > RoutineForm.MIN_INTERVAL,
        ) {
            Icon(painterResource(R.drawable.ic_remove), stringResource(R.string.routine_interval_decrease))
        }
        Text(
            value.toString(),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.width(72.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        FilledTonalIconButton(
            onClick = { onChange((value + 1).coerceAtMost(RoutineForm.MAX_INTERVAL)) },
            enabled = value < RoutineForm.MAX_INTERVAL,
        ) {
            Icon(painterResource(R.drawable.ic_add), stringResource(R.string.routine_interval_increase))
        }
    }
}
