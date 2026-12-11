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

@Composable internal fun CoordinationMissions(program: Program, restDay: Boolean = false) {
    if(program.coordination.isEmpty()) return
    var selected by remember { mutableStateOf<Dose?>(null) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Дополнительные задания", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(if(restDay) "Сегодня отдых. Можно посмотреть упражнения, а поиграть в другой день." else "Выбери одну короткую игру по желанию. Лучше в день прогулок и игр. Дополнительные задания не обязательны и не влияют на прогресс.")
            Text("${program.coordination.size} игр · выбери одну",style = MaterialTheme.typography.bodySmall)
            program.coordination.forEach { dose ->
                val title = missionName(dose.id,program.exercises.getValue(dose.id).name)
                OutlinedButton(onClick = { selected = dose }, modifier = Modifier.fillMaxWidth()) {
                    Text("$title · ${dose.label()}")
                }
            }
        }
    }
    selected?.let { dose ->
        CoordinationGame(program.exercises.getValue(dose.id),dose,previewOnly=restDay) { selected = null }
    }
}

@Composable private fun CoordinationGame(exercise: Exercise, dose: Dose, previewOnly: Boolean, close: () -> Unit) {
    val context = LocalContext.current
    val loader = remember(context) {
        ImageLoader.Builder(context).components {
            if(Build.VERSION.SDK_INT >= 28) add(ImageDecoderDecoder.Factory()) else add(GifDecoder.Factory())
        }.build()
    }
    DisposableEffect(loader) { onDispose { loader.shutdown() } }
    val duration = dose.amount
    val timed = dose.unit == "seconds"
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
                    Text(missionName(dose.id,exercise.name), style = MaterialTheme.typography.headlineSmall)
                    Text(exercise.name, style = MaterialTheme.typography.titleMedium)
                    AsyncImage(model = "file:///android_asset/${requireNotNull(exercise.animation)}", imageLoader = loader,
                        contentDescription = exercise.name, contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().aspectRatio(missionAspectRatio(dose.id)))
                    Text(exercise.start)
                    Text(exercise.execution)
                    Text(exercise.safety, style = MaterialTheme.typography.bodySmall)
                    Text(dose.label(),fontWeight = FontWeight.Bold)
                    if(previewOnly) {
                        Text("Сегодня восстановление. Это просмотр техники без выполнения.")
                    } else {
                        if(dose.perSide) Text(missionSideLabel(dose.id,side),fontWeight = FontWeight.Bold)
                        Text(if(timed) "$remaining сек." else "Осталось: $remaining",style = MaterialTheme.typography.headlineMedium)
                        if(timed) {
                            Button(onClick = {
                                if(deadline > 0) {
                                    remaining = (((deadline-SystemClock.elapsedRealtime()).coerceAtLeast(0L)+999L)/1000L).toInt()
                                    deadline = 0L
                                } else if(remaining > 0) {
                                    deadline = SystemClock.elapsedRealtime() + remaining * 1000L
                                }
                            }, enabled = remaining > 0, modifier = Modifier.fillMaxWidth()) {
                                Text(if(deadline > 0) "Пауза" else "Начать / продолжить")
                            }
                        } else {
                            Button(onClick = { remaining = nextMissionRep(remaining) },
                                enabled = remaining > 0, modifier = Modifier.fillMaxWidth()) {
                                Text(if(dose.id == "heel_to_toe" || dose.id == "side_steps") "Отметить шаг" else "Отметить повторение")
                            }
                        }
                        if(dose.perSide && side == 0) OutlinedButton(onClick = {
                            deadline = 0L
                            side = 1
                            remaining = duration
                        }, modifier = Modifier.fillMaxWidth()) { Text("Перейти на другую сторону") }
                        if(remaining == 0) Text(if(dose.perSide && side == 0)
                            "Отдохни. Можно поменять сторону или закончить."
                            else "Здорово! Игра закончена. Теперь можно отдохнуть.")
                        Text("При усталости или плохом самочувствии закончи игру.",style = MaterialTheme.typography.bodySmall)
                    }
                }
                Button(onClick = close, modifier = Modifier.fillMaxWidth()) { Text("Закончить игру") }
            }
        }
    }
}
