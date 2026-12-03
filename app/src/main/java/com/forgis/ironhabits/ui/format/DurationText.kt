package com.forgis.ironhabits.ui.format

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.forgis.ironhabits.R
import com.forgis.ironhabits.domain.routine.MeasureType
import com.forgis.ironhabits.domain.routine.Routine

/** "45 s", "20 min", "1 h 05 min". */
@Composable
fun durationText(seconds: Double): String {
    val total = seconds.toLong().coerceAtLeast(0)
    return when {
        total in 1 until 60 -> stringResource(R.string.duration_seconds, total.toInt())
        total < 3600 -> stringResource(R.string.duration_minutes, (total / 60).toInt())
        else -> stringResource(R.string.duration_hours_minutes, (total / 3600).toInt(), ((total % 3600) / 60).toInt())
    }
}

/** Coarse length of a long span: "12 d 4 h", "3 h 20 min", "45 min". */
@Composable
fun longDurationText(millis: Long): String {
    val minutes = (millis / 60_000).coerceAtLeast(0)
    val days = minutes / (24 * 60)
    val hours = (minutes / 60) % 24
    return when {
        days > 0 -> stringResource(R.string.duration_days_hours, days.toInt(), hours.toInt())
        minutes >= 60 -> stringResource(R.string.duration_hours_minutes, (minutes / 60).toInt(), (minutes % 60).toInt())
        else -> stringResource(R.string.duration_minutes, minutes.toInt())
    }
}

@Composable
fun quantityText(value: Double, unit: String?): String {
    val number = Formats.number(value)
    return if (unit.isNullOrBlank()) number else stringResource(R.string.quantity_with_unit, number, unit)
}

/** Value in the routine's own unit: "Hecho", "12 min", "3.000 m". */
@Composable
fun routineValueText(routine: Routine, value: Double): String = when (routine.measureType) {
    MeasureType.BOOLEAN -> stringResource(if (value >= 1.0) R.string.routine_done else R.string.routine_not_done)
    MeasureType.DURATION -> durationText(value)
    MeasureType.QUANTITY -> quantityText(value, routine.unitLabel)
}

/** "12 min / 20 min", "3.000 / 5.000 m", or "Hecho" / "Pendiente" for boolean routines. */
@Composable
fun routineProgressText(routine: Routine, value: Double): String = when (routine.measureType) {
    MeasureType.BOOLEAN -> routineValueText(routine, value)
    MeasureType.DURATION -> stringResource(R.string.progress_of, durationText(value), durationText(routine.targetValue))
    MeasureType.QUANTITY -> stringResource(
        R.string.progress_of,
        Formats.number(value),
        quantityText(routine.targetValue, routine.unitLabel),
    )
}
