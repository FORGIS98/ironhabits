package com.forgis.ironhabits.ui.impulses

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.forgis.ironhabits.R
import com.forgis.ironhabits.domain.impulse.ImpulsePolarity
import com.forgis.ironhabits.ui.components.ConfirmDialog
import com.forgis.ironhabits.ui.components.EditorScaffold
import com.forgis.ironhabits.ui.components.FormSection
import com.forgis.ironhabits.ui.components.IronTextField
import com.forgis.ironhabits.ui.components.OptionCard
import com.forgis.ironhabits.ui.reminders.RemindersSection

@Composable
fun ImpulseEditorScreen(
    onDone: () -> Unit,
    viewModel: ImpulseEditorViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.finished) { if (state.finished) onDone() }

    EditorScaffold(
        title = stringResource(if (state.isNew) R.string.impulse_editor_new else R.string.impulse_editor_edit),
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
        FormSection(stringResource(R.string.impulse_polarity_title)) {
            PolarityOption.entries.forEach { option ->
                OptionCard(
                    title = stringResource(option.title),
                    description = stringResource(option.description),
                    selected = state.polarity == option.polarity,
                    onClick = { viewModel.onPolarityChange(option.polarity) },
                )
            }
            if (state.polarityChanged) {
                Text(
                    stringResource(R.string.impulse_polarity_changed_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        RemindersSection(state.reminders, onChange = viewModel::onRemindersChange)
        if (!state.isNew) ScoreResetSection(done = state.scoreReset, onReset = viewModel::resetScore)
    }
}

@Composable
private fun ScoreResetSection(done: Boolean, onReset: () -> Unit) {
    var confirming by rememberSaveable { mutableStateOf(false) }
    FormSection(stringResource(R.string.impulse_score_title)) {
        OutlinedButton(onClick = { confirming = true }, enabled = !done, modifier = Modifier.fillMaxWidth()) {
            Icon(painterResource(R.drawable.ic_restart_alt), contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.impulse_score_reset))
        }
        Text(
            stringResource(if (done) R.string.impulse_score_reset_done else R.string.impulse_score_reset_hint),
            style = MaterialTheme.typography.bodySmall,
            color = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (confirming) {
        ConfirmDialog(
            title = stringResource(R.string.impulse_score_reset_confirm_title),
            body = stringResource(R.string.impulse_score_reset_confirm_body),
            confirmLabel = stringResource(R.string.impulse_score_reset_confirm),
            onConfirm = { confirming = false; onReset() },
            onDismiss = { confirming = false },
            destructive = true,
        )
    }
}

private enum class PolarityOption(val polarity: ImpulsePolarity, val title: Int, val description: Int) {
    BIDIRECTIONAL(ImpulsePolarity.BIDIRECTIONAL, R.string.impulse_polarity_bidirectional, R.string.impulse_polarity_bidirectional_desc),
    POSITIVE(ImpulsePolarity.POSITIVE_ONLY, R.string.impulse_polarity_positive, R.string.impulse_polarity_positive_desc),
    NEGATIVE(ImpulsePolarity.NEGATIVE_ONLY, R.string.impulse_polarity_negative, R.string.impulse_polarity_negative_desc),
}
