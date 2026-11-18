package com.forgis.ironhabits.ui.components.canvas

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun HabitMatrixCanvas(
    dates: List<LocalDate>,
    statusColor: (LocalDate) -> Color,
    onDateSelected: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val canvasSize = remember { mutableStateOf(IntSize.Zero) }
    Canvas(
        modifier = modifier
            .height(38.dp)
            .onSizeChanged { canvasSize.value = it }
            .pointerInput(dates, canvasSize.value) {
                detectTapGestures { offset ->
                    val width = canvasSize.value.width.toFloat()
                    if (width > 0 && dates.isNotEmpty()) {
                        val index = (offset.x / (width / dates.size)).toInt()
                            .coerceIn(dates.indices)
                        onDateSelected(dates[index])
                    }
                }
            }
    ) {
        val cellWidth = size.width / dates.size.coerceAtLeast(1)
        val side = minOf(cellWidth * 0.62f, size.height * 0.62f)
        dates.forEachIndexed { index, date ->
            drawRoundRect(
                color = statusColor(date),
                topLeft = Offset(
                    x = index * cellWidth + (cellWidth - side) / 2,
                    y = (size.height - side) / 2
                ),
                size = Size(side, side),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx())
            )
        }
    }
}

@Composable
fun MonthlyCalendarCanvas(
    month: YearMonth,
    today: LocalDate,
    statusColor: (LocalDate) -> Color,
    onDateSelected: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val canvasSize = remember(month) { mutableStateOf(IntSize.Zero) }
    val firstDay = month.atDay(1)
    val offset = firstDay.dayOfWeek.value - DayOfWeek.MONDAY.value
    val dayCount = month.lengthOfMonth()

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(232.dp)
            .onSizeChanged { canvasSize.value = it }
            .pointerInput(month, canvasSize.value) {
                detectTapGestures { tap ->
                    val width = canvasSize.value.width.toFloat()
                    val height = canvasSize.value.height.toFloat()
                    if (width > 0 && height > 0) {
                        val column = (tap.x / (width / 7)).toInt().coerceIn(0, 6)
                        val row = (tap.y / (height / 6)).toInt().coerceIn(0, 5)
                        val day = row * 7 + column - offset + 1
                        if (day in 1..dayCount) onDateSelected(month.atDay(day))
                    }
                }
            }
    ) {
        val cellWidth = size.width / 7
        val cellHeight = size.height / 6
        val side = minOf(cellWidth * 0.72f, cellHeight * 0.72f)
        val textPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textAlign = android.graphics.Paint.Align.CENTER
            textSize = 12.dp.toPx()
        }
        for (day in 1..dayCount) {
            val index = offset + day - 1
            val column = index % 7
            val row = index / 7
            val x = column * cellWidth
            val y = row * cellHeight
            val date = month.atDay(day)
            drawRoundRect(
                color = statusColor(date),
                topLeft = Offset(x + (cellWidth - side) / 2, y + (cellHeight - side) / 2),
                size = Size(side, side),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(5.dp.toPx())
            )
            if (date == today) {
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.8f),
                    topLeft = Offset(x + (cellWidth - side) / 2, y + (cellHeight - side) / 2),
                    size = Size(side, side),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(5.dp.toPx()),
                    style = Stroke(width = 1.dp.toPx())
                )
            }
            drawIntoCanvas { canvas ->
                canvas.nativeCanvas.drawText(
                    day.toString(),
                    x + cellWidth / 2,
                    y + cellHeight / 2 - (textPaint.ascent() + textPaint.descent()) / 2,
                    textPaint
                )
            }
        }
    }
}

@Composable
fun HabitTrendCanvas(
    values: List<Float>,
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxWidth().height(132.dp)) {
        if (values.isEmpty()) return@Canvas
        val baseline = size.height * 0.82f
        val maxValue = (values.maxOf { kotlin.math.abs(it) }).coerceAtLeast(1f)
        val slot = size.width / values.size
        val path = Path()
        values.forEachIndexed { index, value ->
            val x = slot * (index + 0.5f)
            val y = baseline - (value / maxValue) * (size.height * 0.62f)
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
            val barTop = minOf(y, baseline)
            drawRoundRect(
                color = color.copy(alpha = 0.34f),
                topLeft = Offset(x - slot * 0.25f, barTop),
                size = Size(slot * 0.5f, (baseline - y).let { kotlin.math.abs(it).coerceAtLeast(2.dp.toPx()) }),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx())
            )
        }
        drawLine(Color.White.copy(alpha = 0.18f), Offset(0f, baseline), Offset(size.width, baseline))
        drawPath(path, color = color, style = Stroke(width = 2.dp.toPx()))
    }
}
