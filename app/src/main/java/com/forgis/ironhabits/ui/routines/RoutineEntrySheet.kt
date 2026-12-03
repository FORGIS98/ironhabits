package com.forgis.ironhabits.ui.routines

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.forgis.ironhabits.R
import com.forgis.ironhabits.domain.routine.MeasureType
import com.forgis.ironhabits.domain.routine.Routine
import com.forgis.ironhabits.ui.components.IronTextField
import com.forgis.ironhabits.ui.format.Formats
import com.forgis.ironhabits.ui.format.routineProgressText

/**
 * Sets the total progress of a duration/quantity routine for one day.
 * Duration is edited in minutes and stored in seconds.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RoutineEntrySheet(
    routine: Routine,
    date: java.time.LocalDate,
    today: java.time.LocalDate,
    currentValue: Double,
    onDismiss: () -> Unit,
    onSave: (Double) -> Unit,
) {
    val isDuration = routine.measureType == MeasureType.DURATION
    val factor = if (isDuration) 60.0 else 1.0
    var text by rememberSaveable(routine.id, date) {
        mutableStateOf(if (currentValue > 0) Formats.editable(currentValue / factor) else "")
    }
    val parsed = Formats.parseNumber(text)
    val valid = text.isBlank() || (parsed != null && parsed >= 0)
    val newValue = (parsed ?: 0.0) * factor

    fun add(amount: Double) {
        text = Formats.editable((parsed ?: 0.0) + amount)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
        ) {
            Column {
                Text(routine.name, style = MaterialTheme.typography.titleLarge)
                Text(
                    when (date) {
                        today -> stringResource(R.string.today)
                        today.minusDays(1) -> stringResource(R.string.yesterday)
                        else -> date.format(Formats.ShortDate)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IronTextField(
                value = text,
                onValueChange = { text = it },
                label = stringResource(if (isDuration) R.string.routine_entry_minutes_hint else R.string.routine_entry_total),
                suffix = if (isDuration) "min" else routine.unitLabel,
                isError = !valid,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isDuration) {
                    listOf(5, 10, 15).forEach { minutes ->
                        AssistChip(onClick = { add(minutes.toDouble()) }, label = { Text(stringResource(R.string.routine_entry_add_minutes, minutes)) })
                    }
                } else {
                    Formats.quickSteps(routine.targetValue).forEach { step ->
                        AssistChip(onClick = { add(step) }, label = { Text(stringResource(R.string.routine_entry_add_units, Formats.number(step))) })
                    }
                }
                AssistChip(
                    onClick = { text = Formats.editable(routine.targetValue / factor) },
                    label = { Text(stringResource(R.string.routine_entry_target)) },
                )
            }
            Text(
                routineProgressText(routine, newValue),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(Modifier.fillMaxWidth()) {
                TextButton(onClick = { onSave(0.0) }) { Text(stringResource(R.string.action_clear)) }
                Spacer(Modifier.weight(1f))
                Button(onClick = { onSave(newValue) }, enabled = valid) { Text(stringResource(R.string.action_save)) }
            }
        }
    }
}
