package com.forgis.ironhabits.ui.counters

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import com.forgis.ironhabits.ui.components.EmptyState
import com.forgis.ironhabits.ui.components.IronCard
import com.forgis.ironhabits.ui.format.longDurationText

@Composable
fun CountersScreen(
    onOpen: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CountersViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var resetId by rememberSaveable { mutableLongStateOf(-1L) }

    if (state.loading) return
    if (state.items.isEmpty()) {
        EmptyState(
            icon = R.drawable.ic_hourglass_empty,
            title = stringResource(R.string.counters_empty_title),
            body = stringResource(R.string.counters_empty_body),
            modifier = modifier,
        )
        return
    }
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(state.items, key = { it.counter.id }) { item ->
            CounterCard(
                item = item,
                onOpen = { onOpen(item.counter.id) },
                onReset = { resetId = item.counter.id },
                modifier = Modifier.animateItem(),
            )
        }
    }

    state.items.firstOrNull { it.counter.id == resetId }?.let { item ->
        ResetCounterDialog(
            name = item.counter.name,
            currentMillis = item.currentMillis,
            onDismiss = { resetId = -1L },
            onConfirm = { note ->
                resetId = -1L
                viewModel.reset(item.counter.id, note)
            },
        )
    }
}

@Composable
private fun CounterCard(
    item: CounterCardUi,
    onOpen: () -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val counter = item.counter
    IronCard(modifier.fillMaxWidth()) {
        Column(
            Modifier
                .clickable(onClickLabel = stringResource(R.string.counter_open_detail), onClick = onOpen)
                .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    counter.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(vertical = 12.dp),
                )
                if (counter.resettable) {
                    IconButton(onClick = onReset) {
                        Icon(
                            painterResource(R.drawable.ic_restart_alt),
                            contentDescription = stringResource(R.string.counter_reset),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            ElapsedDisplay(item.breakdown)
            if (counter.resettable) {
                Text(
                    stringResource(R.string.counter_record, longDurationText(item.recordMillis)),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 10.dp),
                )
                if (item.averageMillis != null) {
                    Text(
                        stringResource(R.string.counter_average, longDurationText(item.averageMillis)),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }
    }
}
