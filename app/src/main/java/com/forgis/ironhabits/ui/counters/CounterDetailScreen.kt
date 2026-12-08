package com.forgis.ironhabits.ui.counters

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.forgis.ironhabits.R
import com.forgis.ironhabits.domain.counter.CounterAttempt
import com.forgis.ironhabits.ui.components.ConfirmDialog
import com.forgis.ironhabits.ui.components.IronCard
import com.forgis.ironhabits.ui.format.Formats
import com.forgis.ironhabits.ui.format.longDurationText
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CounterDetailScreen(
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    viewModel: CounterDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var confirmReset by rememberSaveable { mutableStateOf(false) }
    var confirmUndo by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state.missing) { if (state.missing) onBack() }
    val card = state.card

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(card?.counter?.name.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.action_back))
                    }
                },
                actions = {
                    IconButton(onClick = { onEdit(viewModel.counterId) }) {
                        Icon(painterResource(R.drawable.ic_edit), stringResource(R.string.action_edit))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        if (card == null) return@Scaffold
        val counter = card.counter
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            item(key = "header") {
                IronCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        ElapsedDisplay(card.breakdown, large = true)
                        val start = counter.startedAt.atZone(state.zone)
                        Text(
                            stringResource(R.string.counter_since, start.format(Formats.LongDate), start.format(Formats.Time)),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (counter.description != null) {
                            Text(counter.description, style = MaterialTheme.typography.bodyMedium)
                        }
                        if (counter.resettable) {
                            Text(
                                stringResource(R.string.counter_record, longDurationText(card.recordMillis)),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            if (card.averageMillis != null) {
                                Text(
                                    stringResource(R.string.counter_average, longDurationText(card.averageMillis)),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            FilledTonalButton(onClick = { confirmReset = true }) {
                                Icon(painterResource(R.drawable.ic_restart_alt), contentDescription = null)
                                Text(stringResource(R.string.counter_reset), modifier = Modifier.padding(start = 8.dp))
                            }
                        }
                    }
                }
            }
            if (counter.resettable || state.attempts.isNotEmpty()) {
                item(key = "historyHeader") {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 12.dp)) {
                        Text(
                            stringResource(R.string.counter_history_title).uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f).padding(start = 4.dp),
                        )
                        if (state.attempts.isNotEmpty()) {
                            TextButton(onClick = { confirmUndo = true }) {
                                Icon(painterResource(R.drawable.ic_undo), contentDescription = null)
                                Text(stringResource(R.string.counter_undo_reset), modifier = Modifier.padding(start = 6.dp))
                            }
                        }
                    }
                }
                if (state.attempts.isEmpty()) {
                    item(key = "historyEmpty") {
                        Text(
                            stringResource(R.string.counter_history_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                }
                items(state.attempts, key = { it.id }) { attempt ->
                    AttemptRow(attempt, isRecord = attempt.durationMillis == counter.bestDurationMillis, zone = state.zone)
                }
            }
        }
    }

    if (confirmReset && card != null) {
        ResetCounterDialog(
            name = card.counter.name,
            currentMillis = card.currentMillis,
            onDismiss = { confirmReset = false },
            onConfirm = { note -> confirmReset = false; viewModel.reset(note) },
        )
    }
    if (confirmUndo) {
        ConfirmDialog(
            title = stringResource(R.string.counter_undo_reset),
            body = stringResource(R.string.counter_undo_reset_body),
            confirmLabel = stringResource(R.string.action_accept),
            onConfirm = { confirmUndo = false; viewModel.undoLastReset() },
            onDismiss = { confirmUndo = false },
        )
    }
}

@Composable
private fun AttemptRow(attempt: CounterAttempt, isRecord: Boolean, zone: ZoneId) {
    IronCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(
                        R.string.counter_history_range,
                        attempt.start.atZone(zone).format(Formats.DayMonthYear),
                        attempt.end.atZone(zone).format(Formats.DayMonthYear),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    longDurationText(attempt.durationMillis),
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isRecord) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )
            }
            if (attempt.note != null) {
                Text(
                    attempt.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}
