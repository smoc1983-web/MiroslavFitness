package com.miroslavfitness.app

import android.os.Build
import android.os.SystemClock
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import kotlinx.coroutines.delay

@Composable internal fun CoordinationMissions(program: Program) {
    if(program.coordination.isEmpty()) return
    var selected by remember { mutableStateOf<Dose?>(null) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Игровое задание", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("По желанию в день прогулок и игр. Это не обязательная тренировка и не влияет на прогресс.")
            program.coordination.forEach { dose ->
                val title = if(dose.id == "balance_wall") "Статуя" else program.exercises.getValue(dose.id).name
                OutlinedButton(onClick = { selected = dose }, modifier = Modifier.fillMaxWidth()) {
                    Text("$title · ${dose.label()}")
                }
            }
        }
    }
    selected?.let { dose ->
        CoordinationGame(program.exercises.getValue(dose.id),dose) { selected = null }
    }
}

@Composable private fun CoordinationGame(exercise: Exercise, dose: Dose, close: () -> Unit) {
    val context = LocalContext.current
    val loader = remember(context) {
        ImageLoader.Builder(context).components {
            if(Build.VERSION.SDK_INT >= 28) add(ImageDecoderDecoder.Factory()) else add(GifDecoder.Factory())
        }.build()
    }
    DisposableEffect(loader) { onDispose { loader.shutdown() } }
    val duration = dose.amount
    var remaining by remember(dose) { mutableIntStateOf(duration) }
    var deadline by remember(dose) { mutableLongStateOf(0L) }
    var side by remember(dose) { mutableIntStateOf(0) }
    LaunchedEffect(deadline) {
        if(deadline > 0) {
            while(true) {
                val millis = (deadline - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                remaining = ((millis + 999L) / 1000L).toInt()
                if(remaining == 0) {
                    deadline = 0L
                    break
                }
                delay(100)
            }
        }
    }
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxWidth().padding(12.dp), shape = MaterialTheme.shapes.large) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f, fill = false).heightIn(max = 540.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Игра: Статуя", style = MaterialTheme.typography.headlineSmall)
                    Text(exercise.name, style = MaterialTheme.typography.titleMedium)
                    AsyncImage(model = "file:///android_asset/${requireNotNull(exercise.animation)}", imageLoader = loader,
                        contentDescription = exercise.name, contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().aspectRatio(2f))
                    Text(exercise.start)
                    Text(exercise.execution)
                    Text(exercise.safety, style = MaterialTheme.typography.bodySmall)
                    Text(if(side == 0) "Первая нога" else "Другая нога", fontWeight = FontWeight.Bold)
                    Text("$remaining сек.", style = MaterialTheme.typography.headlineMedium)
                    Button(onClick = {
                        if(deadline > 0) {
                            remaining = (((deadline-SystemClock.elapsedRealtime()).coerceAtLeast(0L)+999L)/1000L).toInt()
                            deadline = 0L
                        } else {
                            if(remaining == 0) remaining = duration
                            deadline = SystemClock.elapsedRealtime() + remaining * 1000L
                        }
                    }, modifier = Modifier.fillMaxWidth()) {
                        Text(if(deadline > 0) "Пауза" else if(remaining == 0) "Повторить" else "Начать / продолжить")
                    }
                    OutlinedButton(onClick = {
                        deadline = 0L
                        side = 1 - side
                        remaining = duration
                    }, modifier = Modifier.fillMaxWidth()) { Text("Поменять ногу") }
                    if(remaining == 0) Text("Здорово! Поставь обе ноги на пол и отдохни.")
                }
                Button(onClick = close, modifier = Modifier.fillMaxWidth()) { Text("Закончить игру") }
            }
        }
    }
}
