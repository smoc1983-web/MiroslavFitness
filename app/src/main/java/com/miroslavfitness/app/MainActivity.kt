package com.miroslavfitness.app

import android.app.DatePickerDialog
import android.os.Bundle
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.SvgDecoder
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val blue = Color(0xFF155AA1)
private val yellow = Color(0xFFFFDC62)
private val format = DateTimeFormatter.ofPattern("EEE, dd.MM", Locale.forLanguageTag("ru"))
class MainActivity : ComponentActivity() {
    private lateinit var model: FitnessModel
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        model = ViewModelProvider(this)[FitnessModel::class.java]
        setContent { FitnessApp(model) }
    }
    override fun onResume() {
        super.onResume()
        WorkoutReminders.refresh(this)
        model.setForeground(true)
    }
    override fun onPause() {
        model.setForeground(false)
        super.onPause()
    }
}
@Composable private fun FitnessApp(m: FitnessModel) {
    val v by m.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val colors = if (v.dark) darkColorScheme(primary = Color(0xFFA8C9FF), secondary = yellow) else lightColorScheme(primary = blue, secondary = Color(0xFF805900))
    MaterialTheme(colorScheme = colors) {
        Scaffold(
            bottomBar = {
                if (v.session != null) SessionControls(m, v) else NavigationBar {
                    listOf("Главная","Календарь","Недели","Дневник","Настройки").forEachIndexed { i, name ->
                        NavigationBarItem(selected = tab == i, onClick = { tab = i }, icon = { Text(listOf("⌂","▦","★","✓","⚙")[i], fontSize = 21.sp) }, label = { Text(name, maxLines = 1, fontSize = 10.sp) })
                    }
                }
            }
        ) { padding ->
            key(v.session?.day, v.session?.step, tab) {
            Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (v.session != null) SessionScreen(m, v) else {
                    Hero("МИРОСЛАВ FITNESS", "8 недель · тренировки дома")
                    when(tab) {
                        0 -> Home(m,v)
                        1 -> CalendarScreen(m,v)
                        2 -> Weeks(m,v)
                        3 -> Diary(m,v)
                        else -> Settings(m,v)
                    }
                }
            }
            }
        }
        if (v.session == null && v.pendingFeedback != null) AdventureFeedback(m)
    }
}
@Composable private fun Hero(title: String, sub: String) {
    Column(Modifier.fillMaxWidth().background(blue,RoundedCornerShape(18.dp)).padding(18.dp)) {
        Text(title,color=yellow,fontWeight=FontWeight.Black,fontSize=25.sp)
        Text(sub,color=Color.White,fontSize=15.sp)
    }
}
@Composable private fun LocalArtwork(path: String, modifier: Modifier) {
    val context = LocalContext.current
    val loader = remember(context) {
        ImageLoader.Builder(context).components {
            add(SvgDecoder.Factory())
            if (Build.VERSION.SDK_INT >= 28) add(ImageDecoderDecoder.Factory()) else add(GifDecoder.Factory())
        }.build()
    }
    AsyncImage(model = "file:///android_asset/$path", imageLoader = loader,
        contentDescription = "Иллюстрация упражнения или недели", contentScale = ContentScale.Fit,
        modifier = modifier)
}
@Composable private fun Art(path: String, ratio: Float, frames: List<String> = emptyList(), frameMs: Long = 680L) {
    var enlarged by remember(path) { mutableStateOf(false) }
    var frame by remember(path, frames) { mutableIntStateOf(0) }
    LaunchedEffect(path, frames, frameMs) {
        if (frames.isNotEmpty()) while (true) {
            delay(frameMs)
            frame = (frame + 1) % frames.size
        }
    }
    val current = if (frames.isEmpty()) path else frames[frame % frames.size]
    if (!enlarged) LocalArtwork(current, Modifier.fillMaxWidth().aspectRatio(ratio)
        .background(Color(0xFFF1F6FF), RoundedCornerShape(12.dp)).clickable { enlarged = true })
    else {
        // Keep the original layout stable while showing the enlarged image.
        Spacer(Modifier.fillMaxWidth().aspectRatio(ratio))
        Dialog(onDismissRequest = { enlarged = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(modifier = Modifier.fillMaxWidth().padding(8.dp), shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LocalArtwork(current, Modifier.fillMaxWidth().heightIn(max = 520.dp).aspectRatio(ratio))
                    Button(onClick = { enlarged = false }, modifier = Modifier.fillMaxWidth()) { Text("Закрыть") }
                }
            }
        }
    }
}
@Composable private fun ExerciseArt(e: Exercise) {
    val hasMotion = e.animation != null || e.animationFrames.isNotEmpty()
    Art(e.animation ?: e.image, if (e.animation != null) 1.97f else 460f / 242f,
        e.animationFrames, e.frameMs)
    if (hasMotion) Text("Демонстрация 0,25× · нажми, чтобы увеличить", style = MaterialTheme.typography.labelMedium)
}
@Composable private fun DayCard(m: FitnessModel,v: FitnessState,d: Day) {
    var choose by remember(d.index) { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement=Arrangement.spacedBy(7.dp)) {
            Text("${m.program.date(v.start,d.index).format(format)} · неделя ${d.week}", style=MaterialTheme.typography.titleMedium)
            Text(dayLabel(d.type), fontWeight=FontWeight.Bold)
            if(d.index in v.completed) Text("✓ Выполнено")
            else if(d.type in listOf("strength","cardio")) {
                Text(adventureNames[d.week-1], color=MaterialTheme.colorScheme.primary, fontWeight=FontWeight.Bold)
                Text(adventureMinutes(d.week,false), style=MaterialTheme.typography.bodyMedium)
                Button(onClick={choose=true},modifier=Modifier.fillMaxWidth()) { Text("Выбрать тренировку") }
                OutlinedButton(onClick={m.markDone(d)},modifier=Modifier.fillMaxWidth()) { Text("Уже выполнено") }
            } else Text(if(d.type=="active") "Подвижные игры или прогулка по самочувствию." else "Восстановление. Спокойная активность по желанию.")
        }
    }
    if(choose) AdventureChoice(d, recommendGentle(v.completed,v.feedback), onClose={choose=false}, onStart={gentle,level ->
        choose=false
        m.begin(d,gentle,level)
    })
}
@Composable private fun Home(m: FitnessModel,v: FitnessState) {
    val adventureWeek = (java.time.temporal.ChronoUnit.DAYS.between(v.start, LocalDate.now()).coerceIn(0L,55L).toInt()/7)
    Hero(adventureNames[adventureWeek],adventureMessages[adventureWeek])
    Text("Твоё путешествие: ${v.completed.size} из 32 занятий",style=MaterialTheme.typography.titleLarge)
    LinearProgressIndicator(progress={v.completed.size/32f},modifier=Modifier.fillMaxWidth())
    val today=LocalDate.now()
    val current=m.program.days.firstOrNull { m.program.date(v.start,it.index)==today }
    Text("Сегодня",style=MaterialTheme.typography.titleMedium)
    if(current!=null) DayCard(m,v,current) else Text(if(today.isBefore(v.start)) "Старт: ${v.start.format(format)}" else "Календарь программы завершён. Посмотри дневник.")
    val next=m.program.days.firstOrNull { m.program.date(v.start,it.index)>today && it.type in listOf("strength","cardio") && it.index !in v.completed }
    if(next!=null){ Text("Следующее занятие",style=MaterialTheme.typography.titleMedium); DayCard(m,v,next) }
    AdventureAchievements(m.program,v)
    Text("Тренируйся спокойно, по самочувствию. Отдых — часть тренировки.")
}
@Composable private fun CalendarScreen(m: FitnessModel,v: FitnessState) {
    var week by rememberSaveable { mutableIntStateOf(1) }
    Row(verticalAlignment=Alignment.CenterVertically) {
        OutlinedButton(onClick={week--},enabled=week>1) { Text("‹") }
        Text("Неделя $week",modifier=Modifier.weight(1f).padding(horizontal=12.dp),fontWeight=FontWeight.Bold)
        OutlinedButton(onClick={week++},enabled=week<8) { Text("›") }
    }
    m.program.days.filter { it.week==week }.forEach { DayCard(m,v,it) }
}
@Composable private fun Weeks(m: FitnessModel,v: FitnessState) {
    var week by rememberSaveable { mutableIntStateOf(1) }
    Row(verticalAlignment=Alignment.CenterVertically) {
        OutlinedButton(onClick={week--},enabled=week>1) { Text("‹") }
        Text("Неделя $week",modifier=Modifier.weight(1f).padding(horizontal=12.dp),fontWeight=FontWeight.Bold)
        OutlinedButton(onClick={week++},enabled=week<8) { Text("›") }
    }
    WeeklyOverview(m.program, v.start, week, v.completed)
}
@Composable private fun SessionScreen(m: FitnessModel,v: FitnessState) {
    val s=v.session ?: return
    val steps=m.program.steps(m.program.days[s.day], s.gentle,s.level)
    val step=steps[s.step]
    Hero(step.title,"Шаг ${s.step+1} из ${steps.size}" + (if(s.gentle) " · лёгкий режим" else "") + (if(s.level < m.program.days[s.day].week) " · уровень ${s.level}" else ""))
    LinearProgressIndicator(progress={(s.step+1f)/steps.size},modifier=Modifier.fillMaxWidth())
    if(step.dose!=null) {
        val d=step.dose
        val e=m.program.exercises.getValue(d.id)
        Text(e.name,style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
        Text(d.label(),style=MaterialTheme.typography.headlineMedium)
        ExerciseArt(e)
        Text("Исходное положение: ${e.start}")
        Text("Выполнение: ${e.execution}")
        Text("Важно: ${e.safety}")
    }
    if(step.detail.isNotBlank()) Text(step.detail)
    Text("При боли, головокружении или плохом самочувствии — остановись.")
}
@Composable private fun SessionControls(m: FitnessModel,v: FitnessState) {
    val s=v.session ?: return
    val steps=m.program.steps(m.program.days[s.day], s.gentle,s.level)
    val step=steps[s.step]
    var confirm by remember { mutableStateOf(false) }
    Surface(shadowElevation=6.dp, tonalElevation=3.dp) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal=16.dp,vertical=8.dp),
            verticalArrangement=Arrangement.spacedBy(4.dp)) {
            if(step.seconds>0) {
                Row(Modifier.fillMaxWidth(), verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    Text("%02d:%02d".format(s.remaining/60,s.remaining%60),fontSize=34.sp,fontWeight=FontWeight.Black,
                        modifier=Modifier.weight(1f))
                    Button(onClick=m::toggleTimer,enabled=s.remaining>0) {
                        Text(if(s.deadline>0) "Пауза" else if(s.remaining>0) "Старт / далее" else "Время вышло")
                    }
                }
            }
            Button(onClick={m.next()},modifier=Modifier.fillMaxWidth()) {
                Text(if(s.step==steps.lastIndex) "Завершить тренировку" else "Готово · дальше")
            }
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                TextButton(onClick={confirm=true}) { Text("Остановить") }
                if(step.optional) TextButton(onClick={m.next(true)}) { Text("К заминке") }
                if(step.title.startsWith("Отдых")) TextButton(onClick=m::extraRest) { Text("+30 сек.") }
            }
        }
    }
    if(confirm) AlertDialog(onDismissRequest={confirm=false},title={Text("Остановить?")},
        text={Text("Незавершённое занятие не будет отмечено выполненным.")},
        confirmButton={TextButton(onClick={m.stop();confirm=false}){Text("Остановить")}},
        dismissButton={TextButton(onClick={confirm=false}){Text("Продолжить")}})
}
@Composable private fun Diary(m:FitnessModel,v:FitnessState) {
    Text("Дневник",style=MaterialTheme.typography.headlineSmall)
    Text("Выполнено: ${v.completed.size} / 32",fontWeight=FontWeight.Bold)
    AdventureAchievements(m.program,v)
    if(v.completed.isEmpty()) Text("Здесь появятся выполненные тренировки.")
    v.completed.sortedDescending().forEach { i ->
        val day=m.program.days[i]
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                Text("✓ ${m.program.date(v.start,i).format(format)} · ${dayLabel(day.type)}")
                if(i in v.gentleDays) Text("Лёгкий режим",style=MaterialTheme.typography.bodySmall)
                v.repeatedLevels[i]?.let { Text("Повтор уровня $it",style=MaterialTheme.typography.bodySmall) }
                v.feedback[i]?.let { Text("Ощущения: ${feedbackLabels[it]}",style=MaterialTheme.typography.bodySmall) }
            }
        }
    }
}
@Composable private fun Settings(m:FitnessModel,v:FitnessState) {
    val context=LocalContext.current
    var reset by remember { mutableStateOf(false) }
    var chooseDate by remember { mutableStateOf(false) }
    Text("Настройки",style=MaterialTheme.typography.headlineSmall)
    Text("Дата начала: ${v.start}")
    OutlinedButton(onClick={chooseDate=true},modifier=Modifier.fillMaxWidth()){Text("Изменить дату начала")}
    Row(verticalAlignment=Alignment.CenterVertically){Text("Тёмная тема",Modifier.weight(1f));Switch(checked=v.dark,onCheckedChange=m::setDark)}
    OutlinedButton(onClick={reset=true},modifier=Modifier.fillMaxWidth()){Text("Сбросить прогресс")}
    Text("Правила безопасности",fontWeight=FontWeight.Bold)
    m.program.rules.forEach { Text("• $it") }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                Text("Звук таймера", style = MaterialTheme.typography.titleMedium)
                Text("Сигнал в конце отсчёта", style = MaterialTheme.typography.bodySmall)
            }
            Switch(checked = v.soundEnabled, onCheckedChange = m::setSoundEnabled)
        }
        VoiceSettings(m,v)
        ReminderPanel()
        BackupPanel(m)
        UpdatePanel()
        Text("Версия 0.1.9 · тренировки офлайн · без рекламы")
    if(reset) AlertDialog(onDismissRequest={reset=false},title={Text("Сбросить прогресс?")},text={Text("Все локальные отметки будут удалены.")},confirmButton={TextButton(onClick={m.reset();reset=false}){Text("Сбросить")}},dismissButton={TextButton(onClick={reset=false}){Text("Отмена")}})
    if(chooseDate) AlertDialog(onDismissRequest={chooseDate=false},title={Text("Изменить дату?")},text={Text("Новая дата пересчитает календарь и сбросит отметки.")},confirmButton={TextButton(onClick={
        chooseDate=false
        DatePickerDialog(context,{_,y,mo,d -> m.setStart(LocalDate.of(y,mo+1,d))},v.start.year,v.start.monthValue-1,v.start.dayOfMonth).show()
    }){Text("Выбрать дату")}},dismissButton={TextButton(onClick={chooseDate=false}){Text("Отмена")}})
}
