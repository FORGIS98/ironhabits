package com.forgis.ironhabits.ui.routines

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

enum class RoutinesView(@StringRes val label: Int) {
    TODAY(R.string.routines_view_today),
    WEEKLY(R.string.routines_view_weekly),
}

@Composable
fun RoutinesScreen(modifier: Modifier = Modifier) {
    var view by rememberSaveable { mutableStateOf(RoutinesView.TODAY) }
    SegmentedScreen(
        views = RoutinesView.entries,
        selected = view,
        label = { stringResource(it.label) },
        onSelect = { view = it },
        modifier = modifier,
    ) {
        // Both views share the same empty state until routines exist.
        EmptyState(
            icon = R.drawable.ic_checklist,
            title = stringResource(R.string.routines_empty_title),
            body = stringResource(R.string.routines_empty_body),
        )
    }
}
