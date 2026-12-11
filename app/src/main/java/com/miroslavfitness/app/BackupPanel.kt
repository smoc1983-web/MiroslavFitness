package com.miroslavfitness.app

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable internal fun BackupPanel(m: FitnessModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf("") }
    var pending by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            val raw = m.exportProgress()
            busy = true
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        val output = context.contentResolver.openOutputStream(uri,"wt") ?: error("Не удалось открыть файл.")
                        output.use { it.write(raw.toByteArray(Charsets.UTF_8)) }
                    }
                    message = "Копия сохранена."
                } catch (e: Exception) { message = e.message ?: "Ошибка сохранения." }
                finally { busy = false }
            }
        }
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            busy = true
            scope.launch {
                try {
                    pending = withContext(Dispatchers.IO) {
                        val input = context.contentResolver.openInputStream(uri) ?: error("Не удалось открыть файл.")
                        input.use { it.readLimited(65536).toString(Charsets.UTF_8) }
                    }
                } catch (e: Exception) { message = e.message ?: "Ошибка чтения." }
                finally { busy = false }
            }
        }
    }
    Text("Резервная копия",style=MaterialTheme.typography.titleMedium)
    Text("Сохраняются дата начала, выполненные тренировки, тема, звук, напоминания, оценки нагрузки, лёгкие занятия, повтор уровня и голос. Текущее незавершённое занятие не переносится.")
    OutlinedButton(enabled=!busy,modifier=Modifier.fillMaxWidth(),onClick={export.launch("MiroslavFitness-progress.json")}) { Text("Сохранить прогресс в файл") }
    OutlinedButton(enabled=!busy,modifier=Modifier.fillMaxWidth(),onClick={restore.launch(arrayOf("application/json","text/plain","application/octet-stream"))}) { Text("Восстановить прогресс") }
    if(message.isNotEmpty()) Text(message)
    val raw = pending
    if(raw != null) AlertDialog(onDismissRequest={pending=null},title={Text("Восстановить копию?")},text={Text("Текущие отметки и настройки будут заменены данными из файла.")},confirmButton={TextButton(onClick={
        message=runCatching { m.importProgress(raw); "Прогресс восстановлен." }.getOrElse { it.message ?: "Некорректная копия." }
        pending=null
    }){Text("Восстановить")}},dismissButton={TextButton(onClick={pending=null}){Text("Отмена")}})
}
