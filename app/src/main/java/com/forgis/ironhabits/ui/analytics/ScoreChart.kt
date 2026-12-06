package com.forgis.ironhabits.ui.analytics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.forgis.ironhabits.domain.impulse.ImpulseScoreEngine
import com.forgis.ironhabits.domain.impulse.ImpulseScoreLevel
import com.forgis.ironhabits.ui.format.Formats
import com.forgis.ironhabits.ui.theme.SemanticColors
import kotlin.math.abs

private val LeftAxis = 30.dp
private val VerticalPad = 10.dp
private const val MAX_DOTS = 45

/** Score span of each colour level, clamped to the score range. */
private val LevelBands: List<Pair<ImpulseScoreLevel, ClosedFloatingPointRange<Double>>> = listOf(
    ImpulseScoreLevel.DARK_RED to ImpulseScoreEngine.MIN_SCORE..-20.0,
    ImpulseScoreLevel.RED to -20.0..-10.0,
    ImpulseScoreLevel.ORANGE to -10.0..-1.0,
    ImpulseScoreLevel.YELLOW to -1.0..1.0,
    ImpulseScoreLevel.GREEN to 1.0..5.0,
    ImpulseScoreLevel.LIGHT_BLUE to 5.0..10.0,
    ImpulseScoreLevel.BRIGHT_BLUE to 10.0..ImpulseScoreEngine.MAX_SCORE,
)

private val AxisLabels = listOf(
    ImpulseScoreEngine.MAX_SCORE to "+21",
    10.0 to "+10",
    0.0 to "0",
    -10.0 to "−10",
    -20.0 to "−20",
    ImpulseScoreEngine.MIN_SCORE to "−47",
)

/**
 * Impulse score over time on the full `[MIN_SCORE, MAX_SCORE]` axis, over faint bands of the
 * seven colour levels. Each day's dot takes its level colour. Tap or drag to inspect a day.
 */
@Composable
fun ScoreChart(points: List<ScorePoint>, modifier: Modifier = Modifier) {
    if (points.isEmpty()) return
    val colors = MaterialTheme.colorScheme
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = colors.onSurfaceVariant)
    var selected by remember(points) { mutableStateOf<Int?>(null) }

    val shown = points[selected ?: points.lastIndex]
    val description = "${shown.date.format(Formats.ShortDate)}: ${Formats.signedScore(shown.score)}"

    Column(modifier) {
        Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.fillMaxWidth()) {
            Text(
                Formats.signedScore(shown.score),
                style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                color = SemanticColors.scoreColor(shown.score),
            )
            Spacer(Modifier.weight(1f))
            Text(shown.date.format(Formats.ShortDate), style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
        }
        Spacer(Modifier.height(12.dp))
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(200.dp)
                .semantics { contentDescription = description }
                .pointerInput(points) {
                    detectTapGestures { offset -> selected = nearestIndex(points, offset.x, size.width.toFloat(), LeftAxis.toPx()) }
                }
                .pointerInput(points) {
                    detectHorizontalDragGestures(onDragEnd = { selected = null }, onDragCancel = { selected = null }) { change, _ ->
                        selected = nearestIndex(points, change.position.x, size.width.toFloat(), LeftAxis.toPx())
                    }
                },
        ) {
            val left = LeftAxis.toPx()
            val top = VerticalPad.toPx()
            val bottom = size.height - VerticalPad.toPx()
            val span = ImpulseScoreEngine.MAX_SCORE - ImpulseScoreEngine.MIN_SCORE
            fun y(score: Double) = top + ((ImpulseScoreEngine.MAX_SCORE - score) / span * (bottom - top)).toFloat()

            // One faint band per colour level, so the line reads against the same scale as the cards.
            LevelBands.forEach { (level, range) ->
                val bandTop = y(range.endInclusive)
                drawRect(
                    color = SemanticColors.levelColor(level).copy(alpha = 0.12f),
                    topLeft = Offset(left, bandTop),
                    size = Size(size.width - left, y(range.start) - bandTop),
                )
            }
            drawLine(colors.outline, Offset(left, y(0.0)), Offset(size.width, y(0.0)), strokeWidth = 1.dp.toPx())
            AxisLabels.forEach { (v, label) ->
                val layout = measurer.measure(label, labelStyle)
                val labelY = (y(v) - layout.size.height / 2f).coerceIn(0f, size.height - layout.size.height)
                drawText(layout, topLeft = Offset(0f, labelY))
            }

            val xs = points.map { xFor(points, it, size.width, left) }
            val ys = points.map { y(it.score) }
            if (points.size == 1) {
                drawCircle(SemanticColors.scoreColor(points[0].score), 4.dp.toPx(), Offset(xs[0], ys[0]))
            } else {
                val line = Path().apply {
                    moveTo(xs[0], ys[0])
                    for (i in 1 until xs.size) lineTo(xs[i], ys[i])
                }
                drawPath(line, colors.onSurface, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                if (points.size <= MAX_DOTS) {
                    points.indices.forEach { i ->
                        drawCircle(SemanticColors.scoreColor(points[i].score), 3.dp.toPx(), Offset(xs[i], ys[i]))
                    }
                }
            }

            selected?.let { i ->
                drawLine(colors.onSurfaceVariant, Offset(xs[i], top), Offset(xs[i], bottom), strokeWidth = 1.dp.toPx())
                drawCircle(colors.background, 6.dp.toPx(), Offset(xs[i], ys[i]))
                drawCircle(SemanticColors.scoreColor(points[i].score), 4.dp.toPx(), Offset(xs[i], ys[i]))
            }
        }
        Row(Modifier.fillMaxWidth().padding(start = LeftAxis, top = 4.dp)) {
            Text(points.first().date.format(Formats.ShortDate), style = labelStyle)
            Spacer(Modifier.weight(1f))
            Text(points.last().date.format(Formats.ShortDate), style = labelStyle)
        }
    }
}

private fun xFor(points: List<ScorePoint>, point: ScorePoint, width: Float, left: Float): Float {
    val first = points.first().date.toEpochDay()
    val span = (points.last().date.toEpochDay() - first).coerceAtLeast(1)
    return left + (point.date.toEpochDay() - first).toFloat() / span * (width - left)
}

private fun nearestIndex(points: List<ScorePoint>, x: Float, width: Float, left: Float): Int =
    points.indices.minBy { abs(xFor(points, points[it], width, left) - x) }
