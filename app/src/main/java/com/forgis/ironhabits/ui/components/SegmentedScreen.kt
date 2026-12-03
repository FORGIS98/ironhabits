package com.forgis.ironhabits.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Tab body with a segmented selector pinned on top and cross-faded sub-views below.
 * The caller owns the selection state (typically `rememberSaveable`), so it survives tab switches.
 */
@Composable
fun <T : Enum<T>> SegmentedScreen(
    views: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (T) -> Unit,
) {
    Column(modifier.fillMaxSize()) {
        IronSegmentedControl(
            options = views.map { label(it) },
            selectedIndex = views.indexOf(selected),
            onSelect = { onSelect(views[it]) },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        AnimatedContent(
            targetState = selected,
            transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) },
            label = "segmentedContent",
            modifier = Modifier.fillMaxSize(),
        ) { view -> content(view) }
    }
}
