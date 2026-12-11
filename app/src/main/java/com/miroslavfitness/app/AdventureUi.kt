package com.miroslavfitness.app

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable internal fun AdventureChoice(day: Day, gentleRecommended: Boolean, onClose: () -> Unit, onStart: (Boolean) -> Unit) {
    AlertDialog(onDismissRequest=onClose,title={Text(adventureNames[day.week-1])},
        text={
            Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Text("Как хочется заниматься сегодня?")
                if(gentleRecommended) Text("В прошлый раз было тяжело. Можно выбрать лёгкий режим или отдохнуть.")
                Button(onClick={onStart(true)},modifier=Modifier.fillMaxWidth()) {Text("Легко · один круг")}
                Text("Меньше повторений, больше отдыха. "+adventureMinutes(day.week,true),style=MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick={onStart(false)},modifier=Modifier.fillMaxWidth()) {Text("Обычный режим")}
                Text(adventureMinutes(day.week,false)+". Дополнительные круги необязательны.",style=MaterialTheme.typography.bodySmall)
                Text("Это ориентиры, не нормативы. Не спеши и остановись, если плохо себя чувствуешь.",style=MaterialTheme.typography.bodySmall)
            }
        },confirmButton={TextButton(onClick=onClose){Text("Сегодня отдохну")}})
}

@Composable internal fun AdventureFeedback(m: FitnessModel) {
    AlertDialog(onDismissRequest={m.rateSession(null)},title={Text("Молодец, ты позанимался!")},
        text={
            Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Text("Как тебе было сегодня?")
                feedbackLabels.forEach { (key,label) ->
                    OutlinedButton(onClick={m.rateSession(key)},modifier=Modifier.fillMaxWidth()) {Text(label)}
                }
                Text("Любой ответ — нормальный. Если тяжело, можно отдыхать или выбрать лёгкий режим. При боли скажи взрослому.")
            }
        },confirmButton={TextButton(onClick={m.rateSession(null)}){Text("Пропустить")}})
}

@Composable internal fun AdventureAchievements(program: Program, state: FitnessState) {
    val done=state.completed
    val hasStrength=program.days.any { it.index in done && it.type=="strength" }
    val hasCardio=program.days.any { it.index in done && it.type=="cardio" }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Text("Твои открытия",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
            if(done.isEmpty()) Text("Начни в удобном темпе. Здесь появятся твои открытия.")
            else Text("★ Первый шаг — попробовал тренировку")
            if(hasStrength && hasCardio) Text("★ Разные движения — попробовал силовую и кардио")
            if(state.gentleDays.isNotEmpty()) Text("★ Свой темп — выбрал комфортную нагрузку")
            if(state.feedback.isNotEmpty()) Text("★ Слушаю себя — поделился ощущениями")
            Text("Отдыхать можно. Пропуски не отнимают достижения.",style=MaterialTheme.typography.bodySmall)
        }
    }
}
