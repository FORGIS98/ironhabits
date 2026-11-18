package com.forgis.ironhabits.ui.screens.editor

import android.Manifest
import android.app.AlarmManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.forgis.ironhabits.ui.components.ColorPickerRow
import com.forgis.ironhabits.ui.components.IconPickerGrid
import com.forgis.ironhabits.data.local.entity.FrequencyType
import com.forgis.ironhabits.data.local.entity.HabitEntity
import com.forgis.ironhabits.data.local.entity.HabitType
import com.forgis.ironhabits.data.local.entity.ReminderEntity
import com.forgis.ironhabits.ui.screens.reminders.ReminderEditor
import com.forgis.ironhabits.ui.viewmodel.HabitUiState
import com.forgis.ironhabits.ui.viewmodel.HabitViewModel

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun HabitEditorScreen(
    habitId: Long,
    state: HabitUiState,
    viewModel: HabitViewModel,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val habit = state.habits.firstOrNull { it.id == habitId }
    var name by remember(habitId) { mutableStateOf("") }
    var icon by remember(habitId) { mutableStateOf("Favorite") }
    var color by remember(habitId) { mutableStateOf(0xFF4CAF50L) }
    var type by remember(habitId) { mutableStateOf(HabitType.BOOLEAN) }
    var target by remember(habitId) { mutableStateOf("2") }
    var unit by remember(habitId) { mutableStateOf("") }
    var frequency by remember(habitId) { mutableStateOf(FrequencyType.DAILY) }
    var dayMask by remember(habitId) { mutableIntStateOf(127) }
    var timesPerWeek by remember(habitId) { mutableStateOf("4") }
    var intervalDays by remember(habitId) { mutableStateOf("2") }
    var pendingReminders by remember(habitId) { mutableStateOf(emptyList<ReminderEntity>()) }
    var reminderEditorOpen by remember { mutableStateOf(false) }
    var editingReminder by remember { mutableStateOf<ReminderEntity?>(null) }
    var editingPendingIndex by remember { mutableIntStateOf(-1) }
    var pendingPermissionAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var pendingExactAlarmAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val context = LocalContext.current
    val alarmManager = remember(context) {
        requireNotNull(context.getSystemService(AlarmManager::class.java))
    }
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
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val action = pendingPermissionAction
        pendingPermissionAction = null
        if (granted) {
            action?.invoke()
        } else {
            Toast.makeText(context, "Permite las notificaciones para recibir recordatorios.", Toast.LENGTH_LONG).show()
        }
    }

    fun withReminderPermissions(action: () -> Unit) {
        fun requestExactAlarmPermission() {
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
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            pendingPermissionAction = ::requestExactAlarmPermission
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            requestExactAlarmPermission()
        }
    }

    LaunchedEffect(habit) {
        habit?.let {
            name = it.name
            icon = it.iconName
            color = it.accentColorHex
            type = it.type
            target = it.targetValue.toString()
            unit = it.unitLabel.orEmpty()
            frequency = it.frequencyType
            dayMask = it.daysOfWeekMask ?: 127
            timesPerWeek = (it.timesPerWeek ?: 4).toString()
            intervalDays = (it.intervalDays ?: 2).toString()
        }
    }

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Nombre del hábito") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Text("ICONO", style = MaterialTheme.typography.labelMedium)
        IconPickerGrid(selectedIcon = icon, onIconSelected = { icon = it })
        Text("COLOR DE ACENTO", style = MaterialTheme.typography.labelMedium)
        ColorPickerRow(selectedColorHex = color, onColorSelected = { color = it })
        Text("TIPO", style = MaterialTheme.typography.labelMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HabitType.entries.forEach { option ->
                FilterChip(
                    selected = type == option,
                    onClick = { type = option },
                    label = { Text(option.label()) }
                )
            }
        }
        if (type == HabitType.QUANTIFIABLE) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = target,
                    onValueChange = { target = it.filter { char -> char.isDigit() || char == '.' } },
                    label = { Text("Objetivo") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = unit,
                    onValueChange = { unit = it },
                    label = { Text("Unidad") },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        if (type != HabitType.ABSTINENCE) {
            Text("FRECUENCIA", style = MaterialTheme.typography.labelMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FrequencyType.entries.forEach { option ->
                    FilterChip(
                        selected = frequency == option,
                        onClick = { frequency = option },
                        label = { Text(option.label()) }
                    )
                }
            }
            when (frequency) {
                FrequencyType.SPECIFIC_DAYS -> FlowRow(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    listOf("L", "M", "X", "J", "V", "S", "D").forEachIndexed { index, label ->
                        val bit = 1 shl index
                        FilterChip(
                            selected = dayMask and bit != 0,
                            onClick = {
                                val updated = dayMask xor bit
                                if (updated != 0) dayMask = updated
                            },
                            label = { Text(label) }
                        )
                    }
                }
                FrequencyType.TIMES_PER_WEEK -> OutlinedTextField(
                    value = timesPerWeek,
                    onValueChange = { timesPerWeek = it.filter(Char::isDigit).take(1) },
                    label = { Text("Veces por semana") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                FrequencyType.EVERY_N_DAYS -> OutlinedTextField(
                    value = intervalDays,
                    onValueChange = { intervalDays = it.filter(Char::isDigit) },
                    label = { Text("Cada cuántos días") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                FrequencyType.DAILY -> Unit
            }
        }
        Text("RECORDATORIOS", style = MaterialTheme.typography.labelMedium)
        val linkedReminders = if (habit == null) {
            pendingReminders
        } else {
            state.reminders.filter { it.habitId == habit.id }
        }
        if (linkedReminders.isEmpty()) {
            Text(
                "Aún no hay recordatorios asociados.",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            linkedReminders.forEachIndexed { index, reminder ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Notifications, contentDescription = null)
                    Column(
                        Modifier.weight(1f).clickable {
                            editingReminder = reminder
                            editingPendingIndex = if (habit == null) index else -1
                            reminderEditorOpen = true
                        }.padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(reminder.title, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "%02d:%02d · %s".format(
                                reminder.hour,
                                reminder.minute,
                                if (reminder.isOneTime) {
                                    reminder.triggerDate?.toString() ?: "Una vez"
                                } else {
                                    "Recurrente"
                                }
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = reminder.isEnabled,
                        onCheckedChange = { enabled ->
                            if (habit == null) {
                                pendingReminders = pendingReminders.toMutableList().also {
                                    it[index] = reminder.copy(isEnabled = enabled)
                                }
                            } else if (enabled) {
                                withReminderPermissions {
                                    viewModel.setReminderEnabled(reminder, true)
                                }
                            } else {
                                viewModel.setReminderEnabled(reminder, false)
                            }
                        }
                    )
                    IconButton(onClick = {
                        if (habit == null) {
                            pendingReminders = pendingReminders.toMutableList().also { it.removeAt(index) }
                        } else {
                            viewModel.deleteReminder(reminder)
                        }
                    }) {
                        Icon(Icons.Default.Delete, contentDescription = "Eliminar recordatorio")
                    }
                }
            }
        }
        OutlinedButton(
            onClick = {
                editingReminder = null
                editingPendingIndex = -1
                reminderEditorOpen = true
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.Add, contentDescription = null)
            Text("Añadir recordatorio")
        }
        Button(
            onClick = {
                val saveHabit = {
                    viewModel.saveHabit(
                        habit = habit,
                        name = name,
                        iconName = icon,
                        accentColorHex = color,
                        type = type,
                        targetValue = if (type == HabitType.QUANTIFIABLE) target.toDoubleOrNull() ?: 0.0 else 1.0,
                        unitLabel = unit,
                        frequencyType = frequency,
                        daysOfWeekMask = dayMask,
                        timesPerWeek = timesPerWeek.toIntOrNull(),
                        intervalDays = intervalDays.toIntOrNull(),
                        onComplete = { savedHabitId ->
                            val drafts = pendingReminders.toList()
                            if (habit == null && drafts.isNotEmpty()) {
                                fun saveNextReminder(index: Int) {
                                    if (index >= drafts.size) {
                                        onDone()
                                        return
                                    }
                                    val draft = drafts[index]
                                    viewModel.saveReminder(
                                        reminder = null,
                                        title = draft.title,
                                        note = draft.note,
                                        hour = draft.hour,
                                        minute = draft.minute,
                                        isOneTime = draft.isOneTime,
                                        triggerDate = draft.triggerDate,
                                        daysOfWeekMask = draft.daysOfWeekMask,
                                        habitId = savedHabitId,
                                        isEnabled = draft.isEnabled,
                                        onComplete = { saveNextReminder(index + 1) }
                                    )
                                }
                                saveNextReminder(0)
                            } else {
                                onDone()
                            }
                        }
                    )
                }
                if (habit == null && pendingReminders.any { it.isEnabled }) {
                    withReminderPermissions(saveHabit)
                } else {
                    saveHabit()
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (habitId > 0) "Guardar cambios" else "Crear hábito") }
        if (habit != null) {
            OutlinedButton(
                onClick = { viewModel.archiveHabit(habit); onDone() },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Archivar hábito") }
        }
    }

    if (reminderEditorOpen) {
        ReminderEditor(
            initial = editingReminder,
            habits = emptyList(),
            fixedHabit = habit,
            fixedHabitName = if (habit == null) name.ifBlank { "Nuevo hábito" } else null,
            onDismiss = {
                reminderEditorOpen = false
                editingReminder = null
                editingPendingIndex = -1
            },
            onSave = { title, note, hour, minute, oneTime, date, days, _ ->
                val existing = editingReminder
                val pendingIndex = editingPendingIndex
                if (habit == null) {
                    val reminderDraft = ReminderEntity(
                        title = title.trim(),
                        note = note?.trim()?.takeIf(String::isNotEmpty),
                        hour = hour,
                        minute = minute,
                        isOneTime = oneTime,
                        triggerDate = if (oneTime) date else null,
                        daysOfWeekMask = days,
                        isEnabled = existing?.isEnabled ?: true,
                        createdAtUtc = existing?.createdAtUtc ?: System.currentTimeMillis()
                    )
                    pendingReminders = pendingReminders.toMutableList().also {
                        if (pendingIndex >= 0) it[pendingIndex] = reminderDraft else it.add(reminderDraft)
                    }
                    reminderEditorOpen = false
                    editingReminder = null
                    editingPendingIndex = -1
                } else {
                    val save = {
                        viewModel.saveReminder(
                            reminder = existing,
                            title = title,
                            note = note,
                            hour = hour,
                            minute = minute,
                            isOneTime = oneTime,
                            triggerDate = date,
                            daysOfWeekMask = days,
                            habitId = habit.id,
                            onComplete = {
                                reminderEditorOpen = false
                                editingReminder = null
                            }
                        )
                    }
                    if (existing?.isEnabled != false) withReminderPermissions(save) else save()
                }
            }
        )
    }
}

private fun HabitType.label() = when (this) {
    HabitType.BOOLEAN -> "Binario"
    HabitType.QUANTIFIABLE -> "Cuantificable"
    HabitType.ABSTINENCE -> "Abstinencia"
}

private fun FrequencyType.label() = when (this) {
    FrequencyType.DAILY -> "Todos los días"
    FrequencyType.SPECIFIC_DAYS -> "Días concretos"
    FrequencyType.TIMES_PER_WEEK -> "Veces por semana"
    FrequencyType.EVERY_N_DAYS -> "Cada N días"
}
