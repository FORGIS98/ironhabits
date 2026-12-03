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
import com.forgis.ironhabits.ui.components.EmptyState
import com.forgis.ironhabits.ui.components.SegmentedScreen

enum class AnalyticsView(
    @StringRes val label: Int,
    @StringRes val emptyTitle: Int,
    @StringRes val emptyBody: Int,
) {
    IMPULSES(R.string.analytics_view_impulses, R.string.analytics_impulses_empty_title, R.string.analytics_impulses_empty_body),
    HEATMAPS(R.string.analytics_view_heatmaps, R.string.analytics_heatmaps_empty_title, R.string.analytics_heatmaps_empty_body),
    CALENDAR(R.string.analytics_view_calendar, R.string.analytics_calendar_empty_title, R.string.analytics_calendar_empty_body),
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
        EmptyState(
            icon = R.drawable.ic_monitoring,
            title = stringResource(current.emptyTitle),
            body = stringResource(current.emptyBody),
        )
    }
}
