package com.forgis.ironhabits.ui.format

import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalResources
import com.forgis.ironhabits.R
import com.forgis.ironhabits.domain.routine.MeasureType
import com.forgis.ironhabits.domain.routine.Routine

/*
 * Resource-based formatters are shared by Compose (via the @Composable wrappers below) and by
 * non-UI surfaces such as notifications and widgets.
 */

/** "45 s", "20 min", "1 h 05 min". */
fun Resources.durationText(seconds: Double): String {
    val total = seconds.toLong().coerceAtLeast(0)
    return when {
        total in 1 until 60 -> getString(R.string.duration_seconds, total.toInt())
        total < 3600 -> getString(R.string.duration_minutes, (total / 60).toInt())
        else -> getString(R.string.duration_hours_minutes, (total / 3600).toInt(), ((total % 3600) / 60).toInt())
    }
}

/** Coarse length of a long span: "12 d 4 h", "3 h 20 min", "45 min". */
fun Resources.longDurationText(millis: Long): String {
    val minutes = (millis / 60_000).coerceAtLeast(0)
    val days = minutes / (24 * 60)
    val hours = (minutes / 60) % 24
    return when {
        days > 0 -> getString(R.string.duration_days_hours, days.toInt(), hours.toInt())
        minutes >= 60 -> getString(R.string.duration_hours_minutes, (minutes / 60).toInt(), (minutes % 60).toInt())
        else -> getString(R.string.duration_minutes, minutes.toInt())
    }
}

fun Resources.quantityText(value: Double, unit: String?): String {
    val number = Formats.number(value)
    return if (unit.isNullOrBlank()) number else getString(R.string.quantity_with_unit, number, unit)
}

/** Value in the routine's own unit: "Hecho", "12 min", "3.000 m". */
fun Resources.routineValueText(routine: Routine, value: Double): String = when (routine.measureType) {
    MeasureType.BOOLEAN -> getString(if (value >= 1.0) R.string.routine_done else R.string.routine_not_done)
    MeasureType.DURATION -> durationText(value)
    MeasureType.QUANTITY -> quantityText(value, routine.unitLabel)
}

/** "12 min / 20 min", "3.000 / 5.000 m", or "Hecho" / "Pendiente" for boolean routines. */
fun Resources.routineProgressText(routine: Routine, value: Double): String = when (routine.measureType) {
    MeasureType.BOOLEAN -> routineValueText(routine, value)
    MeasureType.DURATION -> getString(R.string.progress_of, durationText(value), durationText(routine.targetValue))
    MeasureType.QUANTITY -> getString(
        R.string.progress_of,
        Formats.number(value),
        quantityText(routine.targetValue, routine.unitLabel),
    )
}

@Composable
fun durationText(seconds: Double): String = LocalResources.current.durationText(seconds)

@Composable
fun longDurationText(millis: Long): String = LocalResources.current.longDurationText(millis)

@Composable
fun quantityText(value: Double, unit: String?): String = LocalResources.current.quantityText(value, unit)

@Composable
fun routineValueText(routine: Routine, value: Double): String = LocalResources.current.routineValueText(routine, value)

@Composable
fun routineProgressText(routine: Routine, value: Double): String =
    LocalResources.current.routineProgressText(routine, value)
