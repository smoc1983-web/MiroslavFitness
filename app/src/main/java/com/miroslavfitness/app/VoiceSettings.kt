package com.miroslavfitness.app

import android.content.Intent
import android.speech.tts.TextToSpeech
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable internal fun VoiceSettings(m: FitnessModel,v: FitnessState) {
    val status by m.voiceStatus.collectAsStateWithLifecycle()
    val context = LocalContext.current
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Голосовой тренер",style=MaterialTheme.typography.titleMedium)
                    Text("Русские подсказки во время занятия",style=MaterialTheme.typography.bodySmall)
                }
                Switch(checked=v.voiceEnabled,onCheckedChange=m::setVoiceEnabled)
            }
            if(v.voiceEnabled) when(status) {
                VoiceStatus.READY -> OutlinedButton(onClick=m::previewVoice) { Text("Послушать голос") }
                VoiceStatus.LOADING -> Text("Проверяем голос на устройстве…")
                VoiceStatus.UNAVAILABLE -> {
                    Text("Русский офлайн-голос не найден. Текстовые подсказки и таймер работают.")
                    OutlinedButton(onClick={
                        runCatching { context.startActivity(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)) }
                    }) { Text("Установить голос Android") }
                    TextButton(onClick={m.setVoiceEnabled(true)}) { Text("Проверить снова") }
                }
                VoiceStatus.OFF -> Text("Включи голос для подсказок.")
            }
        }
    }
}
