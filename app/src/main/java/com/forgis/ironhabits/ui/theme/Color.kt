package com.forgis.ironhabits.ui.theme

import androidx.compose.ui.graphics.Color

/** Raw palette. Composables should prefer `MaterialTheme.colorScheme` or [SemanticColors]. */
object IronPalette {
    // Surfaces (OLED / charcoal)
    val Background = Color(0xFF121216)
    val SurfaceLowest = Color(0xFF0E0E11)
    val SurfaceLow = Color(0xFF17171C)
    val Surface = Color(0xFF1C1C22)
    val SurfaceHigh = Color(0xFF23232A)
    val SurfaceHighest = Color(0xFF2A2A32)
    val Border = Color(0xFF2A2A34)
    val BorderStrong = Color(0xFF3A3A46)

    // Text
    val TextPrimary = Color(0xFFECECF1)
    val TextSecondary = Color(0xFF9D9DAB)
    val TextTertiary = Color(0xFF6B6B79)

    // Accent (lavender)
    val Accent = Color(0xFFB8A1FF)
    val OnAccent = Color(0xFF1E1433)
    val AccentContainer = Color(0xFF2D2545)
    val OnAccentContainer = Color(0xFFE2D8FF)

    // Score gradient endpoints (impulses) and routine completed/failed — vivid so they pop on the dark background
    val ScoreNegative = Color(0xFFFF2D3D)
    val ScoreNeutral = Color(0xFF3A3A44)
    val ScorePositive = Color(0xFF1FF08A)

    // Status
    val Amber = Color(0xFFFFB020)
    val Error = Color(0xFFFF7A7A)
    val OnError = Color(0xFF3A0B0B)
}
