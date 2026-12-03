package com.forgis.ironhabits.ui.grace

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.forgis.ironhabits.R
import com.forgis.ironhabits.domain.grace.GraceDay
import com.forgis.ironhabits.ui.components.EmptyState
import com.forgis.ironhabits.ui.components.IronCard
import com.forgis.ironhabits.ui.components.IronDatePickerDialog
import com.forgis.ironhabits.ui.components.IronTextField
import com.forgis.ironhabits.ui.format.Formats
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val DayFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM 'de' yyyy", Formats.Locale)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GraceDaysScreen(onBack: () -> Unit, viewModel: GraceDaysViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var adding by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val removedMessage = stringResource(R.string.grace_removed)
    val undo = stringResource(R.string.action_undo)

    fun remove(day: GraceDay) {
        viewModel.remove(day)
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            if (snackbar.showSnackbar(removedMessage, actionLabel = undo, withDismissAction = true) == SnackbarResult.ActionPerformed) {
                viewModel.restore(day)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.grace_title), style = MaterialTheme.typography.headlineMedium) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.action_back))
                    }
                },
                actions = {
                    IconButton(onClick = { adding = true }) {
                        Icon(painterResource(R.drawable.ic_add), stringResource(R.string.grace_add))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        if (state.loading) return@Scaffold
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
        ) {
            item {
                Text(
                    stringResource(R.string.grace_explanation),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (state.upcoming.isEmpty() && state.past.isEmpty()) {
                item {
                    EmptyState(
                        icon = R.drawable.ic_event_busy,
                        title = stringResource(R.string.grace_empty_title),
                        body = stringResource(R.string.grace_empty_body),
                        modifier = Modifier.padding(top = 48.dp),
                    )
                }
            }
            section(R.string.grace_upcoming, state.upcoming, state.today, ::remove)
            section(R.string.grace_past, state.past, state.today, ::remove)
            item { OutlinedButton(onClick = { adding = true }, modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) { Text(stringResource(R.string.grace_add)) } }
        }
    }

    if (adding) {
        AddGraceDayDialog(
            initial = state.today,
            onDismiss = { adding = false },
            onConfirm = { date, note -> adding = false; viewModel.add(date, note) },
        )
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.section(
    title: Int,
    days: List<GraceDay>,
    today: LocalDate,
    onRemove: (GraceDay) -> Unit,
) {
    if (days.isEmpty()) return
    item {
        Text(
            stringResource(title).uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp, top = 8.dp),
        )
    }
    item {
        IronCard(Modifier.fillMaxWidth()) {
            Column {
                days.forEachIndexed { index, day ->
                    if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    GraceDayRow(day, isToday = day.date == today, onRemove = { onRemove(day) })
                }
            }
        }
    }
}

@Composable
private fun GraceDayRow(day: GraceDay, isToday: Boolean, onRemove: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                day.date.format(DayFormat).replaceFirstChar { it.titlecase(Formats.Locale) },
                style = MaterialTheme.typography.titleSmall,
            )
            val subtitle = listOfNotNull(stringResource(R.string.grace_today).takeIf { isToday }, day.note).joinToString(" · ")
            if (subtitle.isNotEmpty()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
        IconButton(onClick = onRemove) {
            Icon(painterResource(R.drawable.ic_delete), stringResource(R.string.grace_remove), tint = colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun AddGraceDayDialog(initial: LocalDate, onDismiss: () -> Unit, onConfirm: (LocalDate, String) -> Unit) {
    var date by rememberSaveable { mutableStateOf(initial) }
    var note by rememberSaveable { mutableStateOf("") }
    var picking by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(stringResource(R.string.grace_add), style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = { picking = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(date.format(DayFormat).replaceFirstChar { it.titlecase(Formats.Locale) })
                }
                IronTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = stringResource(R.string.grace_note),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
                Text(
                    stringResource(R.string.grace_dialog_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(date, note) }) {
                Text(stringResource(R.string.action_accept), fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
    if (picking) {
        IronDatePickerDialog(
            initial = date,
            onDismiss = { picking = false },
            onConfirm = { date = it; picking = false },
        )
    }
}
