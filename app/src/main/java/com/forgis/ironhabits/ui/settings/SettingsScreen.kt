package com.forgis.ironhabits.ui.settings

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.forgis.ironhabits.R
import com.forgis.ironhabits.data.backup.AutoBackupFiles
import com.forgis.ironhabits.data.backup.BackupManager
import com.forgis.ironhabits.data.preferences.AutoBackupInterval
import com.forgis.ironhabits.data.preferences.AutoBackupResult
import com.forgis.ironhabits.ui.components.ConfirmDialog
import com.forgis.ironhabits.ui.components.IronSegmentedControl
import com.forgis.ironhabits.ui.components.IronTimePickerDialog
import com.forgis.ironhabits.ui.format.Formats
import com.forgis.ironhabits.ui.haptics.HapticEvent
import com.forgis.ironhabits.ui.haptics.LocalHaptics
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.random.Random

private val TimeFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val StampFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM, HH:mm", Formats.Locale)

private enum class TimeDialog { DAY_START, CHECK_IN }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenGraceDays: () -> Unit,
    onOpenReport: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources = LocalResources.current
    val haptics = LocalHaptics.current
    val snackbar = remember { SnackbarHostState() }
    val supportUrl = stringResource(R.string.about_support_url)
    var timeDialog by rememberSaveable { mutableStateOf<TimeDialog?>(null) }
    var confirmErase by rememberSaveable { mutableStateOf(false) }

    LifecycleResumeEffect(Unit) {
        viewModel.onPermissionsChanged()
        onPauseOrDispose { }
    }
    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbar.showSnackbar(resources.messageText(message))
        viewModel.consumeMessage()
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(BackupManager.MIME_JSON)) { uri ->
        uri?.let(viewModel::export)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(viewModel::read)
    }
    val folderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let(viewModel::setBackupFolder)
    }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        // Once "don't ask again" applies, the request returns immediately: go to system settings.
        if (!granted) context.openAppNotificationSettings()
        viewModel.onPermissionsChanged()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineMedium) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.action_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
            ) {
                SettingsSection(stringResource(R.string.settings_section_general)) {
                    SettingsRow(
                        title = stringResource(R.string.settings_day_start_title),
                        summary = stringResource(R.string.settings_day_start_summary),
                        onClick = { timeDialog = TimeDialog.DAY_START },
                    ) { ValueText(state.dayStart.format(TimeFormat)) }
                    Divider()
                    SwitchRow(
                        title = stringResource(R.string.settings_haptics_title),
                        summary = stringResource(R.string.settings_haptics_summary),
                        checked = state.hapticsEnabled,
                        onChange = viewModel::setHapticsEnabled,
                    )
                }

                SettingsSection(stringResource(R.string.settings_section_notifications)) {
                    SwitchRow(
                        title = stringResource(R.string.settings_check_in_title),
                        summary = stringResource(R.string.settings_check_in_summary),
                        checked = state.checkInEnabled,
                        onChange = { on ->
                            viewModel.setCheckIn(on)
                            if (on && !state.system.notificationsAllowed) {
                                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                    )
                    if (state.checkInEnabled) {
                        Divider()
                        SettingsRow(
                            title = stringResource(R.string.settings_check_in_time),
                            summary = stringResource(R.string.settings_check_in_time_summary),
                            onClick = { timeDialog = TimeDialog.CHECK_IN },
                        ) { ValueText(state.checkInTime.format(TimeFormat)) }
                    }
                    if (!state.system.notificationsAllowed) {
                        Divider()
                        WarningRow(
                            title = stringResource(R.string.settings_notifications_off_title),
                            summary = stringResource(R.string.settings_notifications_off_summary),
                            onClick = { notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS) },
                        )
                    }
                    if (!state.system.exactAlarmsAllowed) {
                        Divider()
                        WarningRow(
                            title = stringResource(R.string.settings_exact_alarms_title),
                            summary = stringResource(R.string.settings_exact_alarms_summary),
                            onClick = { context.openExactAlarmSettings() },
                        )
                    }
                }

                SettingsSection(stringResource(R.string.settings_section_grace)) {
                    SettingsRow(
                        title = stringResource(R.string.grace_title),
                        summary = stringResource(R.string.settings_grace_summary),
                        onClick = onOpenGraceDays,
                        icon = R.drawable.ic_event_busy,
                    ) { Chevron() }
                }

                SettingsSection(stringResource(R.string.settings_section_data)) {
                    SettingsRow(
                        title = stringResource(R.string.settings_export_title),
                        summary = stringResource(R.string.settings_export_summary),
                        onClick = { exportLauncher.launch(state.exportFileName) },
                        icon = R.drawable.ic_download,
                        enabled = !state.busy,
                    ) {}
                    Divider()
                    SettingsRow(
                        title = stringResource(R.string.settings_import_title),
                        summary = stringResource(R.string.settings_import_summary),
                        onClick = { importLauncher.launch(arrayOf(BackupManager.MIME_JSON, "application/octet-stream", "text/*")) },
                        icon = R.drawable.ic_upload,
                        enabled = !state.busy,
                    ) {}
                    Divider()
                    SettingsRow(
                        title = stringResource(R.string.report_screen_title),
                        summary = stringResource(R.string.settings_report_summary),
                        onClick = onOpenReport,
                        icon = R.drawable.ic_auto_awesome,
                    ) { Chevron() }
                }

                SettingsSection(stringResource(R.string.settings_section_auto_backup)) {
                    val backup = state.autoBackup
                    SettingsRow(
                        title = stringResource(R.string.settings_backup_folder),
                        summary = state.folderName ?: stringResource(
                            if (backup.folderUri == null) R.string.settings_backup_folder_none else R.string.settings_backup_folder_lost,
                        ),
                        onClick = { folderLauncher.launch(null) },
                        icon = R.drawable.ic_folder_open,
                    ) {}
                    if (backup.folderUri != null) {
                        Divider()
                        SwitchRow(
                            title = stringResource(R.string.settings_backup_enabled),
                            summary = stringResource(R.string.settings_backup_enabled_summary, AutoBackupFiles.KEEP),
                            checked = backup.enabled,
                            onChange = viewModel::setAutoBackupEnabled,
                        )
                        if (backup.enabled) {
                            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                                val intervals = AutoBackupInterval.entries
                                IronSegmentedControl(
                                    options = listOf(
                                        stringResource(R.string.settings_backup_daily),
                                        stringResource(R.string.settings_backup_weekly),
                                    ),
                                    selectedIndex = intervals.indexOf(backup.interval),
                                    onSelect = { viewModel.setAutoBackupInterval(intervals[it]) },
                                )
                            }
                        }
                        Divider()
                        SettingsRow(
                            title = stringResource(R.string.settings_backup_now),
                            summary = lastBackupText(backup.lastRunAt, backup.lastResult),
                            onClick = viewModel::backupNow,
                            enabled = !state.busy,
                        ) {}
                    }
                }

                SettingsSection(stringResource(R.string.settings_section_danger)) {
                    SettingsRow(
                        title = stringResource(R.string.settings_erase_title),
                        summary = stringResource(R.string.settings_erase_summary),
                        onClick = { confirmErase = true },
                        icon = R.drawable.ic_delete,
                        enabled = !state.busy,
                        titleColor = MaterialTheme.colorScheme.error,
                        iconTint = MaterialTheme.colorScheme.error,
                    ) {}
                }

                SettingsSection(stringResource(R.string.settings_section_about)) {
                    AboutCard(version = state.appVersion, onSupport = { context.openUrl(supportUrl) })
                }
            }
        }
    }

    when (timeDialog) {
        TimeDialog.DAY_START -> IronTimePickerDialog(
            title = stringResource(R.string.settings_day_start_dialog_title),
            initial = state.dayStart,
            onDismiss = { timeDialog = null },
            onConfirm = {
                timeDialog = null
                haptics.perform(HapticEvent.SELECTION)
                viewModel.setDayStart(it)
            },
        )
        TimeDialog.CHECK_IN -> IronTimePickerDialog(
            title = stringResource(R.string.settings_check_in_time),
            initial = state.checkInTime,
            onDismiss = { timeDialog = null },
            onConfirm = {
                timeDialog = null
                haptics.perform(HapticEvent.SELECTION)
                viewModel.setCheckIn(true, it)
            },
        )
        null -> Unit
    }

    if (confirmErase) {
        EraseDialog(
            onConfirm = {
                confirmErase = false
                viewModel.eraseAll()
            },
            onDismiss = { confirmErase = false },
        )
    }

    state.pendingRestore?.let { summary ->
        ConfirmDialog(
            title = stringResource(R.string.restore_confirm_title),
            body = stringResource(
                R.string.restore_confirm_body,
                StampFormat.format(summary.exportedAt.atZone(ZoneId.systemDefault())),
                summary.impulses, summary.routines, summary.counters, summary.graceDays,
            ),
            confirmLabel = stringResource(R.string.restore_confirm_action),
            destructive = true,
            onConfirm = viewModel::confirmRestore,
            onDismiss = viewModel::cancelRestore,
        )
    }
}

