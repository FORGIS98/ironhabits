package com.forgis.ironhabits.ui.impulses

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.forgis.ironhabits.R
import com.forgis.ironhabits.domain.impulse.DailyImpulseCount
import com.forgis.ironhabits.domain.impulse.ImpulseDirection
import com.forgis.ironhabits.domain.impulse.ImpulsePolarity
import com.forgis.ironhabits.domain.impulse.ImpulseScoreEngine
import com.forgis.ironhabits.ui.components.EmptyState
import com.forgis.ironhabits.ui.components.IronCard
import com.forgis.ironhabits.ui.components.longPressToReorder
import com.forgis.ironhabits.ui.components.moved
import com.forgis.ironhabits.ui.components.rememberReorderableListState
import com.forgis.ironhabits.ui.components.reorderableItem
import com.forgis.ironhabits.ui.haptics.HapticEvent
import com.forgis.ironhabits.ui.haptics.LocalHaptics
import com.forgis.ironhabits.ui.theme.IronHabitsTheme
import com.forgis.ironhabits.ui.theme.SemanticColors

@Composable
fun ImpulsesScreen(
    onEdit: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ImpulsesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ImpulsesContent(
        state,
        onTap = viewModel::tap,
        onUndo = viewModel::undo,
        onEdit = onEdit,
        onReorder = viewModel::reorder,
        modifier = modifier,
    )
}

