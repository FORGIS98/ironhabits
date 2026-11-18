package com.forgis.ironhabits.ui.screens.reminders

import android.app.TimePickerDialog
import android.app.AlarmManager
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.forgis.ironhabits.data.local.entity.HabitEntity
import com.forgis.ironhabits.data.local.entity.ReminderEntity
import com.forgis.ironhabits.ui.viewmodel.HabitUiState
import java.time.LocalDate

@Composable
fun RemindersScreen(
    state: HabitUiState,
    onSave: (ReminderEntity?, String, String?, Int, Int, Boolean, LocalDate?, Int, Long?, () -> Unit) -> Unit,
    onToggle: (ReminderEntity, Boolean) -> Unit,
    onDelete: (ReminderEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var showEditor by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<ReminderEntity?>(null) }
    var pendingPermissionAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var pendingExactAlarmAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val context = LocalContext.current
    val alarmManager = requireNotNull(context.getSystemService(AlarmManager::class.java))
    val exactAlarmPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        val action = pendingExactAlarmAction
        pendingExactAlarmAction = null
        if (alarmManager.canScheduleExactAlarms()) {
            action?.invoke()
        } else {
            Toast.makeText(context, "Permite las alarmas exactas para guardar el recordatorio.", Toast.LENGTH_LONG).show()
        }
    }
    fun withExactAlarmPermission(action: () -> Unit) {
        if (alarmManager.canScheduleExactAlarms()) {
            action()
        } else {
            pendingExactAlarmAction = action
            exactAlarmPermission.launch(
                Intent(
                    Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                    Uri.parse("package:${context.packageName}")
                )
            )
        }
    }
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        pendingPermissionAction?.let { action ->
            if (granted) action() else Toast.makeText(
                context,
                "Permite las notificaciones para recibir recordatorios.",
                Toast.LENGTH_LONG
            ).show()
        }
        pendingPermissionAction = null
    }
    fun withNotificationPermission(action: () -> Unit) {
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            pendingPermissionAction = { withExactAlarmPermission(action) }
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            withExactAlarmPermission(action)
        }
    }
    Column(modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("Recordatorios", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("A tu hora, con calma", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = { editing = null; showEditor = true }) {
                Icon(Icons.Default.Add, contentDescription = "Crear recordatorio")
            }
        }
        if (state.reminders.isEmpty()) {
            Column(
                Modifier.fillMaxSize().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Default.Alarm, null)
                Spacer(Modifier.height(12.dp))
                Text("Sin recordatorios aún", style = MaterialTheme.typography.titleMedium)
                Text("Toca + para crear el primero", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(state.reminders, key = { it.id }) { reminder ->
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable {
                            editing = reminder
                            showEditor = true
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(reminder.title, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "%02d:%02d · %s".format(
                                        reminder.hour,
                                        reminder.minute,
                                        reminder.habitId?.let { id ->
                                            state.habits.firstOrNull { it.id == id }?.name ?: "Hábito"
                                        } ?: reminderRepeatLabel(reminder)
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                reminder.note?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                            }
                            Switch(
                                checked = reminder.isEnabled,
                                onCheckedChange = { enabled ->
                                    if (enabled) {
                                        withNotificationPermission { onToggle(reminder, true) }
                                    } else {
                                        onToggle(reminder, false)
                                    }
                                }
                            )
                            IconButton(onClick = { onDelete(reminder) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Eliminar recordatorio")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        ReminderEditor(
            initial = editing,
            habits = state.habits,
            onDismiss = { showEditor = false; editing = null },
            onSave = { title, note, hour, minute, oneTime, date, days, habitId ->
                withNotificationPermission {
                    onSave(editing, title, note, hour, minute, oneTime, date, days, habitId) {
                        showEditor = false
                        editing = null
                    }
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderEditor(
    initial: ReminderEntity?,
    habits: List<HabitEntity>,
    fixedHabit: HabitEntity? = null,
    fixedHabitName: String? = null,
    onDismiss: () -> Unit,
    onSave: (String, String?, Int, Int, Boolean, LocalDate?, Int, Long?) -> Unit
) {
    val context = LocalContext.current
    var title by remember(initial?.id) { mutableStateOf(initial?.title.orEmpty()) }
    var note by remember(initial?.id) { mutableStateOf(initial?.note.orEmpty()) }
    var hour by remember(initial?.id) { mutableIntStateOf(initial?.hour ?: 20) }
    var minute by remember(initial?.id) { mutableIntStateOf(initial?.minute ?: 0) }
    var oneTime by remember(initial?.id) { mutableStateOf(initial?.isOneTime ?: false) }
    var dateText by remember(initial?.id) {
        mutableStateOf(initial?.triggerDate?.toString() ?: LocalDate.now().toString())
    }
    var dayMask by remember(initial?.id) { mutableIntStateOf(initial?.daysOfWeekMask ?: 127) }
    var selectedHabit by remember(initial?.id, habits, fixedHabit?.id) {
        mutableStateOf(fixedHabit ?: habits.firstOrNull { it.id == initial?.habitId })
    }
    var habitMenu by remember { mutableStateOf(false) }
    var repeatMenu by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Nuevo recordatorio" else "Editar recordatorio") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text("Título") }, singleLine = true)
                OutlinedTextField(note, { note = it }, label = { Text("Nota (opcional)") })
                OutlinedButton(onClick = {
                    TimePickerDialog(context, { _, h, m -> hour = h; minute = m }, hour, minute, true).show()
                }, modifier = Modifier.fillMaxWidth()) {
                    Text("Hora · %02d:%02d".format(hour, minute))
                }
                ExposedDropdownMenuBox(expanded = repeatMenu, onExpandedChange = { repeatMenu = it }) {
                    OutlinedTextField(
                        value = if (oneTime) "Una vez" else "Recurrente",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Periodicidad") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(repeatMenu) },
                        modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = repeatMenu,
                        onDismissRequest = { repeatMenu = false }
                    ) {
                        DropdownMenuItem(text = { Text("Recurrente") }, onClick = { oneTime = false; repeatMenu = false })
                        DropdownMenuItem(text = { Text("Una vez") }, onClick = { oneTime = true; repeatMenu = false })
                    }
                }
                if (oneTime) {
                    OutlinedTextField(
                        value = dateText,
                        onValueChange = { dateText = it },
                        label = { Text("Fecha (AAAA-MM-DD)") },
                        singleLine = true
                    )
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        listOf("L", "M", "X", "J", "V", "S", "D").forEachIndexed { index, label ->
                            TextButton(onClick = { dayMask = dayMask xor (1 shl index) }) {
                                Text(
                                    label,
                                    color = if (dayMask and (1 shl index) != 0) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }
                }
                if (fixedHabit != null || fixedHabitName != null) {
                    OutlinedTextField(
                        value = fixedHabit?.name ?: fixedHabitName.orEmpty(),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Vinculado a hábito") },
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    ExposedDropdownMenuBox(expanded = habitMenu, onExpandedChange = { habitMenu = it }) {
                        OutlinedTextField(
                            value = selectedHabit?.name ?: "Independiente",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Vincular a hábito") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(habitMenu) },
                            modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = habitMenu,
                            onDismissRequest = { habitMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Independiente") },
                                onClick = { selectedHabit = null; habitMenu = false }
                            )
                            habits.forEach { habit ->
                                DropdownMenuItem(
                                    text = { Text(habit.name) },
                                    onClick = { selectedHabit = habit; habitMenu = false }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val date = if (oneTime) runCatching { LocalDate.parse(dateText) }.getOrNull() else null
                    onSave(
                        title,
                        note,
                        hour,
                        minute,
                        oneTime,
                        date,
                        if (oneTime) 127 else dayMask,
                        fixedHabit?.id ?: selectedHabit?.id
                    )
                },
                enabled = title.isNotBlank() && (oneTime || dayMask != 0) && (!oneTime || runCatching {
                    LocalDate.parse(dateText)
                }.isSuccess)
            ) { Text("Guardar") }
        },
        dismissButton = { OutlinedButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

private fun reminderRepeatLabel(reminder: ReminderEntity): String {
    if (reminder.isOneTime) return reminder.triggerDate?.toString() ?: "Una vez"
    val days = listOf("L", "M", "X", "J", "V", "S", "D")
        .filterIndexed { index, _ -> reminder.daysOfWeekMask and (1 shl index) != 0 }
    return days.joinToString(" ")
}
