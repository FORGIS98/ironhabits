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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.forgis.ironhabits.ui.format.Formats
import com.forgis.ironhabits.ui.theme.IronPalette
import com.forgis.ironhabits.ui.theme.SemanticColors
import kotlin.math.abs

private val LeftAxis = 30.dp
private val VerticalPad = 10.dp

/**
 * EMA score over time on a fixed `[-1, 1]` axis. The area and line are green above neutral and
 * red below (clipped at the zero line). Tap or drag to inspect a day.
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
                color = when {
                    shown.score >= 0.005 -> IronPalette.ScorePositive
                    shown.score <= -0.005 -> IronPalette.ScoreNegative
                    else -> colors.onSurface
                },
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
            fun y(score: Double) = top + ((1 - (score + 1) / 2) * (bottom - top)).toFloat()
            val zero = y(0.0)

            // Grid and axis labels.
            listOf(1.0, 0.5, 0.0, -0.5, -1.0).forEach { v ->
                drawLine(
                    color = if (v == 0.0) colors.outline else colors.outlineVariant,
                    start = Offset(left, y(v)),
                    end = Offset(size.width, y(v)),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = if (v == 0.0) null else PathEffect.dashPathEffect(floatArrayOf(6f, 6f)),
                )
            }
            listOf(1.0 to "+1", 0.0 to "0", -1.0 to "−1").forEach { (v, label) ->
                val layout = measurer.measure(label, labelStyle)
                drawText(layout, topLeft = Offset(0f, y(v) - layout.size.height / 2f))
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
                val area = Path().apply {
                    addPath(line)
                    lineTo(xs.last(), zero)
                    lineTo(xs.first(), zero)
                    close()
                }
                drawSigned(line, area, zero, above = true)
                drawSigned(line, area, zero, above = false)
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

private fun DrawScope.drawSigned(line: Path, area: Path, zero: Float, above: Boolean) {
    val color = if (above) IronPalette.ScorePositive else IronPalette.ScoreNegative
    clipRect(top = if (above) 0f else zero, bottom = if (above) zero else size.height) {
        drawPath(area, color.copy(alpha = 0.18f))
        drawPath(line, color, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

private fun xFor(points: List<ScorePoint>, point: ScorePoint, width: Float, left: Float): Float {
    val first = points.first().date.toEpochDay()
    val span = (points.last().date.toEpochDay() - first).coerceAtLeast(1)
    return left + (point.date.toEpochDay() - first).toFloat() / span * (width - left)
}

private fun nearestIndex(points: List<ScorePoint>, x: Float, width: Float, left: Float): Int =
    points.indices.minBy { abs(xFor(points, points[it], width, left) - x) }