/** Erasing needs a random code typed in, so it cannot happen by accident. Each opening has a new code. */
@Composable
private fun EraseDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val code = rememberSaveable { Random.nextInt(100_000, 1_000_000).toString() }
    var typed by rememberSaveable { mutableStateOf("") }
    ConfirmDialog(
        title = stringResource(R.string.erase_confirm_title),
        body = stringResource(R.string.erase_confirm_body),
        confirmLabel = stringResource(R.string.erase_confirm_action),
        destructive = true,
        confirmEnabled = typed == code,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    ) {
        Text(stringResource(R.string.erase_confirm_code_prompt), style = MaterialTheme.typography.bodyMedium)
        Text(
            code,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.error,
            letterSpacing = 6.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = typed,
            onValueChange = { input -> typed = input.filter { it in '0'..'9' }.take(code.length) },
            label = { Text(stringResource(R.string.erase_confirm_code_label)) },
            isError = typed.length == code.length && typed != code,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun lastBackupText(at: java.time.Instant?, result: AutoBackupResult?): String {
    if (at == null || result == null) return stringResource(R.string.settings_backup_never)
    val stamp = StampFormat.format(at.atZone(ZoneId.systemDefault()))
    return when (result) {
        AutoBackupResult.SUCCESS -> stringResource(R.string.settings_backup_last_ok, stamp)
        AutoBackupResult.FOLDER_UNAVAILABLE -> stringResource(R.string.settings_backup_last_folder, stamp)
        AutoBackupResult.WRITE_FAILED -> stringResource(R.string.settings_backup_last_failed, stamp)
    }
}

private fun android.content.res.Resources.messageText(message: SettingsMessage): String = when (message) {
    SettingsMessage.ExportDone -> getString(R.string.msg_export_done)
    SettingsMessage.ExportFailed -> getString(R.string.msg_export_failed)
    SettingsMessage.RestoreDone -> getString(R.string.msg_restore_done)
    SettingsMessage.RestoreFailed -> getString(R.string.msg_restore_failed)
    SettingsMessage.EraseDone -> getString(R.string.msg_erase_done)
    SettingsMessage.EraseFailed -> getString(R.string.msg_erase_failed)
    SettingsMessage.NotABackup -> getString(R.string.msg_not_a_backup)
    SettingsMessage.ReadFailed -> getString(R.string.msg_read_failed)
    is SettingsMessage.UnsupportedVersion -> getString(R.string.msg_unsupported_version, message.version)
    is SettingsMessage.InvalidBackup ->
        getQuantityString(R.plurals.msg_invalid_backup, message.issueCount, message.issueCount)
    is SettingsMessage.AutoBackup -> getString(
        when (message.result) {
            AutoBackupResult.SUCCESS -> R.string.msg_backup_done
            AutoBackupResult.FOLDER_UNAVAILABLE -> R.string.msg_backup_folder
            AutoBackupResult.WRITE_FAILED -> R.string.msg_backup_failed
        },
    )
}

private fun Context.openAppNotificationSettings() = launchSafely(
    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName),
)

private fun Context.openExactAlarmSettings() = launchSafely(
    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, "package:$packageName".toUri()),
)

