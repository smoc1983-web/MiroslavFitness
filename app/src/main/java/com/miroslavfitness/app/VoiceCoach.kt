package com.miroslavfitness.app

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal enum class VoiceStatus { OFF, LOADING, READY, UNAVAILABLE }

internal class VoiceCoach(private val context: Context) {
    private val mutable = MutableStateFlow(VoiceStatus.OFF)
    val status = mutable.asStateFlow()
    private var engine: TextToSpeech? = null
    private var closed = false
    private val handler = Handler(Looper.getMainLooper())

    fun prepare() {
        if (closed || mutable.value == VoiceStatus.LOADING || mutable.value == VoiceStatus.READY) return
        engine?.shutdown()
        engine = null
        mutable.value = VoiceStatus.LOADING
        try {
            engine = TextToSpeech(context.applicationContext) { result ->
                handler.post {
                    if (!closed) {
                        val tts = engine
                        val available = runCatching {
                            if (result != TextToSpeech.SUCCESS || tts == null) false
                            else {
                                val voice = tts.voices.orEmpty()
                                    .filter { it.locale.language == "ru" && !it.isNetworkConnectionRequired &&
                                        !it.features.orEmpty().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) }
                                    .maxByOrNull { it.quality }
                                voice != null && tts.setVoice(voice) == TextToSpeech.SUCCESS
                            }
                        }.getOrDefault(false)
                        mutable.value = if (available) VoiceStatus.READY else VoiceStatus.UNAVAILABLE
                        if (available) tts?.setSpeechRate(0.9f)
                    }
                }
            }
        } catch (_: Exception) { mutable.value = VoiceStatus.UNAVAILABLE }
    }

    fun speak(text: String) {
        if (mutable.value != VoiceStatus.READY) return
        runCatching { engine?.speak(text,TextToSpeech.QUEUE_FLUSH,null,"fitness-${System.nanoTime()}") }
    }
    fun stop() { runCatching { engine?.stop() } }
    fun close() { closed = true; stop(); engine?.shutdown(); engine = null }
}

internal fun spokenDose(dose: Dose): String {
    val amount = if (dose.max != null) "от ${dose.amount} до ${dose.max}" else dose.amount.toString()
    val unit = if (dose.unit == "seconds") "секунд" else "повторений"
    return "$amount $unit" + if(dose.perSide) " на каждую сторону." else "."
}
