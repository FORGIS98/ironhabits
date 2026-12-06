package com.forgis.ironhabits.ui.theme

import androidx.compose.ui.graphics.Color
import com.forgis.ironhabits.domain.impulse.ImpulseScoreLevel
import com.forgis.ironhabits.domain.routine.DayAggregate
import com.forgis.ironhabits.domain.routine.DayStatus

/** Domain value → colour mappings shared by cards, charts, heatmaps and the calendar. */
object SemanticColors {

    val Completed = IronPalette.ScorePositive
    val Partial = IronPalette.Amber
    val Failed = IronPalette.ScoreNegative
    val Pending = IronPalette.SurfaceHighest
    val NotApplicable = IronPalette.SurfaceHigh

    /** Colour of an impulse score: one solid colour per [ImpulseScoreLevel] band. */
    fun scoreColor(score: Double): Color = levelColor(ImpulseScoreLevel.of(score))

    fun levelColor(level: ImpulseScoreLevel): Color = when (level) {
        ImpulseScoreLevel.DARK_RED -> IronPalette.ImpulseDarkRed
        ImpulseScoreLevel.RED -> IronPalette.ImpulseRed
        ImpulseScoreLevel.ORANGE -> IronPalette.ImpulseOrange
        ImpulseScoreLevel.YELLOW -> IronPalette.ImpulseYellow
        ImpulseScoreLevel.GREEN -> IronPalette.ImpulseGreen
        ImpulseScoreLevel.LIGHT_BLUE -> IronPalette.ImpulseLightBlue
        ImpulseScoreLevel.BRIGHT_BLUE -> IronPalette.ImpulseBrightBlue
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
