package com.miroslavfitness.app

import android.Manifest
import android.app.TimePickerDialog
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Composable internal fun ReminderPanel() {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var state by remember { mutableStateOf(WorkoutReminders.settings(context)) }
    var allowed by remember { mutableStateOf(WorkoutReminders.notificationsAllowed(context)) }
    var exact by remember { mutableStateOf(WorkoutReminders.exactAllowed(context)) }
    fun reload() {
        state = WorkoutReminders.settings(context)
        allowed = WorkoutReminders.notificationsAllowed(context)
        exact = WorkoutReminders.exactAllowed(context)
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        reload()
        WorkoutReminders.refresh(context)
    }
    DisposableEffect(owner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) { reload() }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Напоминания о тренировках", style = MaterialTheme.typography.titleMedium)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Напоминать в дни тренировок", Modifier.weight(1f))
                Switch(checked = state.enabled, onCheckedChange = { enabled ->
                    WorkoutReminders.set(context, enabled, state.time)
                    reload()
                    if (enabled && Build.VERSION.SDK_INT >= 33 && !allowed)
                        permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                })
            }
            Text("Время: ${state.time.format(DateTimeFormatter.ofPattern("HH:mm"))}",
                style = MaterialTheme.typography.titleLarge)
            OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = {
                TimePickerDialog(context, { _, h, m ->
                    WorkoutReminders.set(context, state.enabled, LocalTime.of(h,m))
                    reload()
                }, state.time.hour, state.time.minute, true).show()
            }) { Text("Выбрать время") }
            Text("Только силовые и кардио. Выполненные занятия пропускаются. Время местное.")
            if (state.enabled && !allowed) {
                Text("Уведомления отключены в Android.")
                OutlinedButton(onClick = {
                    context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                }) { Text("Разрешить уведомления") }
            }
            if (state.enabled && !exact && Build.VERSION.SDK_INT >= 31) {
                Text("Android может задерживать напоминания. Для точного времени разреши будильники и напоминания.")
                OutlinedButton(onClick = {
                    runCatching { context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                        Uri.parse("package:${context.packageName}"))) }
                }) { Text("Разрешить точное время") }
            }
        }
    }
}
