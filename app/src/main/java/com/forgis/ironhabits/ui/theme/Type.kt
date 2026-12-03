package com.forgis.ironhabits.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp

private val Family = FontFamily.Default

private fun style(size: Int, line: Int, weight: FontWeight, tracking: Double = 0.0) = TextStyle(
    fontFamily = Family,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = tracking.sp,
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
)

/**
 * Clear hierarchy with few weights: SemiBold for titles, Medium for labels, Normal for body.
 * Large numerals (counters, scores) use display styles with tight tracking.
 */
val IronTypography = Typography(
    displayLarge = style(52, 60, FontWeight.SemiBold, -1.0),
    displayMedium = style(40, 48, FontWeight.SemiBold, -0.8),
    displaySmall = style(32, 40, FontWeight.SemiBold, -0.5),
    headlineLarge = style(28, 36, FontWeight.SemiBold, -0.3),
    headlineMedium = style(24, 32, FontWeight.SemiBold, -0.2),
    headlineSmall = style(20, 28, FontWeight.SemiBold),
    titleLarge = style(22, 28, FontWeight.SemiBold, -0.2),
    titleMedium = style(16, 22, FontWeight.SemiBold, 0.1),
    titleSmall = style(14, 20, FontWeight.Medium, 0.1),
    bodyLarge = style(16, 24, FontWeight.Normal, 0.2),
    bodyMedium = style(14, 20, FontWeight.Normal, 0.2),
    bodySmall = style(12, 16, FontWeight.Normal, 0.3),
    labelLarge = style(14, 20, FontWeight.Medium, 0.1),
    labelMedium = style(12, 16, FontWeight.Medium, 0.4),
    labelSmall = style(11, 16, FontWeight.Medium, 0.5),
)
