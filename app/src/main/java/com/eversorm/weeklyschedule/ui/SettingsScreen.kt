package com.eversorm.weeklyschedule.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Switch
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.eversorm.weeklyschedule.domain.formatTime
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/**
 * Settings: notification times and backup.
 *
 * Export/import use Android's own file picker ("Storage Access Framework"): you choose
 * where to save or what to open, so the app needs no storage permission.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val app = routineApp()
    val backup = app.backupManager
    val settings = app.settings
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Notification settings: local copies, saved immediately on change (then alarms are set again).
    var weeklyCheck by remember { mutableStateOf(settings.weeklyCheckEnabled) }
    var fridayMinutes by remember { mutableIntStateOf(settings.fridayMinutes) }
    var saturdayMinutes by remember { mutableIntStateOf(settings.saturdayMinutes) }
    var pickingFriday by remember { mutableStateOf(false) }
    var pickingSaturday by remember { mutableStateOf(false) }
    fun saveNotificationSettings() {
        settings.weeklyCheckEnabled = weeklyCheck
        settings.fridayMinutes = fridayMinutes
        settings.saturdayMinutes = saturdayMinutes
        scope.launch { app.scheduler.rescheduleAll() }
    }

    // Re-checked every time the screen becomes visible (e.g. back from Android's settings).
    var notificationsAllowed by remember { mutableStateOf(true) }
    LifecycleResumeEffect(Unit) {
        notificationsAllowed = NotificationManagerCompat.from(context).areNotificationsEnabled()
        onPauseOrDispose { }
    }

    var message by remember { mutableStateOf<String?>(null) }
    var fileToImport by remember { mutableStateOf<Uri?>(null) }

    // Opens the system "Save as" screen; the callback receives the chosen file (or null if cancelled).
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            message = try {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri, "wt")!!.use { backup.export(it) }
                }
                "Backup saved."
            } catch (e: Exception) {
                "Export failed: ${e.message}"
            }
        }
    }

    // Opens the system "Open file" screen.
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) fileToImport = uri // ask for confirmation first
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Notifications", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            if (!notificationsAllowed) {
                Text(
                    "Notifications are turned off for this app, so no reminders can be shown.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
                OutlinedButton(onClick = {
                    context.startActivity(
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                    )
                }) { Text("Open notification settings") }
            }
            Text(
                "Session reminders: set a time for each activity in Activities.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .toggleable(value = weeklyCheck, role = Role.Switch, onValueChange = {
                        weeklyCheck = it
                        saveNotificationSettings()
                    }),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Still missing this week", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "What is left of your goals. Not sent if everything is done.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = weeklyCheck, onCheckedChange = null)
            }
            if (weeklyCheck) {
                TimeRow("Friday", fridayMinutes) { pickingFriday = true }
                TimeRow("Saturday", saturdayMinutes) { pickingSaturday = true }
            }

            HorizontalDivider(Modifier.padding(vertical = 8.dp))

            Text("Backup", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            Text(
                "Your data is stored only on this phone. Export it to a file regularly " +
                    "(e.g. to Downloads or Google Drive) so you can restore it after a reinstall or on a new phone.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Button(onClick = { exportLauncher.launch("weekly-schedule-backup-${LocalDate.now()}.json") }) {
                Text("Export to file")
            }
            OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }) {
                Text("Import from file")
            }
            message?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
        }

        if (pickingFriday) {
            TimeDialog("Friday", fridayMinutes, onConfirm = {
                fridayMinutes = it; pickingFriday = false; saveNotificationSettings()
            }, onDismiss = { pickingFriday = false })
        }
        if (pickingSaturday) {
            TimeDialog("Saturday", saturdayMinutes, onConfirm = {
                saturdayMinutes = it; pickingSaturday = false; saveNotificationSettings()
            }, onDismiss = { pickingSaturday = false })
        }

        fileToImport?.let { uri ->
            AlertDialog(
                onDismissRequest = { fileToImport = null },
                title = { Text("Replace all data?") },
                text = { Text("Everything currently in the app will be replaced by the content of the backup file.") },
                confirmButton = {
                    TextButton(onClick = {
                        fileToImport = null
                        scope.launch {
                            message = try {
                                withContext(Dispatchers.IO) {
                                    context.contentResolver.openInputStream(uri)!!.use { backup.import(it) }
                                }
                                "Backup restored."
                            } catch (e: Exception) {
                                "Import failed: this file is not a valid backup. Your data was not changed."
                            }
                        }
                    }) { Text("Replace") }
                },
                dismissButton = { TextButton(onClick = { fileToImport = null }) { Text("Cancel") } },
            )
        }
    }
}

@Composable
private fun TimeRow(label: String, minutes: Int, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        TextButton(onClick = onClick) { Text(formatTime(minutes), style = MaterialTheme.typography.titleLarge) }
    }
}
