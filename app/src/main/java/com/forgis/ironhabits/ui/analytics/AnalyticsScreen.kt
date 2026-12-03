package com.forgis.ironhabits.ui.analytics

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.forgis.ironhabits.R
import com.forgis.ironhabits.ui.components.SegmentedScreen

enum class AnalyticsView(@StringRes val label: Int) {
    IMPULSES(R.string.analytics_view_impulses),
    HEATMAPS(R.string.analytics_view_heatmaps),
    CALENDAR(R.string.analytics_view_calendar),
}

@Composable
fun AnalyticsScreen(modifier: Modifier = Modifier) {
    var view by rememberSaveable { mutableStateOf(AnalyticsView.IMPULSES) }
    SegmentedScreen(
        views = AnalyticsView.entries,
        selected = view,
        label = { stringResource(it.label) },
        onSelect = { view = it },
        modifier = modifier,
    ) { current ->
        when (current) {
            AnalyticsView.IMPULSES -> ImpulseTrendView()
            AnalyticsView.HEATMAPS -> HeatmapsView()
            AnalyticsView.CALENDAR -> CalendarView()
        }
    }
}
