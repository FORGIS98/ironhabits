package com.forgis.ironhabits.ui.routines

import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.forgis.ironhabits.R
import com.forgis.ironhabits.domain.routine.DayRequirement
import com.forgis.ironhabits.domain.routine.DayStatus
import com.forgis.ironhabits.domain.routine.MeasureType
import com.forgis.ironhabits.domain.routine.Routine
import com.forgis.ironhabits.domain.routine.RoutineDayResult
import com.forgis.ironhabits.ui.components.EmptyState
import com.forgis.ironhabits.ui.components.IronCard
import com.forgis.ironhabits.ui.components.ReorderableListState
import com.forgis.ironhabits.ui.components.longPressToReorder
import com.forgis.ironhabits.ui.components.moved
import com.forgis.ironhabits.ui.components.rememberReorderableListState
import com.forgis.ironhabits.ui.components.reorderableItem
import com.forgis.ironhabits.ui.components.SegmentedScreen
import com.forgis.ironhabits.ui.format.Formats
import com.forgis.ironhabits.ui.format.routineProgressText
import com.forgis.ironhabits.ui.haptics.LocalHaptics
import com.forgis.ironhabits.ui.theme.SemanticColors
import java.time.LocalDate
import java.time.temporal.ChronoUnit

enum class RoutinesView(@StringRes val label: Int) {
    TODAY(R.string.routines_view_today),
    WEEKLY(R.string.routines_view_weekly),
}

@Composable
fun RoutinesScreen(
    onEdit: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RoutinesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val haptics = LocalHaptics.current
    LaunchedEffect(viewModel) { viewModel.haptics.collect(haptics::perform) }

    var view by rememberSaveable { mutableStateOf(RoutinesView.TODAY) }
    // Entry sheet target, kept as primitives so it survives configuration changes.
    var entryRoutineId by rememberSaveable { mutableLongStateOf(NONE) }
    var entryEpochDay by rememberSaveable { mutableLongStateOf(0L) }

    val openEntry: (Routine, LocalDate) -> Unit = { routine, date ->
        if (routine.measureType == MeasureType.BOOLEAN) {
            viewModel.toggleBoolean(routine, date)
        } else {
            entryRoutineId = routine.id
            entryEpochDay = date.toEpochDay()
        }
    }

    if (state.loading) return
    if (state.isEmpty) {
        EmptyState(
            icon = R.drawable.ic_checklist,
            title = stringResource(R.string.routines_empty_title),
            body = stringResource(R.string.routines_empty_body),
            modifier = modifier,
        )
        return
    }

    SegmentedScreen(
        views = RoutinesView.entries,
        selected = view,
        label = { stringResource(it.label) },
        onSelect = { view = it },
        modifier = modifier,
    ) { current ->
        when (current) {
            RoutinesView.TODAY -> TodayView(
                state = state,
                onLog = { openEntry(it, state.today!!) },
                onEdit = onEdit,
                onReorder = viewModel::reorder,
            )
            RoutinesView.WEEKLY -> WeeklyView(state = state, onCell = openEntry, onEdit = onEdit, onReorder = viewModel::reorder)
        }
    }

    val entryRoutine = state.week.firstOrNull { it.routine.id == entryRoutineId }?.routine
    if (entryRoutine != null) {
        val date = LocalDate.ofEpochDay(entryEpochDay)
        RoutineEntrySheet(
            routine = entryRoutine,
            date = date,
            today = state.today!!,
            currentValue = state.valueOf(entryRoutine.id, date),
            onDismiss = { entryRoutineId = NONE },
            onSave = { value ->
                entryRoutineId = NONE
                viewModel.setValue(entryRoutine, date, value)
            },
        )
    }
}

private const val NONE = -1L

// --- Hoy ------------------------------------------------------------------------------------------

