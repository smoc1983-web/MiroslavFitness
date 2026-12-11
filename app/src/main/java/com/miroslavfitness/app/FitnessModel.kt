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

data class Session(val day: Int, val step: Int = 0, val remaining: Int = 0, val deadline: Long = 0L, val gentle: Boolean = false)
data class FitnessState(val start: LocalDate, val completed: Set<Int> = emptySet(), val session: Session? = null, val dark: Boolean = false, val soundEnabled: Boolean = true, val feedback: Map<Int,String> = emptyMap(), val gentleDays: Set<Int> = emptySet(), val pendingFeedback: Int? = null)
class FitnessModel(app: Application) : AndroidViewModel(app) {
    val program = Program.parse(app.assets.open("program.json").bufferedReader().use { it.readText() })
    private val prefs = app.getSharedPreferences("fitness_v1", 0)
    private var tone: ToneGenerator? = null
    private fun read(): FitnessState {
        val start = runCatching { LocalDate.parse(prefs.getString("start", program.defaultStart.toString())) }.getOrDefault(program.defaultStart)
        val done = prefs.getStringSet("completed", emptySet()).orEmpty().mapNotNull { it.toIntOrNull() }.filter { it in program.days.indices }.toSet()
        val day = prefs.getInt("day", -1)
        val step = prefs.getInt("step", 0)
        val gentle = prefs.getBoolean("session_gentle", false)
        val session = if (day in program.days.indices && program.days[day].type in listOf("strength","cardio") &&
            step in program.steps(program.days[day], gentle).indices) Session(day, step, prefs.getInt("remaining", 0).coerceAtLeast(0), gentle = gentle) else null
        // Resume persisted countdown only on explicit tap, so a process restart never advances exercise unexpectedly.
        val feedback = runCatching { readFeedback(JSONObject(prefs.getString("feedback", "{}") ?: "{}"), done) }.getOrDefault(emptyMap())
        val gentleDays = prefs.getStringSet("gentle_days", emptySet()).orEmpty().mapNotNull { it.toIntOrNull() }.filter { it in done }.toSet()
        val pending = prefs.getInt("pending_feedback", -1).takeIf { it in done && it !in feedback }
        return FitnessState(start, done, session, prefs.getBoolean("dark", false), prefs.getBoolean("sound_enabled", true), feedback, gentleDays, pending)
    }
    private val mutable = MutableStateFlow(read())
    val state = mutable.asStateFlow()
    init {
        viewModelScope.launch {
            while (true) {
                val s = mutable.value.session
                if (s != null && s.deadline > 0) {
                    val left = remainingSeconds(s.deadline, SystemClock.elapsedRealtime())
                    if (left != s.remaining || left == 0) {
                        save(mutable.value.copy(session = s.copy(remaining = left, deadline = if (left == 0) 0 else s.deadline)))
                        if (left == 0) playCompletionTone()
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
            .putInt("pending_feedback", v.pendingFeedback ?: -1).apply()
        if (previous.start != v.start || previous.completed != v.completed) WorkoutReminders.progressChanged(getApplication<Application>())
    }
    fun setStart(date: LocalDate) { if (mutable.value.session == null) save(mutable.value.copy(start = date, completed = emptySet(), feedback = emptyMap(), gentleDays = emptySet(), pendingFeedback = null)) }
    fun setDark(dark: Boolean) = save(mutable.value.copy(dark = dark))
    fun setSoundEnabled(enabled: Boolean) {
        save(mutable.value.copy(soundEnabled = enabled))
        if (!enabled) tone?.stopTone()
    }
    private fun playCompletionTone() {
        if (!mutable.value.soundEnabled) return
        runCatching {
            val generator = tone ?: ToneGenerator(AudioManager.STREAM_MUSIC, 55).also { tone = it }
            generator.startTone(ToneGenerator.TONE_PROP_ACK, 250)
        }
    }
    override fun onCleared() {
        tone?.release()
        tone = null
        super.onCleared()
    }
    fun begin(day: Day, gentle: Boolean = false) {
        if (mutable.value.session != null || day.index in mutable.value.completed || day.type !in listOf("strength","cardio")) return
        save(mutable.value.copy(session = Session(day.index, remaining = program.steps(day,gentle).first().seconds, gentle = gentle)))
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
        if (s.deadline > 0 && updated.remaining == 0) playCompletionTone()
    }
    fun extraRest() {
        val v = mutable.value
        val s = v.session ?: return
        val step = program.steps(program.days[s.day], s.gentle)[s.step]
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
        val steps = program.steps(program.days[s.day], s.gentle)
        var next = s.step + 1
        if (skipOptional) while (next < steps.size && steps[next].optional) next++
        if (next >= steps.size) save(v.copy(completed = v.completed + s.day, session = null,
            gentleDays = if(s.gentle) v.gentleDays + s.day else v.gentleDays, pendingFeedback = s.day))
        else save(v.copy(session = s.copy(step = next, remaining = steps[next].seconds, deadline = 0)))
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
    fun exportProgress(): String {
        val v = mutable.value
        return JSONObject().put("schema",1).put("package","com.miroslavfitness.app")
            .put("start",v.start.toString()).put("completed",JSONArray(v.completed.sorted()))
            .put("dark",v.dark).put("soundEnabled",v.soundEnabled)
            .put("feedback",feedbackJson(v.feedback)).put("gentleDays",JSONArray(v.gentleDays.sorted()))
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
        save(FitnessState(start,completed,null,o.getBoolean("dark"),o.getBoolean("soundEnabled"),feedback,gentleDays))
        if(reminderTime != null) WorkoutReminders.set(getApplication<Application>(),o.optBoolean("remindersEnabled",false),reminderTime)
    }
    fun stop() = save(mutable.value.copy(session = null))
    fun reset() = save(mutable.value.copy(completed = emptySet(), session = null, feedback = emptyMap(), gentleDays = emptySet(), pendingFeedback = null))
}
