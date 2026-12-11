package com.miroslavfitness.app

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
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
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val weekBlue = Color(0xFF155AA1)
private val weekYellow = Color(0xFFFFDC62)
private val shortDate = DateTimeFormatter.ofPattern("dd.MM")
private val dayDate = DateTimeFormatter.ofPattern("EEE, dd.MM", Locale.forLanguageTag("ru"))

@Composable internal fun WeeklyOverview(program: Program, start: LocalDate, week: Int, completed: Set<Int>) {
    val w = program.weeks[week - 1]
    val days = program.days.filter { it.week == week }
    var selected by remember(week) { mutableStateOf<Dose?>(null) }
    Card(colors = CardDefaults.cardColors(containerColor = weekBlue), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("МИРОСЛАВ FITNESS", color = weekYellow, fontWeight = FontWeight.Bold)
            Text("Неделя $week · ${program.date(start, days.first().index).format(shortDate)} – ${program.date(start, days.last().index).format(shortDate)}",
                color = Color.White, style = MaterialTheme.typography.titleLarge)
        }
    }
    days.chunked(2).forEach { pair ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            pair.forEach { day ->
                val color = when (day.type) {
                    "strength" -> weekBlue
                    "cardio" -> Color(0xFFA84C13)
                    "active" -> Color(0xFF367852)
                    else -> Color(0xFF52657A)
                }
                Card(Modifier.weight(1f)) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(program.date(start, day.index).format(dayDate), style = MaterialTheme.typography.labelLarge)
                        Surface(color = color, shape = RoundedCornerShape(6.dp)) {
                            Text(dayLabel(day.type), color = Color.White, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                style = MaterialTheme.typography.labelMedium)
                        }
                        if (day.index in completed) Text("✓ Выполнено", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            if (pair.size == 1) Spacer(Modifier.weight(1f))
        }
    }
    Text("Силовая · ${w.sets} ${if (w.sets == 1) "подход" else "подхода"}",
        style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    Text("Отдых между упражнениями 30–60 сек.", style = MaterialTheme.typography.bodyMedium)
    ExerciseGrid(program, w.doses) { selected = it }
    Text("Кардио · ${w.rounds} ${if (w.rounds == 1) "круг" else "круга"}",
        style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    ExerciseGrid(program, program.cardio) { selected = it }
    CoordinationMissions(program)
    Text("Разминка", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    ExerciseGrid(program, program.warmup) { selected = it }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Заминка", fontWeight = FontWeight.Bold)
            Text(program.cooldown)
            Text("Отдых между кругами 60–90 сек. Дополнительный круг — только по готовности.")
            Text("При боли остановись. Не нужно выполнять упражнения через силу.")
        }
    }
    Text("Нажми на упражнение, чтобы увидеть анимацию 0,25× и технику выполнения.", style = MaterialTheme.typography.bodyMedium)
    selected?.let { dose ->
        val exercise = program.exercises.getValue(dose.id)
        ExerciseDetails(exercise, dose) { selected = null }
    }
}

@Composable private fun ExerciseGrid(program: Program, doses: List<Dose>, onSelect: (Dose) -> Unit) {
    doses.chunked(2).forEach { pair ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            pair.forEach { dose ->
                val e = program.exercises.getValue(dose.id)
                Card(Modifier.weight(1f).clickable { onSelect(dose) }) {
                    Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        GifPreview(requireNotNull(e.animation), e.name)
                        Text(e.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(dose.label(), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
                        Text("Смотреть", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            if (pair.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

// Decode just the first frame from the same packaged GIF. No legacy SVG and no network.
@Composable private fun GifPreview(path: String, description: String) {
    val context = LocalContext.current
    var bitmap by remember(path, context) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(path, context) {
        bitmap = withContext(Dispatchers.IO) {
            runCatching {
                context.assets.open(path).use { stream ->
                    BitmapFactory.decodeStream(stream, null, BitmapFactory.Options().apply { inSampleSize = 2 })?.asImageBitmap()
                }
            }.getOrNull()
        }
    }
    val image = bitmap
    if (image != null) Image(image, contentDescription = description, contentScale = ContentScale.Fit,
        modifier = Modifier.fillMaxWidth().aspectRatio(1.97f).background(Color(0xFFE1F2FF), RoundedCornerShape(8.dp)))
    else Box(Modifier.fillMaxWidth().aspectRatio(1.97f).background(Color(0xFFE1F2FF), RoundedCornerShape(8.dp))) {
        Text("Открыть анимацию", color = weekBlue, modifier = Modifier.padding(8.dp), style = MaterialTheme.typography.labelSmall)
    }
}

@Composable private fun ExerciseDetails(exercise: Exercise, dose: Dose, close: () -> Unit) {
    val context = LocalContext.current
    val loader = remember(context) {
        ImageLoader.Builder(context).components {
            if (Build.VERSION.SDK_INT >= 28) add(ImageDecoderDecoder.Factory()) else add(GifDecoder.Factory())
        }.build()
    }
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxWidth().padding(12.dp), shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f, fill = false).heightIn(max = 540.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(exercise.name, style = MaterialTheme.typography.titleLarge)
                    Text(dose.label(), style = MaterialTheme.typography.titleMedium)
                    AsyncImage(model = "file:///android_asset/${requireNotNull(exercise.animation)}", imageLoader = loader,
                        contentDescription = exercise.name, contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().aspectRatio(1.97f))
                    Text("Демонстрация 0,25×")
                    Text("Исходное положение: ${exercise.start}")
                    Text("Выполнение: ${exercise.execution}")
                    Text("Важно: ${exercise.safety}")
                }
                Button(onClick = close, modifier = Modifier.fillMaxWidth()) { Text("Закрыть") }
            }
        }
    }
}
