package com.forgis.ironhabits.ui.analytics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.forgis.ironhabits.R
import com.forgis.ironhabits.domain.impulse.ImpulseScoreLevel
import com.forgis.ironhabits.ui.components.EmptyState
import com.forgis.ironhabits.ui.components.IronCard
import com.forgis.ironhabits.ui.components.IronSegmentedControl
import com.forgis.ironhabits.ui.format.Formats
import com.forgis.ironhabits.ui.theme.IronPalette
import com.forgis.ironhabits.ui.theme.SemanticColors

@Composable
fun ImpulseTrendView(viewModel: ImpulseTrendViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    if (state.loading) return
    if (state.habits.isEmpty()) {
        EmptyState(
            icon = R.drawable.ic_monitoring,
            title = stringResource(R.string.analytics_impulses_empty_title),
            body = stringResource(R.string.analytics_impulses_empty_body),
        )
        return
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
    ) {
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(state.habits, key = { it.id }) { habit ->
                FilterChip(
                    selected = habit.id == state.selectedId,
                    onClick = { viewModel.selectHabit(habit.id) },
                    label = { Text(habit.name) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                )
            }
        }
        IronSegmentedControl(
            options = TrendRange.entries.map { stringResource(it.label) },
            selectedIndex = TrendRange.entries.indexOf(state.range),
            onSelect = { viewModel.selectRange(TrendRange.entries[it]) },
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        IronCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Column(Modifier.padding(16.dp)) {
                ScoreChart(state.points)
                StatusLegend(
                    ImpulseLevelLabels.map { (level, label) -> SemanticColors.levelColor(level) to label },
                    Modifier.padding(top = 12.dp),
                )
            }
        }
        state.stats?.let { stats ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(horizontal = 16.dp)) {
                StatTile(stringResource(R.string.analytics_trend_current), Formats.signedScore(stats.current), SemanticColors.scoreColor(stats.current), Modifier.weight(1f))
                StatTile(stringResource(R.string.analytics_trend_change), Formats.signedScore(stats.change), signColor(stats.change), Modifier.weight(1f))
                StatTile(stringResource(R.string.analytics_trend_positive_share), Formats.percent(stats.positiveShare), null, Modifier.weight(1f))
            }
        }
    }
}

private val ImpulseLevelLabels = listOf(
    ImpulseScoreLevel.BRIGHT_BLUE to R.string.legend_impulse_bright_blue,
    ImpulseScoreLevel.LIGHT_BLUE to R.string.legend_impulse_light_blue,
    ImpulseScoreLevel.GREEN to R.string.legend_impulse_green,
    ImpulseScoreLevel.YELLOW to R.string.legend_impulse_yellow,
    ImpulseScoreLevel.ORANGE to R.string.legend_impulse_orange,
    ImpulseScoreLevel.RED to R.string.legend_impulse_red,
    ImpulseScoreLevel.DARK_RED to R.string.legend_impulse_dark_red,
)

/** Solid green / red by sign of a change. */
private fun signColor(value: Double): Color? = when {
    value >= 0.005 -> IronPalette.ScorePositive
    value <= -0.005 -> IronPalette.ScoreNegative
    else -> null
}

@Composable
private fun StatTile(label: String, value: String, accent: Color?, modifier: Modifier = Modifier) {
    IronCard(modifier) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                value,
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                color = accent ?: MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
