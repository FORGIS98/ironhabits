package com.forgis.ironhabits.ui.impulses

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.forgis.ironhabits.R
import com.forgis.ironhabits.domain.impulse.ImpulsePolarity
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
    }
}

private enum class PolarityOption(val polarity: ImpulsePolarity, val title: Int, val description: Int) {
    BIDIRECTIONAL(ImpulsePolarity.BIDIRECTIONAL, R.string.impulse_polarity_bidirectional, R.string.impulse_polarity_bidirectional_desc),
    POSITIVE(ImpulsePolarity.POSITIVE_ONLY, R.string.impulse_polarity_positive, R.string.impulse_polarity_positive_desc),
    NEGATIVE(ImpulsePolarity.NEGATIVE_ONLY, R.string.impulse_polarity_negative, R.string.impulse_polarity_negative_desc),
}
