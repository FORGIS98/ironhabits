package com.forgis.ironhabits.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    primary = HabitAccent,
    secondary = HabitMuted,
    tertiary = HabitAmber,
    background = HabitBackground,
    surface = HabitSurface,
    surfaceVariant = HabitNeutral,
    outline = HabitBorder,
    outlineVariant = HabitBorder,
    onPrimary = HabitBackground,
    onSecondary = HabitBackground,
    onTertiary = HabitText,
    onBackground = HabitText,
    onSurface = HabitText,
    onSurfaceVariant = HabitMuted
)

@Composable
fun IronhabitsTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography = Typography,
        content = content
    )
}