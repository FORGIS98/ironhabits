package com.forgis.ironhabits.ui.routines

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.forgis.ironhabits.R
import com.forgis.ironhabits.domain.routine.MeasureType
import com.forgis.ironhabits.ui.components.EditorScaffold
import com.forgis.ironhabits.ui.components.FormSection
import com.forgis.ironhabits.ui.components.IronDatePickerDialog
import com.forgis.ironhabits.ui.components.IronSegmentedControl
import com.forgis.ironhabits.ui.components.IronTextField
import com.forgis.ironhabits.ui.components.WeekDaysPicker
import com.forgis.ironhabits.ui.format.Formats
import com.forgis.ironhabits.ui.reminders.RemindersSection

@Composable
fun RoutineEditorScreen(
    onDone: () -> Unit,
    viewModel: RoutineEditorViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.finished) { if (state.finished) onDone() }
    val form = state.form
    var showStartPicker by rememberSaveable { mutableStateOf(false) }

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
                    WeekDaysPicker(form.weekDays, onChange = { days -> viewModel.update { it.copy(weekDays = days) } })
                    Hint(
                        stringResource(
                            if (form.weekDaysError) R.string.routine_frequency_weekly_empty else R.string.routine_frequency_weekly_desc,
                        ),
                        error = form.weekDaysError,
                    )
                }
                RecurrenceKind.INTERVAL -> {
                    LabeledStepper(
                        label = stringResource(R.string.routine_interval_times_label),
                        value = form.intervalTimes,
                        range = RoutineForm.MIN_TIMES..form.intervalDays,
                        decreaseLabel = stringResource(R.string.routine_interval_times_decrease),
                        increaseLabel = stringResource(R.string.routine_interval_times_increase),
                        onChange = { t -> viewModel.update { it.withIntervalTimes(t) } },
                    )
                    LabeledStepper(
                        label = stringResource(R.string.routine_interval_days_label),
                        value = form.intervalDays,
                        range = RoutineForm.MIN_INTERVAL..RoutineForm.MAX_INTERVAL,
                        decreaseLabel = stringResource(R.string.routine_interval_decrease),
                        increaseLabel = stringResource(R.string.routine_interval_increase),
                        onChange = { n -> viewModel.update { it.withIntervalDays(n) } },
                    )
                    Hint(
                        if (form.intervalTimes == 1) {
                            pluralStringResource(R.plurals.routine_interval_desc, form.intervalDays, form.intervalDays)
                        } else {
                            stringResource(R.string.routine_interval_times_desc, form.intervalTimes, form.intervalDays)
                        },
                    )
                }
            }
        }

        val startDate = form.startDate
        if (startDate != null) {
            FormSection(stringResource(R.string.routine_start_title)) {
                OutlinedButton(onClick = { showStartPicker = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        if (startDate == state.today) {
                            stringResource(R.string.routine_start_today)
                        } else {
                            startDate.format(Formats.LongDate)
                        },
                    )
                }
                Hint(stringResource(R.string.routine_start_desc))
            }
            if (showStartPicker) {
                IronDatePickerDialog(
                    initial = startDate,
                    minDate = state.today,
                    onDismiss = { showStartPicker = false },
                    onConfirm = { date ->
                        showStartPicker = false
                        viewModel.update { it.copy(startDate = date) }
                    },
                )
            }
        }

        RemindersSection(state.reminders, onChange = viewModel::onRemindersChange)
        Hint(stringResource(R.string.reminders_routine_hint))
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
private fun LabeledStepper(
    label: String,
    value: Int,
    range: IntRange,
    decreaseLabel: String,
    increaseLabel: String,
    onChange: (Int) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(
            label,
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.weight(1f).padding(start = 4.dp),
        )
        FilledTonalIconButton(
            onClick = { onChange((value - 1).coerceIn(range)) },
            enabled = value > range.first,
        ) {
            Icon(painterResource(R.drawable.ic_remove), decreaseLabel)
        }
        Text(
            value.toString(),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.width(72.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        FilledTonalIconButton(
            onClick = { onChange((value + 1).coerceIn(range)) },
            enabled = value < range.last,
        ) {
            Icon(painterResource(R.drawable.ic_add), increaseLabel)
        }
    }
}
