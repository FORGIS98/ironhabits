package com.forgis.ironhabits.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.forgis.ironhabits.ui.haptics.HapticEvent
import com.forgis.ironhabits.ui.haptics.LocalHaptics
import com.forgis.ironhabits.ui.theme.IronHabitsTheme

private val TrackShape = RoundedCornerShape(12.dp)
private val ThumbShape = RoundedCornerShape(9.dp)

/** Minimal pill-style segmented selector used for the sub-views of Rutinas and Análisis. */
@Composable
fun IronSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHaptics.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp)
            .clip(TrackShape)
            .background(colors.surfaceContainer)
            .border(1.dp, colors.outlineVariant, TrackShape)
            .padding(3.dp)
            .selectableGroup(),
    ) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            val thumb by animateColorAsState(
                if (selected) colors.surfaceContainerHighest else colors.surfaceContainer,
                tween(160),
                label = "segmentThumb",
            )
            val text by animateColorAsState(
                when {
                    !enabled && !selected -> colors.outline
                    selected -> colors.onSurface
                    else -> colors.onSurfaceVariant
                },
                tween(160),
                label = "segmentText",
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(ThumbShape)
                    .background(thumb)
                    .selectable(selected = selected, enabled = enabled, role = Role.Tab) {
                        if (!selected) {
                            haptics.perform(HapticEvent.SELECTION)
                            onSelect(index)
                        }
                    },
            ) {
                Text(
                    text = label,
                    color = text,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Preview
@Composable
private fun SegmentedPreview() {
    IronHabitsTheme {
        IronSegmentedControl(listOf("Impulsos", "Heatmaps", "Calendario"), 1, {}, Modifier.padding(16.dp))
    }
}
