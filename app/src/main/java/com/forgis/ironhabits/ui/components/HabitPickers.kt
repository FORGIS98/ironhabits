package com.forgis.ironhabits.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IconPickerGrid(
    selectedIcon: String,
    onIconSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        ICON_NAMES.forEach { name ->
            FilterChip(
                selected = selectedIcon == name,
                onClick = { onIconSelected(name) },
                label = { Icon(iconVector(name), contentDescription = name) }
            )
        }
    }
}

@Composable
fun ColorPickerRow(
    selectedColorHex: Long,
    onColorSelected: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ACCENT_COLORS.forEach { color ->
            FilterChip(
                selected = selectedColorHex == color,
                onClick = { onColorSelected(color) },
                label = {
                    Icon(
                        Icons.Default.Favorite,
                        contentDescription = null,
                        tint = Color(color.toInt()),
                        modifier = Modifier.size(18.dp)
                    )
                },
                shape = CircleShape
            )
        }
    }
}

private val ICON_NAMES = listOf("Favorite", "FitnessCenter", "MenuBook", "WaterDrop", "Spa", "Check")
private val ACCENT_COLORS = listOf(
    0xFF4CAF50L,
    0xFF42A5F5L,
    0xFFFFB74DL,
    0xFFBA68C8L,
    0xFFEF5350L,
    0xFF26A69AL
)

private fun iconVector(name: String): ImageVector = when (name) {
    "FitnessCenter" -> Icons.Default.FitnessCenter
    "MenuBook" -> Icons.AutoMirrored.Filled.MenuBook
    "WaterDrop" -> Icons.Default.WaterDrop
    "Spa" -> Icons.Default.Spa
    "Check" -> Icons.Default.Check
    else -> Icons.Default.Favorite
}
