package com.forgis.ironhabits.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.forgis.ironhabits.ui.haptics.Haptics
import com.forgis.ironhabits.ui.haptics.LocalHaptics

/** Fixed dark scheme. Dynamic colour is deliberately off: the brand palette is the identity. */
private val IronColorScheme = darkColorScheme(
    primary = IronPalette.Accent,
    onPrimary = IronPalette.OnAccent,
    primaryContainer = IronPalette.AccentContainer,
    onPrimaryContainer = IronPalette.OnAccentContainer,
    inversePrimary = IronPalette.OnAccent,
    secondary = IronPalette.TextSecondary,
    onSecondary = IronPalette.Background,
    secondaryContainer = IronPalette.AccentContainer,
    onSecondaryContainer = IronPalette.OnAccentContainer,
    tertiary = IronPalette.ScorePositive,
    onTertiary = IronPalette.TextPrimary,
    background = IronPalette.Background,
    onBackground = IronPalette.TextPrimary,
    surface = IronPalette.Background,
    onSurface = IronPalette.TextPrimary,
    surfaceVariant = IronPalette.Surface,
    onSurfaceVariant = IronPalette.TextSecondary,
    surfaceTint = IronPalette.Accent,
    surfaceBright = IronPalette.SurfaceHighest,
    surfaceDim = IronPalette.Background,
    surfaceContainerLowest = IronPalette.SurfaceLowest,
    surfaceContainerLow = IronPalette.SurfaceLow,
    surfaceContainer = IronPalette.Surface,
    surfaceContainerHigh = IronPalette.SurfaceHigh,
    surfaceContainerHighest = IronPalette.SurfaceHighest,
    inverseSurface = IronPalette.TextPrimary,
    inverseOnSurface = IronPalette.Background,
    outline = IronPalette.BorderStrong,
    outlineVariant = IronPalette.Border,
    error = IronPalette.Error,
    onError = IronPalette.OnError,
    errorContainer = IronPalette.ScoreNegative,
    onErrorContainer = IronPalette.TextPrimary,
    scrim = IronPalette.SurfaceLowest,
)

@Composable
fun IronHabitsTheme(
    haptics: Haptics = Haptics.None,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalHaptics provides haptics) {
        MaterialTheme(
            colorScheme = IronColorScheme,
            typography = IronTypography,
            shapes = IronShapes,
            content = content,
        )
    }
}
