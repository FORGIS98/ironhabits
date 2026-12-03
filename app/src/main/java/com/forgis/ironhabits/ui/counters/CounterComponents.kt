package com.forgis.ironhabits.ui.counters

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.forgis.ironhabits.R
import com.forgis.ironhabits.domain.counter.ElapsedBreakdown
import com.forgis.ironhabits.ui.components.ConfirmDialog
import com.forgis.ironhabits.ui.components.IronTextField
import com.forgis.ironhabits.ui.format.longDurationText
import com.forgis.ironhabits.ui.haptics.HapticEvent
import com.forgis.ironhabits.ui.haptics.LocalHaptics

private val TabularNums = TextStyle(fontFeatureSettings = "tnum")

/** "2 años · 3 meses · 12 días" as big numerals with small unit labels, plus a live HH:MM:SS clock. */
@Composable
fun ElapsedDisplay(breakdown: ElapsedBreakdown, modifier: Modifier = Modifier, large: Boolean = false) {
    val numberStyle = (if (large) MaterialTheme.typography.displayMedium else MaterialTheme.typography.displaySmall).merge(TabularNums)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.Bottom) {
            if (breakdown.years > 0) {
                ElapsedUnit(breakdown.years, pluralStringResource(R.plurals.unit_years, breakdown.years.toInt()), numberStyle)
            }
            if (breakdown.years > 0 || breakdown.months > 0) {
                ElapsedUnit(breakdown.months, pluralStringResource(R.plurals.unit_months, breakdown.months.toInt()), numberStyle)
            }
            ElapsedUnit(breakdown.days, pluralStringResource(R.plurals.unit_days, breakdown.days.toInt()), numberStyle)
        }
        Text(
            stringResource(R.string.counter_clock, breakdown.hours.toInt(), breakdown.minutes.toInt(), breakdown.seconds.toInt()),
            style = MaterialTheme.typography.titleMedium.merge(TabularNums),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ElapsedUnit(value: Long, label: String, style: TextStyle) {
    Column {
        Text(value.toString(), style = style)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Confirmation with optional note; performs the NEGATIVE haptic on confirm. */
@Composable
fun ResetCounterDialog(
    name: String,
    currentMillis: Long,
    onDismiss: () -> Unit,
    onConfirm: (String?) -> Unit,
) {
    var note by rememberSaveable { mutableStateOf("") }
    val haptics = LocalHaptics.current
    ConfirmDialog(
        title = stringResource(R.string.counter_reset_title, name),
        body = stringResource(R.string.counter_reset_body, longDurationText(currentMillis)),
        confirmLabel = stringResource(R.string.counter_reset),
        destructive = true,
        onDismiss = onDismiss,
        onConfirm = {
            haptics.perform(HapticEvent.NEGATIVE)
            onConfirm(note.ifBlank { null })
        },
        extraContent = {
            IronTextField(value = note, onValueChange = { note = it }, label = stringResource(R.string.counter_reset_note))
        },
    )
}
