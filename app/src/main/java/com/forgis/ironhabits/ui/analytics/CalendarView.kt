package com.forgis.ironhabits.ui.analytics

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.forgis.ironhabits.R
import com.forgis.ironhabits.domain.routine.DayAggregate
import com.forgis.ironhabits.domain.routine.DayRequirement
import com.forgis.ironhabits.domain.routine.DayStatus
import com.forgis.ironhabits.ui.components.EmptyState
import com.forgis.ironhabits.ui.components.IronCard
import com.forgis.ironhabits.ui.format.Formats
import com.forgis.ironhabits.ui.format.routineProgressText
import com.forgis.ironhabits.ui.theme.SemanticColors
import java.time.format.DateTimeFormatter

private val MonthTitle: DateTimeFormatter = DateTimeFormatter.ofPattern("LLLL yyyy", Formats.Locale)
private val DayTitle: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", Formats.Locale)

@Composable
fun CalendarView(viewModel: CalendarViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    if (state.loading) return
    if (!state.hasRoutines) {
        EmptyState(
            icon = R.drawable.ic_monitoring,
            title = stringResource(R.string.analytics_calendar_empty_title),
            body = stringResource(R.string.analytics_calendar_empty_body),
        )
        return
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
    ) {
        IronCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MonthHeader(state, viewModel::previousMonth, viewModel::nextMonth)
                MonthGrid(state.cells, onSelect = viewModel::selectDay)
            }
        }
        Text(
            stringResource(R.string.calendar_summary, state.summary.completed, state.summary.partial, state.summary.failed),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        StatusLegend(
            listOf(
                SemanticColors.aggregateColor(DayAggregate.ALL_COMPLETED) to R.string.legend_all_completed,
                SemanticColors.aggregateColor(DayAggregate.PARTIAL) to R.string.legend_partial,
                SemanticColors.aggregateColor(DayAggregate.FAILED) to R.string.legend_failed,
                SemanticColors.aggregateColor(DayAggregate.IN_PROGRESS) to R.string.legend_in_progress,
                SemanticColors.aggregateColor(DayAggregate.NONE) to R.string.legend_none,
            ),
        )
    }

    state.detail?.let { detail ->
        DayDetailSheet(
            detail,
            onDismiss = viewModel::dismissDay,
            onToggleGrace = { viewModel.setGrace(detail.date, !detail.isGrace) },
        )
    }
}

@Composable
private fun MonthHeader(state: CalendarUiState, onPrevious: () -> Unit, onNext: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onPrevious, enabled = state.canGoPrevious) {
            Icon(painterResource(R.drawable.ic_expand_more), stringResource(R.string.calendar_previous_month), Modifier.rotate(90f))
        }
        Text(
            state.month.format(MonthTitle).replaceFirstChar { it.titlecase(Formats.Locale) },
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onNext, enabled = state.canGoNext) {
            Icon(painterResource(R.drawable.ic_expand_more), stringResource(R.string.calendar_next_month), Modifier.rotate(-90f))
        }
    }
}

@Composable
private fun MonthGrid(cells: List<CalendarDayUi?>, onSelect: (java.time.LocalDate) -> Unit) {
    val initials = stringArrayResource(R.array.weekday_initials)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            initials.forEach {
                Text(
                    it,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        cells.chunked(7).forEach { week ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (i in 0 until 7) {
                    val cell = week.getOrNull(i)
                    if (cell == null) Spacer(Modifier.weight(1f)) else DayCell(cell, onSelect, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun DayCell(cell: CalendarDayUi, onSelect: (java.time.LocalDate) -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val future = cell.aggregate == null
    val fill = cell.aggregate?.let(SemanticColors::aggregateColor) ?: Color.Transparent
    val label = cell.aggregate?.let { stringResource(aggregateLabel(it)) }.orEmpty()
    val description = "${cell.date.format(Formats.LongDate)} $label"
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .aspectRatio(1f)
            .clip(MaterialTheme.shapes.small)
            .background(fill)
            .border(
                width = if (cell.isToday) 1.5.dp else 1.dp,
                color = when {
                    cell.isToday -> colors.primary
                    future -> colors.outlineVariant
                    else -> Color.Transparent
                },
                shape = MaterialTheme.shapes.small,
            )
            .clickable(enabled = !future, role = Role.Button) { onSelect(cell.date) }
            .semantics { contentDescription = description },
    ) {
        Text(
            cell.date.dayOfMonth.toString(),
            style = MaterialTheme.typography.labelMedium,
            color = if (future) colors.outline else SemanticColors.contentOn(fill),
        )
        if (cell.isGrace) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 4.dp)
                    .size(4.dp)
                    .background(colors.primary, CircleShape),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DayDetailSheet(detail: DayDetail, onDismiss: () -> Unit, onToggleGrace: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = colors.surfaceContainerHigh) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
        ) {
            Column {
                Text(
                    detail.date.format(DayTitle).replaceFirstChar { it.titlecase(Formats.Locale) },
                    style = MaterialTheme.typography.titleLarge,
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusDot(SemanticColors.aggregateColor(detail.aggregate))
                    Text(stringResource(aggregateLabel(detail.aggregate)), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                }
            }
            if (detail.isGrace) {
                Text(stringResource(R.string.calendar_day_grace), style = MaterialTheme.typography.bodyMedium, color = colors.primary)
            }
            SectionTitle(stringResource(R.string.calendar_day_routines))
            if (detail.items.isEmpty()) {
                Text(stringResource(R.string.calendar_day_no_routines), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
            detail.items.forEach { item ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatusDot(SemanticColors.statusColor(item.result.status))
                    Column(Modifier.weight(1f)) {
                        Text(item.routine.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val optional = item.result.requirement != DayRequirement.REQUIRED
                        Text(
                            buildString {
                                append(routineProgressText(item.routine, item.result.value))
                                append(" · ")
                                append(stringResource(statusLabel(item.result.status)))
                                if (optional) append(" ").append(stringResource(R.string.calendar_day_optional))
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
            }
            OutlinedButton(onClick = onToggleGrace, modifier = Modifier.fillMaxWidth()) {
                Icon(painterResource(R.drawable.ic_event_busy), contentDescription = null, modifier = Modifier.size(18.dp))
                Text(
                    stringResource(if (detail.isGrace) R.string.calendar_unmark_grace else R.string.calendar_mark_grace),
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            if (detail.impulses.isNotEmpty()) {
                HorizontalDivider(color = colors.outlineVariant)
                SectionTitle(stringResource(R.string.calendar_day_impulses))
                detail.impulses.forEach { (name, count) ->
                    Row {
                        Text(name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Text("+${count.positive}  −${count.negative}", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text.uppercase(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun StatusDot(color: Color) {
    Box(
        Modifier
            .size(12.dp)
            .background(color, CircleShape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
    )
}

private fun aggregateLabel(aggregate: DayAggregate): Int = when (aggregate) {
    DayAggregate.ALL_COMPLETED -> R.string.legend_all_completed
    DayAggregate.PARTIAL -> R.string.legend_partial
    DayAggregate.FAILED -> R.string.legend_failed
    DayAggregate.IN_PROGRESS -> R.string.legend_in_progress
    DayAggregate.NONE -> R.string.legend_none
}

private fun statusLabel(status: DayStatus): Int = when (status) {
    DayStatus.COMPLETED -> R.string.day_status_completed
    DayStatus.PARTIAL -> R.string.day_status_partial
    DayStatus.FAILED -> R.string.day_status_failed
    DayStatus.PENDING -> R.string.day_status_pending
    DayStatus.NOT_APPLICABLE -> R.string.day_status_not_applicable
}
