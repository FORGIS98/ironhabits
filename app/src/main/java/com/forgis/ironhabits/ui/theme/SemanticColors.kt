package com.forgis.ironhabits.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.forgis.ironhabits.domain.routine.DayAggregate
import com.forgis.ironhabits.domain.routine.DayStatus
import kotlin.math.abs
import kotlin.math.sqrt

/** Domain value → colour mappings shared by cards, charts, heatmaps and the calendar. */
object SemanticColors {

    val Completed = IronPalette.ScorePositive
    val Partial = IronPalette.Amber
    val Failed = IronPalette.ScoreNegative
    val Pending = IronPalette.SurfaceHighest
    val NotApplicable = IronPalette.SurfaceHigh

    /**
     * Continuous red ↔ grey ↔ green gradient for an EMA score in `[-1, 1]`.
     * `lerp` interpolates in Oklab, so the mid-tones stay clean instead of turning muddy.
     * The magnitude is eased (`|s|^0.5`) so even small scores pick up a clearly visible tint.
     */
    fun scoreColor(score: Double): Color {
        val s = score.coerceIn(-1.0, 1.0).toFloat()
        val t = sqrt(abs(s))
        return if (s >= 0f) {
            lerp(IronPalette.ScoreNeutral, IronPalette.ScorePositive, t)
        } else {
            lerp(IronPalette.ScoreNeutral, IronPalette.ScoreNegative, t)
        }
    }

    fun statusColor(status: DayStatus): Color = when (status) {
        DayStatus.COMPLETED -> Completed
        DayStatus.PARTIAL -> Partial
        DayStatus.FAILED -> Failed
        DayStatus.PENDING -> Pending
        DayStatus.NOT_APPLICABLE -> NotApplicable
    }

    fun aggregateColor(aggregate: DayAggregate): Color = when (aggregate) {
        DayAggregate.ALL_COMPLETED -> Completed
        DayAggregate.PARTIAL -> Partial
        DayAggregate.FAILED -> Failed
        DayAggregate.IN_PROGRESS -> Pending
        DayAggregate.NONE -> IronPalette.SurfaceLowest
    }

    /** Readable foreground for text/icons drawn on top of [background]. */
    fun contentOn(background: Color): Color =
        if (background.luminanceApprox() > 0.45f) IronPalette.OnAccent else IronPalette.TextPrimary

    private fun Color.luminanceApprox(): Float = 0.2126f * red + 0.7152f * green + 0.0722f * blue
}
