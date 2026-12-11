package com.miroslavfitness.app

import android.app.Application
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import org.json.JSONObject
import org.json.JSONArray

data class Session(val day: Int, val step: Int = 0, val remaining: Int = 0, val deadline: Long = 0L, val gentle: Boolean = false, val level: Int = 0)
data class FitnessState(val start: LocalDate, val completed: Set<Int> = emptySet(), val session: Session? = null, val dark: Boolean = false, val soundEnabled: Boolean = true, val feedback: Map<Int,String> = emptyMap(), val gentleDays: Set<Int> = emptySet(), val pendingFeedback: Int? = null, val voiceEnabled: Boolean = false, val repeatedLevels: Map<Int,Int> = emptyMap())
class FitnessModel(app: Application) : AndroidViewModel(app) {
    val program = Program.parse(app.assets.open("program.json").bufferedReader().use { it.readText() })
    private val prefs = app.getSharedPreferences("fitness_v1", 0)
    private var tone: ToneGenerator? = null
    private val coach = VoiceCoach(app)
    internal val voiceStatus = coach.status
    private var foreground = false
    private fun read(): FitnessState {
        val start = runCatching { LocalDate.parse(prefs.getString("start", program.defaultStart.toString())) }.getOrDefault(program.defaultStart)
        val done = prefs.getStringSet("completed", emptySet()).orEmpty().mapNotNull { it.toIntOrNull() }.filter { it in program.days.indices }.toSet()
        val day = prefs.getInt("day", -1)
        val step = prefs.getInt("step", 0)
        val gentle = prefs.getBoolean("session_gentle", false)
        val level = program.days.getOrNull(day)?.let { prefs.getInt("session_level", it.week).coerceIn(1,it.week) } ?: 1
        val session = if (day in program.days.indices && program.days[day].type in listOf("strength","cardio") &&
            step in program.steps(program.days[day], gentle, level).indices) Session(day, step, prefs.getInt("remaining", 0).coerceAtLeast(0), gentle = gentle, level = level) else null
        // Resume persisted countdown only on explicit tap, so a process restart never advances exercise unexpectedly.
        val feedback = runCatching { readFeedback(JSONObject(prefs.getString("feedback", "{}") ?: "{}"), done) }.getOrDefault(emptyMap())
        val gentleDays = prefs.getStringSet("gentle_days", emptySet()).orEmpty().mapNotNull { it.toIntOrNull() }.filter { it in done }.toSet()
        val pending = prefs.getInt("pending_feedback", -1).takeIf { it in done && it !in feedback }
        val repeated = runCatching { readLevels(JSONObject(prefs.getString("repeated_levels","{}") ?: "{}"), done) }.getOrDefault(emptyMap())
        return FitnessState(start, done, session, prefs.getBoolean("dark", false), prefs.getBoolean("sound_enabled", true), feedback, gentleDays, pending, prefs.getBoolean("voice_enabled",false), repeated)
    }
    private val mutable = MutableStateFlow(read())
    val state = mutable.asStateFlow()
    init {
        if (mutable.value.voiceEnabled) coach.prepare()
        viewModelScope.launch {
            while (true) {
                val s = mutable.value.session
                if (s != null && s.deadline > 0) {
                    val left = remainingSeconds(s.deadline, SystemClock.elapsedRealtime())
                    if (left != s.remaining || left == 0) {
                        save(mutable.value.copy(session = s.copy(remaining = left, deadline = if (left == 0) 0 else s.deadline)))
                        if (left == 0) { playCompletionTone(); speak("Время вышло. Продолжай, когда будешь готов.") }
                    }
                }
                delay(200)
            }
        }
    }
    private fun save(v: FitnessState) {
        val previous = mutable.value
        mutable.value = v
        val s = v.session
        prefs.edit().putString("start", v.start.toString()).putStringSet("completed", v.completed.map { it.toString() }.toSet())
            .putBoolean("dark", v.dark).putBoolean("sound_enabled", v.soundEnabled).putInt("day", s?.day ?: -1).putInt("step", s?.step ?: 0)
            .putInt("remaining", s?.remaining ?: 0).putBoolean("session_gentle", s?.gentle ?: false)
            .putString("feedback", feedbackJson(v.feedback).toString())
            .putStringSet("gentle_days", v.gentleDays.map { it.toString() }.toSet())
            .putInt("pending_feedback", v.pendingFeedback ?: -1).putInt("session_level",s?.level ?: 0)
            .putBoolean("voice_enabled",v.voiceEnabled).putString("repeated_levels",levelsJson(v.repeatedLevels).toString()).apply()
        if (previous.start != v.start || previous.completed != v.completed) WorkoutReminders.progressChanged(getApplication<Application>())
    }
    fun setStart(date: LocalDate) { if (mutable.value.session == null) save(mutable.value.copy(start = date, completed = emptySet(), feedback = emptyMap(), gentleDays = emptySet(), pendingFeedback = null, repeatedLevels = emptyMap())) }
    fun setDark(dark: Boolean) = save(mutable.value.copy(dark = dark))
    fun setSoundEnabled(enabled: Boolean) {
        save(mutable.value.copy(soundEnabled = enabled))
        if (!enabled) tone?.stopTone()
    }
    fun setForeground(active: Boolean) {
        foreground = active
        if (!active) coach.stop()
    }
    fun setVoiceEnabled(enabled: Boolean) {
        save(mutable.value.copy(voiceEnabled = enabled))
        if (enabled) coach.prepare() else coach.stop()
    }
    fun previewVoice() { speak("Привет! Двигайся спокойно, в своём темпе.") }
    private fun speak(text: String) {
        if (foreground && mutable.value.voiceEnabled) coach.speak(text)
    }
    private fun announceStep(s: Session) {
        val step = program.steps(program.days[s.day],s.gentle,s.level)[s.step]
        val dose = step.dose
        speak(if (dose != null) program.exercises.getValue(dose.id).name + ". " + spokenDose(dose)
            else when {
                step.title.startsWith("Отдых") -> "Отдых. Можно отдохнуть дольше."
                step.title == "Заминка" -> "Заминка. Дыши спокойно."
                else -> "Разминка. Начинай без спешки."
            })
    }
    private fun playCompletionTone() {
        if (!mutable.value.soundEnabled) return
        runCatching {
            val generator = tone ?: ToneGenerator(AudioManager.STREAM_MUSIC, 55).also { tone = it }
            generator.startTone(ToneGenerator.TONE_PROP_ACK, 250)
        }
    }
    override fun onCleared() {
        coach.close()
        tone?.release()
        tone = null
        super.onCleared()
    }
    // New workouts always use the scheduled normal plan. Legacy in-flight sessions
    // retain their saved parameters so updating cannot increase their load mid-workout.
    fun begin(day: Day) {
        if (mutable.value.session != null || day.index in mutable.value.completed || day.type !in listOf("strength","cardio")) return
        val session = Session(day.index, remaining = program.steps(day).first().seconds, gentle = false, level = day.week)
        save(mutable.value.copy(session = session))
        announceStep(session)
    }
    fun markDone(day: Day) { if (mutable.value.session == null && day.type in listOf("strength","cardio")) save(mutable.value.copy(completed = mutable.value.completed + day.index)) }
    fun toggleTimer() {
        val v = mutable.value
        val s = v.session ?: return
        if (s.remaining <= 0) return
        val now = SystemClock.elapsedRealtime()
        val updated = if (s.deadline > 0) s.copy(deadline = 0, remaining = remainingSeconds(s.deadline, now))
            else s.copy(deadline = now + s.remaining * 1000L)
        save(v.copy(session = updated))
        if (s.deadline > 0 && updated.remaining == 0) { playCompletionTone(); speak("Время вышло.") }
        else if (updated.deadline > 0) speak("Начинаем. В удобном темпе.")
        else speak("Пауза.")
    }
    fun extraRest() {
        val v = mutable.value
        val s = v.session ?: return
        val step = program.steps(program.days[s.day], s.gentle,s.level)[s.step]
        if (!step.title.startsWith("Отдых")) return
        val now = SystemClock.elapsedRealtime()
        val running = s.deadline > now
        val left = if (s.deadline > 0) remainingSeconds(s.deadline, now) else s.remaining
        save(v.copy(session = s.copy(remaining = left + 30, deadline = if (running) s.deadline + 30000L else 0L)))
        if (s.deadline > 0 && !running) playCompletionTone()
    }
    fun next(skipOptional: Boolean = false) {
        val v = mutable.value
        val s = v.session ?: return
        val steps = program.steps(program.days[s.day], s.gentle,s.level)
        var next = s.step + 1
        if (skipOptional) while (next < steps.size && steps[next].optional) next++
        if (next >= steps.size) {
            save(v.copy(completed = v.completed + s.day, session = null,
                gentleDays = if(s.gentle) v.gentleDays + s.day else v.gentleDays, pendingFeedback = s.day,
                repeatedLevels = if(s.level < program.days[s.day].week) v.repeatedLevels + (s.day to s.level) else v.repeatedLevels))
            speak("Занятие завершено. Спасибо, что позанимался! Теперь можно отдохнуть.")
        } else {
            val updated = s.copy(step = next, remaining = steps[next].seconds, deadline = 0)
            save(v.copy(session = updated))
            announceStep(updated)
        }
    }
    private fun feedbackJson(values: Map<Int,String>): JSONObject = JSONObject().apply {
        values.forEach { (day, value) -> put(day.toString(), value) }
    }
    private fun readFeedback(o: JSONObject, done: Set<Int>): Map<Int,String> {
        require(o.length() <= 32)
        return o.keys().asSequence().associate { key ->
            val day = key.toInt()
            val value = o.getString(key)
            require(day in done && value in feedbackLabels)
            day to value
        }
    }
    fun rateSession(value: String?) {
        val v = mutable.value
        val day = v.pendingFeedback ?: return
        require(value == null || value in feedbackLabels)
        save(v.copy(feedback = if(value == null) v.feedback else v.feedback + (day to value), pendingFeedback = null))
    }
    private fun levelsJson(values: Map<Int,Int>): JSONObject = JSONObject().apply {
        values.forEach { (day,level) -> put(day.toString(),level) }
    }
    private fun readLevels(o: JSONObject, done: Set<Int>): Map<Int,Int> {
        require(o.length() <= 32)
        return o.keys().asSequence().associate { key ->
            val day = key.toInt()
            val level = o.getInt(key)
            require(day in done && level in 1 until program.days[day].week)
            day to level
        }
    }
    fun exportProgress(): String {
        val v = mutable.value
        return JSONObject().put("schema",1).put("package","com.miroslavfitness.app")
            .put("start",v.start.toString()).put("completed",JSONArray(v.completed.sorted()))
            .put("dark",v.dark).put("soundEnabled",v.soundEnabled)
            .put("feedback",feedbackJson(v.feedback)).put("gentleDays",JSONArray(v.gentleDays.sorted()))
            .put("voiceEnabled",v.voiceEnabled).put("repeatedLevels",levelsJson(v.repeatedLevels))
            .put("remindersEnabled",WorkoutReminders.settings(getApplication<Application>()).enabled)
            .put("reminderTime",WorkoutReminders.settings(getApplication<Application>()).time.toString()).toString(2)
    }
    fun importProgress(raw: String) {
        require(mutable.value.session == null) { "Сначала заверши занятие." }
        val o = JSONObject(raw)
        require(o.getInt("schema") == 1 && o.getString("package") == "com.miroslavfitness.app") { "Неизвестный формат копии." }
        val start = LocalDate.parse(o.getString("start"))
        require(start.year in 1900..2200)
        val a = o.getJSONArray("completed")
        require(a.length() <= 32)
        val completed = (0 until a.length()).map { a.getInt(it) }.toSet()
        require(completed.all { it in program.days.indices && program.days[it].type in listOf("strength","cardio") }) { "Некорректные отметки." }
        val reminderTime = if(o.has("reminderTime")) java.time.LocalTime.parse(o.getString("reminderTime")) else null
        val feedback = readFeedback(o.optJSONObject("feedback") ?: JSONObject(), completed)
        val gentleArray = o.optJSONArray("gentleDays") ?: JSONArray()
        require(gentleArray.length() <= 32)
        val gentleDays = (0 until gentleArray.length()).map { gentleArray.getInt(it) }.toSet()
        require(completed.containsAll(gentleDays))
        val repeated = readLevels(o.optJSONObject("repeatedLevels") ?: JSONObject(),completed)
        val voice = o.optBoolean("voiceEnabled",false)
        save(FitnessState(start,completed,null,o.getBoolean("dark"),o.getBoolean("soundEnabled"),feedback,gentleDays,voiceEnabled=voice,repeatedLevels=repeated))
        if(voice) coach.prepare() else coach.stop()
        if(reminderTime != null) WorkoutReminders.set(getApplication<Application>(),o.optBoolean("remindersEnabled",false),reminderTime)
    }
    fun stop() { coach.stop(); save(mutable.value.copy(session = null)) }
    fun reset() = save(mutable.value.copy(completed = emptySet(), session = null, feedback = emptyMap(), gentleDays = emptySet(), pendingFeedback = null,repeatedLevels=emptyMap()))
}