@Composable
private fun TodayView(
    state: RoutinesUiState,
    onLog: (Routine) -> Unit,
    onEdit: (Long) -> Unit,
    onReorder: (List<Long>) -> Unit,
) {
    var optionalExpanded by rememberSaveable { mutableStateOf(false) }
    var upcomingExpanded by rememberSaveable { mutableStateOf(false) }
    // Local copies reordered live while dragging; persisted on drop, reset whenever the data changes.
    val due = remember(state.due) { mutableStateOf(state.due) }
    val optional = remember(state.optional) { mutableStateOf(state.optional) }
    val listState = rememberLazyListState()
    val reorder = rememberReorderableListState(listState)
    val actions = TodayActions(onLog, onEdit, onReorder)
    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (state.isGraceDay) {
            item(key = "grace") { InfoBanner(stringResource(R.string.routines_grace_day_banner)) }
        }
        if (state.due.isEmpty()) {
            item(key = "clear") {
                InfoBanner(
                    stringResource(R.string.routines_today_all_clear),
                    stringResource(R.string.routines_today_all_clear_body).takeIf { state.optional.isNotEmpty() },
                )
            }
        }
        todayItems(due, state.today!!, dimmed = false, reorder, actions)
        if (state.optional.isNotEmpty()) {
            item(key = "optionalHeader") {
                SectionHeader(
                    stringResource(R.string.routines_optional_section, state.optional.size),
                    expanded = optionalExpanded,
                    onToggle = { optionalExpanded = !optionalExpanded },
                )
            }
            if (optionalExpanded) todayItems(optional, state.today, dimmed = true, reorder, actions)
        }
        if (state.upcoming.isNotEmpty()) {
            item(key = "upcomingHeader") {
                SectionHeader(
                    stringResource(R.string.routines_upcoming_section, state.upcoming.size),
                    expanded = upcomingExpanded,
                    onToggle = { upcomingExpanded = !upcomingExpanded },
                )
            }
            if (upcomingExpanded) {
                items(state.upcoming, key = { "upcoming-${it.id}" }) { routine ->
                    UpcomingRoutineCard(routine, state.today, onEdit = { onEdit(routine.id) }, Modifier.animateItem())
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, expanded: Boolean, onToggle: () -> Unit) {
    val rotation by animateFloatAsState(if (expanded) 0f else -90f, label = "chevron")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onToggle)
            .padding(vertical = 12.dp, horizontal = 4.dp),
    ) {
        Text(
            title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Icon(
            painterResource(R.drawable.ic_expand_more),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.graphicsLayer { rotationZ = rotation },
        )
    }
}

/** A routine that has not started yet: nothing to log, tap to edit (or reschedule) it. */
@Composable
private fun UpcomingRoutineCard(routine: Routine, today: LocalDate, onEdit: () -> Unit, modifier: Modifier = Modifier) {
    IronCard(modifier.fillMaxWidth().alpha(0.75f)) {
        Column(
            Modifier
                .fillMaxWidth()
                .clickable(onClickLabel = stringResource(R.string.action_edit), onClick = onEdit)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Text(routine.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                startsText(routine.startDate, today),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

@Composable
private fun startsText(start: LocalDate, today: LocalDate): String {
    val days = ChronoUnit.DAYS.between(today, start)
    return when {
        days == 1L -> stringResource(R.string.routine_starts_tomorrow)
        days in 2..6 -> pluralStringResource(R.plurals.routine_starts_in, days.toInt(), days.toInt())
        else -> stringResource(R.string.routine_starts_on, start.format(Formats.DayMonthYear))
    }
}

private class TodayActions(
    val onLog: (Routine) -> Unit,
    val onEdit: (Long) -> Unit,
    val onReorder: (List<Long>) -> Unit,
)

private fun todayKey(item: RoutineTodayUi): Any = "today-${item.routine.id}"

private fun LazyListScope.todayItems(
    section: MutableState<List<RoutineTodayUi>>,
    today: LocalDate,
    dimmed: Boolean,
    reorder: ReorderableListState,
    actions: TodayActions,
) {
    val keys = section.value.map(::todayKey)
    items(section.value, key = ::todayKey) { item ->
        RoutineTodayCard(
            item = item,
            today = today,
            dimmed = dimmed,
            onLog = { actions.onLog(item.routine) },
            onEdit = { actions.onEdit(item.routine.id) },
            modifier = reorderableItem(reorder, todayKey(item)).longPressToReorder(
                state = reorder,
                key = todayKey(item),
                groupKeys = keys,
                onMove = { from, to -> section.value = section.value.moved(from, to) },
                onDrop = { actions.onReorder(section.value.map { it.routine.id }) },
            ),
        )
    }
}

@Composable
private fun RoutineTodayCard(
    item: RoutineTodayUi,
    today: LocalDate,
    dimmed: Boolean,
    onLog: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val routine = item.routine
    val status = item.result.status
    val barColor by animateColorAsState(progressColor(status, colors.primary), label = "routineProgress")
    val progress by animateFloatAsState(item.result.ratio.toFloat().coerceIn(0f, 1f), label = "routineRatio")
    IronCard(modifier.fillMaxWidth().alpha(if (dimmed && status != DayStatus.COMPLETED) 0.75f else 1f)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clickable(onClickLabel = stringResource(R.string.action_edit), onClick = onEdit)
                .padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 14.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(routine.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    secondaryLine(item, today),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
                if (routine.measureType != MeasureType.BOOLEAN) {
                    LinearProgressIndicator(
                        progress = { progress },
                        color = barColor,
                        trackColor = colors.surfaceContainerHighest,
                        strokeCap = StrokeCap.Round,
                        gapSize = 0.dp,
                        drawStopIndicator = {},
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp).height(5.dp),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            RoutineActionButton(routine, status, onLog)
        }
    }
}

@Composable
private fun secondaryLine(item: RoutineTodayUi, today: LocalDate): String {
    val progress = routineProgressText(item.routine, item.result.value)
    val next = item.nextDue
    if (item.result.requirement == DayRequirement.REQUIRED || item.result.status == DayStatus.COMPLETED || next == null) {
        return progress
    }
    val days = ChronoUnit.DAYS.between(today, next)
    val due = when {
        days == 1L -> stringResource(R.string.routine_next_due_tomorrow)
        days in 2..6 -> pluralStringResource(R.plurals.routine_next_due_in, days.toInt(), days.toInt())
        else -> stringResource(R.string.routine_next_due_on, next.format(Formats.ShortDate))
    }
    return if (item.routine.measureType == MeasureType.BOOLEAN) due else "$progress · $due"
}

@Composable
private fun RoutineActionButton(routine: Routine, status: DayStatus, onAction: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val done = status == DayStatus.COMPLETED
    when (routine.measureType) {
        MeasureType.BOOLEAN -> {
            val background by animateColorAsState(if (done) SemanticColors.Completed else Color.Transparent, label = "check")
            IconButton(onClick = onAction) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(background)
                        .border(2.dp, if (done) SemanticColors.Completed else colors.outline, CircleShape),
                ) {
                    Icon(
                        painterResource(R.drawable.ic_check),
                        contentDescription = stringResource(if (done) R.string.routine_unmark_done else R.string.routine_mark_done),
                        tint = if (done) colors.onSurface else colors.outline,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
        MeasureType.DURATION -> ProgressIconButton(done, onAction) {
            Icon(painterResource(R.drawable.ic_play_arrow), stringResource(R.string.routine_add_progress))
        }
        MeasureType.QUANTITY -> ProgressIconButton(done, onAction) {
            Icon(painterResource(R.drawable.ic_add), stringResource(R.string.routine_add_progress))
        }
    }
}

/** Tonal button that turns green once the target is reached; it stays usable to edit the progress. */
@Composable
private fun ProgressIconButton(done: Boolean, onClick: () -> Unit, icon: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val container by animateColorAsState(
        if (done) SemanticColors.Completed else colors.secondaryContainer,
        label = "progressButton",
    )
    FilledTonalIconButton(
        onClick = onClick,
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = container,
            contentColor = if (done) colors.onSurface else colors.onSecondaryContainer,
        ),
        content = icon,
    )
}

@Composable
private fun InfoBanner(title: String, body: String? = null) {
    IronCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            if (body != null) {
                Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private fun progressColor(status: DayStatus, accent: Color): Color = when (status) {
    DayStatus.COMPLETED, DayStatus.PARTIAL, DayStatus.FAILED -> SemanticColors.statusColor(status)
    DayStatus.PENDING, DayStatus.NOT_APPLICABLE -> accent
}

// --- Semanal --------------------------------------------------------------------------------------

@Composable
private fun WeeklyView(
    state: RoutinesUiState,
    onCell: (Routine, LocalDate) -> Unit,
    onEdit: (Long) -> Unit,
    onReorder: (List<Long>) -> Unit,
) {
    val initials = stringArrayResource(R.array.weekday_initials)
    var week by remember(state.week) { mutableStateOf(state.week) }
    val listState = rememberLazyListState()
    val reorder = rememberReorderableListState(listState)
    val keys = week.map { weekKey(it) }
    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(week, key = ::weekKey) { row ->
            val key = weekKey(row)
            val cardModifier = reorderableItem(reorder, key).longPressToReorder(
                state = reorder,
                key = key,
                groupKeys = keys,
                onMove = { from, to -> week = week.moved(from, to) },
                onDrop = { onReorder(week.map { it.routine.id }) },
            )
            IronCard(cardModifier.fillMaxWidth()) {
                Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 14.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.small)
                            .clickable(onClickLabel = stringResource(R.string.action_edit)) { onEdit(row.routine.id) }
                            .padding(horizontal = 4.dp, vertical = 10.dp),
                    ) {
                        Text(
                            row.routine.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            if (row.routine.startDate > state.today!!) {
                                startsText(row.routine.startDate, state.today)
                            } else {
                                "${row.completedCount}/${row.requiredCount}"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.days.forEach { day ->
                            WeekCell(
                                day = day,
                                initial = initials[day.date.dayOfWeek.value - 1],
                                isToday = day.date == state.today,
                                onClick = { onCell(row.routine, day.date) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun weekKey(row: RoutineWeekUi): Any = "week-${row.routine.id}"

@Composable
private fun WeekCell(
    day: RoutineDayResult,
    initial: String,
    isToday: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val enabled = day.requirement != DayRequirement.BEFORE_START
    val fill by animateColorAsState(SemanticColors.statusColor(day.status), label = "weekCell")
    val statusLabel = stringResource(statusLabel(day.status))
    val description = stringResource(R.string.routine_week_cell, day.date.format(Formats.ShortDate), statusLabel)
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
        Text(
            initial,
            style = MaterialTheme.typography.labelSmall,
            color = if (isToday) colors.primary else colors.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(MaterialTheme.shapes.small)
                .background(fill)
                .then(if (isToday) Modifier.border(1.5.dp, colors.primary, MaterialTheme.shapes.small) else Modifier)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .semantics { contentDescription = description }
                .alpha(if (enabled) 1f else 0.35f),
        ) {
            Text(
                day.date.dayOfMonth.toString(),
                style = MaterialTheme.typography.labelMedium,
                color = SemanticColors.contentOn(fill),
            )
        }
    }
}

private fun statusLabel(status: DayStatus): Int = when (status) {
    DayStatus.COMPLETED -> R.string.day_status_completed
    DayStatus.PARTIAL -> R.string.day_status_partial
    DayStatus.FAILED -> R.string.day_status_failed
    DayStatus.PENDING -> R.string.day_status_pending
    DayStatus.NOT_APPLICABLE -> R.string.day_status_not_applicable
}
