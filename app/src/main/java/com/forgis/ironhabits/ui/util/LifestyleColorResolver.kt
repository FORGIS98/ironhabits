package com.forgis.ironhabits.ui.util

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import kotlin.math.pow

fun resolveLifestyleCardColor(todayCount: Int): Color {
    val baseSurface = Color(0xFF1B1E24)
    val maxGreen = Color(0xFF1B5E20)
    if (todayCount <= 0) return baseSurface
    val intensity = (1f - 0.75f.pow(todayCount)).coerceIn(0f, 1f)
    return lerp(baseSurface, maxGreen, intensity)
}
