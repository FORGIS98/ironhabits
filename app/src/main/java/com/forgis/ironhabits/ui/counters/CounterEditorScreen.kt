package com.forgis.ironhabits.ui.counters

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.forgis.ironhabits.R
import com.forgis.ironhabits.ui.components.EditorScaffold
import com.forgis.ironhabits.ui.components.FormSection
import com.forgis.ironhabits.ui.components.IronCard
import com.forgis.ironhabits.ui.components.IronDatePickerDialog
import com.forgis.ironhabits.ui.components.IronTextField
import com.forgis.ironhabits.ui.components.IronTimePickerDialog
import com.forgis.ironhabits.ui.format.Formats

@Composable
fun CounterEditorScreen(
    onDone: () -> Unit,
    viewModel: CounterEditorViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showDate by rememberSaveable { mutableStateOf(false) }
    var showTime by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state.finished) { if (state.finished) onDone() }

    EditorScaffold(
        title = stringResource(if (state.isNew) R.string.counter_editor_new else R.string.counter_editor_edit),
        canSave = state.canSave,
        onClose = onDone,
        onSave = viewModel::save,
        deleteSubject = state.name,
        onDelete = if (state.isNew) null else viewModel::delete,
    ) {
        if (!state.loaded) return@EditorScaffold
        IronTextField(
            value = state.name,
            onValueChange = viewModel::onNameChange,
            label = stringResource(R.string.field_name),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        )
        IronTextField(
            value = state.description,
            onValueChange = viewModel::onDescriptionChange,
            label = stringResource(R.string.field_description),
            singleLine = false,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        )
        FormSection(stringResource(R.string.counter_start_title)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = { showDate = true }, modifier = Modifier.weight(1.6f)) {
                    Text(state.date.format(Formats.DayMonthYear))
                }
                OutlinedButton(onClick = { showTime = true }, modifier = Modifier.weight(1f)) {
                    Text(state.time.format(Formats.Time))
                }
            }
            if (state.isFuture) {
                Text(
                    stringResource(R.string.counter_start_future),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
        IronCard(Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .toggleable(value = state.resettable, role = Role.Switch, onValueChange = viewModel::onResettableChange)
                    .padding(16.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.counter_resettable_title), style = MaterialTheme.typography.titleSmall)
                    Text(
                        stringResource(R.string.counter_resettable_summary),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(16.dp))
                Switch(checked = state.resettable, onCheckedChange = null)
            }
        }
    }

    if (showDate) {
        IronDatePickerDialog(
            initial = state.date,
            maxDate = state.maxDate,
            onDismiss = { showDate = false },
            onConfirm = { showDate = false; viewModel.onDateChange(it) },
        )
    }
    if (showTime) {
        IronTimePickerDialog(
            title = stringResource(R.string.counter_start_time),
            initial = state.time,
            onDismiss = { showTime = false },
            onConfirm = { showTime = false; viewModel.onTimeChange(it) },
        )
    }
}
