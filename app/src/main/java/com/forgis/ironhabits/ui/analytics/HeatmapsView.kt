package com.forgis.ironhabits.ui.analytics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.forgis.ironhabits.R
import com.forgis.ironhabits.domain.routine.DayStatus
import com.forgis.ironhabits.domain.routine.RoutineTimeline
import com.forgis.ironhabits.ui.components.EmptyState
import com.forgis.ironhabits.ui.components.IronCard
import com.forgis.ironhabits.ui.format.Formats
import com.forgis.ironhabits.ui.theme.IronPalette
import com.forgis.ironhabits.ui.theme.SemanticColors
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val Cell = 13.dp
private val Gap = 3.dp
private val DayLabelWidth = 16.dp
private val MonthLabelHeight = 16.dp
private const val MAX_WEEKS = 53
private val MonthFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM", Formats.Locale)

@Composable
fun HeatmapsView(viewModel: HeatmapsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val history = state.history ?: return
    // Routines that have not started yet have nothing to show.
    val timelines = history.timelines.filter { it.routine.startDate <= history.today }
    if (timelines.isEmpty()) {
        EmptyState(
            icon = R.drawable.ic_monitoring,
            title = stringResource(R.string.analytics_heatmaps_empty_title),
            body = stringResource(R.string.analytics_heatmaps_empty_body),
        )
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "legend") {
            StatusLegend(
                listOf(
                    SemanticColors.Completed to R.string.legend_completed,
                    SemanticColors.Partial to R.string.legend_partial,
                    SemanticColors.Failed to R.string.legend_failed,
                    SemanticColors.NotApplicable to R.string.legend_not_applicable,
                ),
            )
        }
        items(timelines, key = { it.routine.id }) { timeline ->
            HeatmapCard(timeline, history.today)
        }
    }
}

@Composable
private fun HeatmapCard(timeline: RoutineTimeline, today: LocalDate) {
    IronCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(timeline.routine.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val grid = HeatmapGrid.build(today, weeksThatFit(maxWidth), timeline)
                val from = grid.first().first()!!.date
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    HeatmapCanvas(grid)
                    StreakRow(timeline, HeatmapGrid.completionRate(timeline, from, today))
                }
            }
        }
    }
}

private fun weeksThatFit(width: Dp): Int =
    (((width - DayLabelWidth + Gap) / (Cell + Gap)).toInt()).coerceIn(4, MAX_WEEKS)

@Composable
private fun HeatmapCanvas(grid: List<List<HeatCell?>>) {
    val colors = MaterialTheme.colorScheme
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = colors.onSurfaceVariant)
    val dayInitials = stringArrayResource(R.array.weekday_initials)
    val completed = grid.flatten().count { it?.status == DayStatus.COMPLETED }
    val description = stringResource(R.string.heatmap_description, grid.size, completed)
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(MonthLabelHeight + (Cell + Gap) * 7)
            .semantics { contentDescription = description },
    ) {
        val cell = Cell.toPx()
        val step = cell + Gap.toPx()
        val left = DayLabelWidth.toPx()
        val top = MonthLabelHeight.toPx()
        val radius = CornerRadius(3.dp.toPx())

        listOf(0, 2, 4).forEach { row ->
            val layout = measurer.measure(dayInitials[row], labelStyle)
            drawText(layout, topLeft = Offset(0f, top + row * step + (cell - layout.size.height) / 2))
        }
        var lastMonth = -1
        grid.forEachIndexed { w, week ->
            val firstDay = week.first()?.date ?: return@forEachIndexed
            if (firstDay.monthValue != lastMonth && firstDay.dayOfMonth <= 7) {
                drawText(measurer.measure(firstDay.format(MonthFormat), labelStyle), topLeft = Offset(left + w * step, 0f))
            }
            lastMonth = firstDay.monthValue
            week.forEachIndexed { d, heat ->
                if (heat == null) return@forEachIndexed
                val color = when (val status = heat.status) {
                    null -> IronPalette.SurfaceLowest
                    DayStatus.NOT_APPLICABLE -> IronPalette.SurfaceHigh
                    else -> SemanticColors.statusColor(status)
                }
                drawRoundRect(color, Offset(left + w * step, top + d * step), Size(cell, cell), radius)
            }
        }
    }
}

@Composable
private fun StreakRow(timeline: RoutineTimeline, rate: Double?) {
    Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        Metric(stringResource(R.string.heatmap_streak_current), pluralStringResource(R.plurals.days_count, timeline.streaks.current, timeline.streaks.current))
        Metric(stringResource(R.string.heatmap_streak_best), pluralStringResource(R.plurals.days_count, timeline.streaks.best, timeline.streaks.best))
        if (rate != null) Metric(stringResource(R.string.heatmap_rate), Formats.percent(rate))
    }
}

@Composable
private fun Metric(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleSmall)
    }
}
