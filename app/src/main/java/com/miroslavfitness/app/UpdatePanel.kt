package com.miroslavfitness.app

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import java.io.File

@Composable internal fun UpdatePanel() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var update by remember { mutableStateOf<AvailableUpdate?>(null) }
    var apk by remember { mutableStateOf<File?>(null) }
    val official = remember(context) { AppUpdates.isRelease(context) }
    Text("Обновление приложения", style = MaterialTheme.typography.titleMedium)
    if (!official) Text("Тестовая подпись. Перед переходом на официальный APK сохрани резервную копию прогресса.")
    OutlinedButton(enabled = !busy, modifier = Modifier.fillMaxWidth(), onClick = {
        busy = true; update = null; apk = null; message = "Проверка…"
        scope.launch {
            try {
                update = AppUpdates.check(context)
                message = update?.let { "Доступна версия ${it.version}" } ?: "Установлена актуальная версия."
            } catch (e: Exception) { message = e.message ?: "Не удалось проверить обновление." }
            finally { busy = false }
        }
    }) { Text("Проверить обновления") }
    val next = update
    if (next != null && official) {
        Button(enabled = !busy, modifier = Modifier.fillMaxWidth(), onClick = {
            busy = true; message = "Загрузка и проверка подписи…"
            scope.launch {
                try { apk = AppUpdates.download(context, next); message = "APK проверен. Можно установить." }
                catch (e: Exception) { apk = null; message = e.message ?: "Ошибка загрузки." }
                finally { busy = false }
            }
        }) { Text("Скачать обновление") }
        val downloaded = apk
        if (downloaded != null) {
            Button(enabled = !busy, modifier = Modifier.fillMaxWidth(), onClick = {
                runCatching {
                    if (context.packageManager.canRequestPackageInstalls()) AppUpdates.install(context, downloaded, next)
                    else { AppUpdates.allowInstall(context); message = "Разреши установку и снова нажми «Установить»." }
                }.onFailure { message = it.message ?: "Ошибка установки." }
            }) { Text("Установить обновление") }
        }
    }
    if (!official) OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW,
            Uri.parse("https://github.com/smoc1983-web/MiroslavFitness/releases"))) }
            .onFailure { message = "Не удалось открыть страницу релизов." }
    }) { Text("Официальные релизы") }
    if (message.isNotEmpty()) Text(message)
}
