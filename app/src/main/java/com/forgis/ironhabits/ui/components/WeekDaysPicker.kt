package com.forgis.ironhabits.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.forgis.ironhabits.R
import java.time.DayOfWeek

/** Monday-first row of toggleable weekday circles (L M X J V S D). */
@Composable
fun WeekDaysPicker(selected: Set<DayOfWeek>, onChange: (Set<DayOfWeek>) -> Unit, modifier: Modifier = Modifier) {
    val initials = stringArrayResource(R.array.weekday_initials)
    val colors = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = modifier.fillMaxWidth()) {
        DayOfWeek.entries.forEach { day ->
            val on = day in selected
            val background by animateColorAsState(if (on) colors.primary else colors.surfaceContainer, label = "weekday")
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .aspectRatio(1f)
                    .clip(CircleShape)
                    .background(background)
                    .border(1.dp, if (on) colors.primary else colors.outline, CircleShape)
                    .toggleable(value = on, role = Role.Checkbox) { checked ->
                        onChange(if (checked) selected + day else selected - day)
                    },
            ) {
                Text(
                    initials[day.value - 1],
                    style = MaterialTheme.typography.labelLarge,
                    color = if (on) colors.onPrimary else colors.onSurfaceVariant,
                )
            }
        }
    }
}
