package com.forgis.ironhabits.ui.screens.settings

import android.app.AlarmManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.app.TimePickerDialog
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.material3.SnackbarHostState
import android.Manifest
import android.content.Context.ALARM_SERVICE
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.forgis.ironhabits.data.datastore.GlobalReminderSettings
import com.forgis.ironhabits.ui.viewmodel.HabitUiState
import com.forgis.ironhabits.ui.viewmodel.HabitViewModel
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    state: HabitUiState,
    viewModel: HabitViewModel,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val alarmManager = context.getSystemService(ALARM_SERVICE) as AlarmManager
    var pendingBackup by remember { mutableStateOf<String?>(null) }
    var importUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var showImportDialog by remember { mutableStateOf(false) }
    val createBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) {
            pendingBackup = null
        } else {
            try {
                val contents = pendingBackup ?: error("No hay datos de exportación.")
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(contents) }
                    ?: error("No se pudo abrir el archivo de destino.")
                scope.launch { snackbarHostState.showSnackbar("Copia exportada.") }
            } catch (exception: Exception) {
                scope.launch { snackbarHostState.showSnackbar(exception.message ?: "No se pudo exportar la copia.") }
            } finally {
                pendingBackup = null
            }
        }
    }
    val openBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            importUri = uri
            showImportDialog = true
        }
    }
    val exactAlarmPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        if (alarmManager.canScheduleExactAlarms()) viewModel.rescheduleAlarms()
    }
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.updateGlobalReminder(state.settings.globalReminder.copy(isEnabled = true))
        } else {
            scope.launch { snackbarHostState.showSnackbar("Permite las notificaciones para activar el recordatorio.") }
        }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner, alarmManager) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && alarmManager.canScheduleExactAlarms()) {
                viewModel.rescheduleAlarms()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Ajustes", style = MaterialTheme.typography.headlineSmall)
        Text("DÍA LÓGICO", style = MaterialTheme.typography.labelMedium)
        val cutoff = state.settings.cutoffMinutes
        OutlinedButton(
            onClick = {
                TimePickerDialog(
                    context,
                    { _, hour, minute -> viewModel.updateCutoff(hour * 60 + minute) },
                    cutoff / 60,
                    cutoff % 60,
                    true
                ).show()
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Reiniciar el día a las %02d:%02d".format(cutoff / 60, cutoff % 60)) }
        Text(
            "La fecha lógica cambia a esta hora. Por defecto, a las 03:00.",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Text("RECORDATORIO GLOBAL", style = MaterialTheme.typography.labelMedium)
        val global = state.settings.globalReminder
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(if (global.isEnabled) "Activado" else "Desactivado")
                Text("%02d:%02d".format(global.hour, global.minute), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = {
                    TimePickerDialog(
                        context,
                        { _, hour, minute ->
                            viewModel.updateGlobalReminder(global.copy(hour = hour, minute = minute))
                        },
                        global.hour,
                        global.minute,
                        true
                    ).show()
                }) { Text("Hora") }
                Switch(
                    checked = global.isEnabled,
                    onCheckedChange = {
                        if (
                            it && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                            PackageManager.PERMISSION_GRANTED
                        ) {
                            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            viewModel.updateGlobalReminder(global.copy(isEnabled = it))
                        }
                    }
                )
            }
        }
        if (!alarmManager.canScheduleExactAlarms()) {
            OutlinedButton(
                onClick = {
                    exactAlarmPermission.launch(
                        Intent(
                            Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                            Uri.parse("package:${context.packageName}")
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Permitir alarmas exactas en Android") }
        }
        Text("COPIA LOCAL JSON", style = MaterialTheme.typography.labelMedium)
        Button(
            onClick = {
                scope.launch {
                    try {
                        pendingBackup = viewModel.exportBackup()
                        createBackup.launch("ironhabits-backup.json")
                    } catch (exception: Exception) {
                        snackbarHostState.showSnackbar(exception.message ?: "No se pudo exportar la copia.")
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Exportar") }
        OutlinedButton(
            onClick = { openBackup.launch(arrayOf("application/json")) },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Importar") }
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = {
                showImportDialog = false
                importUri = null
            },
            title = { Text("Reemplazar datos locales") },
            text = { Text("La importación sustituirá los hábitos y registros actuales. ¿Continuar?") },
            confirmButton = {
                TextButton(onClick = {
                    val uri = importUri
                    showImportDialog = false
                    importUri = null
                    if (uri != null) {
                        scope.launch {
                            try {
                                val contents = context.contentResolver.openInputStream(uri)
                                    ?.bufferedReader()?.use { it.readText() }
                                    ?: error("No se pudo leer el archivo seleccionado.")
                                viewModel.importBackup(contents)
                            } catch (exception: Exception) {
                                snackbarHostState.showSnackbar(exception.message ?: "No se pudo importar la copia.")
                            }
                        }
                    }
                }) { Text("Importar") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showImportDialog = false
                    importUri = null
                }) { Text("Cancelar") }
            }
        )
    }
}