private fun Context.openUrl(url: String) = launchSafely(Intent(Intent.ACTION_VIEW, url.toUri()))

private fun Context.launchSafely(intent: Intent) {
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        // No app can handle it (e.g. no browser): nothing sensible to do.
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Text(
        title.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = colors.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, top = 16.dp, bottom = 8.dp),
    )
    Surface(
        color = colors.surfaceContainer,
        contentColor = colors.onSurface,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, colors.outlineVariant, MaterialTheme.shapes.medium),
    ) {
        Column { content() }
    }
}

@Composable
private fun Divider() = HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

@Composable
private fun ValueText(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun Chevron() {
    Icon(
        painterResource(R.drawable.ic_expand_more),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.rotate(-90f),
    )
}

@Composable
private fun SettingsRow(
    title: String,
    summary: String,
    onClick: () -> Unit,
    role: Role = Role.Button,
    @DrawableRes icon: Int? = null,
    enabled: Boolean = true,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    trailing: @Composable () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, role = role, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        if (icon != null) {
            Icon(painterResource(icon), contentDescription = null, tint = iconTint)
            Spacer(Modifier.width(16.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = titleColor)
            Spacer(Modifier.height(2.dp))
            Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(16.dp))
        trailing()
    }
}

@Composable
private fun SwitchRow(title: String, summary: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    SettingsRow(title = title, summary = summary, onClick = { onChange(!checked) }, role = Role.Switch) {
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedTrackColor = MaterialTheme.colorScheme.primary,
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
            ),
        )
    }
}

@Composable
private fun WarningRow(title: String, summary: String, onClick: () -> Unit) {
    SettingsRow(
        title = title,
        summary = summary,
        onClick = onClick,
        icon = R.drawable.ic_notifications,
        titleColor = MaterialTheme.colorScheme.error,
    ) { Chevron() }
}

@Composable
private fun AboutCard(version: String, onSupport: () -> Unit) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_info), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.about_version, version),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Text(stringResource(R.string.about_description), style = MaterialTheme.typography.bodyMedium)
        Text(
            stringResource(R.string.about_privacy),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(onClick = onSupport, modifier = Modifier.fillMaxWidth()) {
            Icon(painterResource(R.drawable.ic_coffee), contentDescription = null, modifier = Modifier.size(18.dp))
            Text(stringResource(R.string.about_support), Modifier.padding(start = 8.dp))
        }
    }
}