@Composable
private fun ImpulsesContent(
    state: ImpulsesUiState,
    onTap: (Long, ImpulseDirection) -> Unit,
    onUndo: (Long, ImpulseDirection) -> Unit,
    onEdit: (Long) -> Unit,
    onReorder: (List<Long>) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Local copy reordered live while dragging; persisted on drop, reset whenever the data changes.
    var items by remember(state.items) { mutableStateOf(state.items) }
    val listState = rememberLazyListState()
    val reorder = rememberReorderableListState(listState)
    if (state.loading) return
    if (state.items.isEmpty()) {
        EmptyState(
            icon = R.drawable.ic_bolt,
            title = stringResource(R.string.impulses_empty_title),
            body = stringResource(R.string.impulses_empty_body),
            modifier = modifier,
        )
        return
    }
    LazyColumn(
        state = listState,
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val keys = items.map { it.id }
        items(items, key = { it.id }) { item ->
            ImpulseCard(
                item = item,
                onTap = { onTap(item.id, it) },
                onUndo = { onUndo(item.id, it) },
                onEdit = { onEdit(item.id) },
                bodyModifier = Modifier.longPressToReorder(
                    state = reorder,
                    key = item.id,
                    groupKeys = keys,
                    onMove = { from, to -> items = items.moved(from, to) },
                    onDrop = { onReorder(items.map { it.id }) },
                ),
                modifier = reorderableItem(reorder, item.id),
            )
        }
        item {
            Text(
                stringResource(R.string.impulses_undo_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
        }
    }
}

/** Habitica-style card: `-` button · title and recent counts · `+` button, tinted by the live score. */
@Composable
private fun ImpulseCard(
    item: ImpulseCardUi,
    onTap: (ImpulseDirection) -> Unit,
    onUndo: (ImpulseDirection) -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
    bodyModifier: Modifier = Modifier,
) {
    val scoreColor by animateColorAsState(SemanticColors.scoreColor(item.score), tween(400), label = "impulseScore")
    IronCard(modifier.fillMaxWidth()) {
        Row(Modifier.height(IntrinsicSize.Min).heightIn(min = 84.dp)) {
            ImpulseButton(
                direction = ImpulseDirection.NEGATIVE,
                enabled = item.negativeEnabled,
                color = scoreColor,
                onTap = onTap,
                onUndo = onUndo,
            )
            Column(
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable(onClickLabel = stringResource(R.string.action_edit), onClick = onEdit)
                    .then(bodyModifier)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Text(
                    item.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    stringResource(R.string.impulse_today_counts, item.today.positive, item.today.negative),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Text(
                    stringResource(R.string.impulse_week_counts, item.week.positive, item.week.negative),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ScoreBar(item.score, scoreColor, Modifier.padding(top = 8.dp))
            }
            ImpulseButton(
                direction = ImpulseDirection.POSITIVE,
                enabled = item.positiveEnabled,
                color = scoreColor,
                onTap = onTap,
                onUndo = onUndo,
            )
        }
    }
}

/**
 * Thin centred bar: fills right of centre for positive scores, left for negative. Each side is
 * scaled to its own end of the (asymmetric) score range, so a full bar means saturated.
 */
@Composable
private fun ScoreBar(score: Double, color: Color, modifier: Modifier = Modifier) {
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val limit = if (score >= 0) ImpulseScoreEngine.MAX_SCORE else -ImpulseScoreEngine.MIN_SCORE
    val fraction = (kotlin.math.abs(score) / limit / 2).toFloat().coerceIn(0f, 0.5f)
    Box(
        modifier
            .fillMaxWidth()
            .height(4.dp)
            .clip(MaterialTheme.shapes.extraSmall)
            .background(track),
    ) {
        Row(Modifier.fillMaxWidth()) {
            if (score >= 0) {
                Box(Modifier.weight(0.5f))
                Box(Modifier.weight(fraction.coerceAtLeast(0.001f)).height(4.dp).background(color))
                Box(Modifier.weight((0.5f - fraction).coerceAtLeast(0.001f)))
            } else {
                Box(Modifier.weight((0.5f - fraction).coerceAtLeast(0.001f)))
                Box(Modifier.weight(fraction.coerceAtLeast(0.001f)).height(4.dp).background(color))
                Box(Modifier.weight(0.5f))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ImpulseButton(
    direction: ImpulseDirection,
    enabled: Boolean,
    color: Color,
    onTap: (ImpulseDirection) -> Unit,
    onUndo: (ImpulseDirection) -> Unit,
) {
    val haptics = LocalHaptics.current
    val colors = MaterialTheme.colorScheme
    val background = if (enabled) color else colors.surfaceContainerHigh
    val content = if (enabled) SemanticColors.contentOn(color) else colors.outline
    val positive = direction == ImpulseDirection.POSITIVE
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .width(64.dp)
            .fillMaxHeight()
            .background(background)
            .combinedClickable(
                enabled = enabled,
                role = Role.Button,
                onClickLabel = stringResource(if (positive) R.string.impulse_positive else R.string.impulse_negative),
                onLongClick = {
                    haptics.perform(HapticEvent.SELECTION)
                    onUndo(direction)
                },
                onClick = {
                    haptics.perform(if (positive) HapticEvent.POSITIVE else HapticEvent.NEGATIVE)
                    onTap(direction)
                },
            ),
    ) {
        Icon(
            painterResource(if (positive) R.drawable.ic_add else R.drawable.ic_remove),
            contentDescription = stringResource(if (positive) R.string.impulse_positive else R.string.impulse_negative),
            tint = content,
            modifier = Modifier.size(28.dp),
        )
    }
}

@Preview
@Composable
private fun ImpulsesPreview() {
    IronHabitsTheme {
        ImpulsesContent(
            ImpulsesUiState(
                loading = false,
                items = listOf(
                    ImpulseCardUi(1, "Beber agua", ImpulsePolarity.POSITIVE_ONLY, DailyImpulseCount(3, 0), DailyImpulseCount(15, 0), 6.5),
                    ImpulseCardUi(2, "Comida basura", ImpulsePolarity.NEGATIVE_ONLY, DailyImpulseCount(0, 1), DailyImpulseCount(0, 4), -12.0),
                    ImpulseCardUi(3, "Pantallas vs lectura", ImpulsePolarity.BIDIRECTIONAL, DailyImpulseCount(1, 1), DailyImpulseCount(5, 6), 0.0),
                ),
            ),
            onTap = { _, _ -> }, onUndo = { _, _ -> }, onEdit = {}, onReorder = {},
        )
    }
}
