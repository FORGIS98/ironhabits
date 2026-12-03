package com.forgis.ironhabits.ui.reminders

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.forgis.ironhabits.R
import com.forgis.ironhabits.domain.reminder.ReminderDraft
import com.forgis.ironhabits.ui.components.FormSection
import com.forgis.ironhabits.ui.components.IronCard
import com.forgis.ironhabits.ui.components.IronTimePickerDialog
import com.forgis.ironhabits.ui.components.WeekDaysPicker
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private val TimeFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

/** "Todos los días", "Entre semana", "Fines de semana" or "L · X · V". */
@Composable
fun reminderDaysText(days: Set<DayOfWeek>): String {
    val initials = stringArrayResource(R.array.weekday_initials)
    val weekdays = DayOfWeek.entries.take(5).toSet()
    return when (days) {
        DayOfWeek.entries.toSet() -> stringResource(R.string.reminder_days_all)
        weekdays -> stringResource(R.string.reminder_days_weekdays)
        setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY) -> stringResource(R.string.reminder_days_weekend)
        else -> days.sorted().joinToString(" · ") { initials[it.value - 1] }
    }
}

/**
 * Editor block listing the reminders of a habit. Changes stay in the editor state and are
 * persisted (and scheduled) when the habit is saved.
 */
@Composable
fun RemindersSection(
    reminders: List<ReminderDraft>,
    onChange: (List<ReminderDraft>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var editing by rememberSaveable { mutableStateOf<Int?>(null) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var permissionDenied by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
                reminders.isNotEmpty(),
        )
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        permissionDenied = !granted
    }

    fun requestPermissionIfNeeded() {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    FormSection(stringResource(R.string.reminders_title), modifier) {
        if (reminders.isNotEmpty()) {
            IronCard(Modifier.fillMaxWidth()) {
                Column {
                    reminders.forEachIndexed { index, reminder ->
                        if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        ReminderRow(
                            reminder = reminder,
                            onClick = { editing = index },
                            onToggle = { on -> onChange(reminders.toMutableList().also { it[index] = reminder.copy(enabled = on) }) },
                            onDelete = { onChange(reminders.toMutableList().also { it.removeAt(index) }) },
                        )
                    }
                }
            }
        }
        OutlinedButton(onClick = { adding = true; requestPermissionIfNeeded() }, modifier = Modifier.fillMaxWidth()) {
            Icon(painterResource(R.drawable.ic_add), contentDescription = null, modifier = Modifier.size(18.dp))
            Text(stringResource(R.string.reminders_add), modifier = Modifier.padding(start = 8.dp))
        }
        Text(
            stringResource(if (permissionDenied) R.string.reminders_permission_denied else R.string.reminders_hint),
            style = MaterialTheme.typography.bodySmall,
            color = if (permissionDenied) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }

    if (adding) {
        ReminderDialog(
            initial = ReminderDraft(time = LocalTime.of(9, 0)),
            onDismiss = { adding = false },
            onConfirm = { adding = false; onChange((reminders + it).sortedBy(ReminderDraft::time)) },
        )
    }
    editing?.let { index ->
        reminders.getOrNull(index)?.let { current ->
            ReminderDialog(
                initial = current,
                onDismiss = { editing = null },
                onConfirm = { updated ->
                    editing = null
                    onChange(reminders.toMutableList().also { it[index] = updated }.sortedBy(ReminderDraft::time))
                },
            )
        }
    }
}

@Composable
private fun ReminderRow(reminder: ReminderDraft, onClick: () -> Unit, onToggle: (Boolean) -> Unit, onDelete: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
    ) {
        TextButton(onClick = onClick, modifier = Modifier.weight(1f)) {
            Column(Modifier.fillMaxWidth()) {
                Text(
                    reminder.time.format(TimeFormat),
                    style = MaterialTheme.typography.titleLarge,
                    color = if (reminder.enabled) colors.onSurface else colors.outline,
                )
                Text(reminderDaysText(reminder.days), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
        Switch(
            checked = reminder.enabled,
            onCheckedChange = onToggle,
            colors = SwitchDefaults.colors(checkedTrackColor = colors.primary, checkedThumbColor = colors.onPrimary),
        )
        IconButton(onClick = onDelete) {
            Icon(painterResource(R.drawable.ic_delete), stringResource(R.string.reminders_delete), tint = colors.onSurfaceVariant)
        }
    }
}

/** Time + weekdays. The time picker opens on top when the time is tapped. */
@Composable
private fun ReminderDialog(initial: ReminderDraft, onDismiss: () -> Unit, onConfirm: (ReminderDraft) -> Unit) {
    var time by rememberSaveable { mutableStateOf(initial.time) }
    var days by rememberSaveable { mutableStateOf(initial.days) }
    var pickingTime by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(stringResource(R.string.reminders_dialog_title), style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                TextButton(onClick = { pickingTime = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(time.format(TimeFormat), style = MaterialTheme.typography.displaySmall)
                }
                WeekDaysPicker(days, onChange = { days = it })
                Text(
                    if (days.isEmpty()) stringResource(R.string.reminders_days_empty) else reminderDaysText(days),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (days.isEmpty()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(initial.copy(time = time, days = days)) }, enabled = days.isNotEmpty()) {
                Text(stringResource(R.string.action_accept), fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
    if (pickingTime) {
        IronTimePickerDialog(
            title = stringResource(R.string.reminders_time_title),
            initial = time,
            onDismiss = { pickingTime = false },
            onConfirm = { time = it; pickingTime = false },
        )
    }
}
