package com.miroslavfitness.app

import org.json.JSONObject
import org.json.JSONArray
import java.time.LocalDate

data class Dose(val id: String, val amount: Int, val unit: String, val perSide: Boolean, val max: Int?) {
    fun label(): String = (if (max != null) "$amount–$max" else "$amount") +
        (if (unit == "seconds") " сек." else " раз") + if (perSide) " на сторону" else ""
}
data class Exercise(val name: String, val image: String, val start: String, val execution: String, val safety: String,
    val animation: String? = null, val animationFrames: List<String> = emptyList(), val frameMs: Long = 680L)
data class Day(val index: Int, val week: Int, val type: String)
data class Week(val number: Int, val image: String, val sets: Int, val rounds: Int, val doses: List<Dose>)
data class Step(val title: String, val dose: Dose? = null, val seconds: Int = 0, val detail: String = "", val optional: Boolean = false)
data class Program(val defaultStart: LocalDate, val days: List<Day>, val weeks: List<Week>,
    val exercises: Map<String, Exercise>, val warmup: List<Dose>, val cardio: List<Dose>,
    val cooldown: String, val rules: List<String>, val coordination: List<Dose> = emptyList()) {
    fun date(start: LocalDate, index: Int): LocalDate = start.plusDays(index.toLong())
    fun steps(day: Day, gentle: Boolean = false, level: Int = day.week): List<Step> {
        require(day.type == "strength" || day.type == "cardio")
        val week = weeks[day.week - 1]
        val repeated = weeks[level.coerceIn(1, day.week) - 1]
        val planned = if (day.type == "strength") week.doses else cardio
        val previous = repeated.doses.associateBy { it.id }
        val adjusted = if (day.type == "strength" && repeated.number < week.number) planned.map { dose ->
            val old = previous[dose.id]
            if (old != null && old.unit == dose.unit && old.perSide == dose.perSide)
                dose.copy(amount = minOf(dose.amount, old.amount), max = null)
            else dose
        } else planned
        val doses = if (gentle) adjusted.map { gentleDose(it) } else adjusted
        val sets = if (gentle) 1 else if (day.type == "strength") minOf(week.sets, repeated.sets) else minOf(week.rounds, repeated.rounds)
        return buildList {
            add(Step("Разминка", detail = "Начни спокойно. Дыши свободно."))
            warmup.forEach { add(Step("Разминка", it, if (it.unit == "seconds") it.amount else 0)) }
            repeat(sets) { round ->
                if (round > 0) add(Step("Отдых между кругами", seconds = 90, detail = "Продолжай только по готовности.", optional = true))
                doses.forEachIndexed { index, dose ->
                    if (index > 0) add(Step("Отдых", seconds = if (gentle) 60 else 45, detail = "Можно отдохнуть дольше.", optional = round > 0))
                    add(Step("Круг ${round + 1} из $sets", dose, if (dose.unit == "seconds") dose.amount else 0, optional = round > 0))
                }
            }
            add(Step("Заминка", seconds = 120, detail = cooldown))
        }
    }
    companion object {
        private fun <T> JSONArray.list(transform: (Int) -> T): List<T> = (0 until length()).map(transform)
        private fun doses(a: JSONArray): List<Dose> = a.list { i ->
            val o = a.getJSONObject(i)
            Dose(o.getString("exercise_id"), o.getInt("amount"), o.getString("unit"),
                o.getBoolean("per_side"), if (o.has("max_amount")) o.getInt("max_amount") else null)
        }
        fun parse(text: String): Program {
            val root = JSONObject(text)
            require(root.getInt("schema_version") == 1)
            val lib = root.getJSONObject("exercise_library")
            val exercises = lib.keys().asSequence().associateWith { key ->
                val o = lib.getJSONObject(key)
                Exercise(o.getString("name"), o.getString("illustration"), o.getString("starting_position"),
                    o.getString("execution"), o.getString("technique_and_safety"),
                    o.optString("animation", "").takeIf { it.isNotBlank() },
                    o.optJSONArray("animation_frames")?.let { frames -> frames.list { frames.getString(it) } }.orEmpty(),
                    o.optLong("animation_frame_ms", 680L))
            }
            val a = root.getJSONArray("weeks")
            val days = mutableListOf<Day>()
            val start = LocalDate.parse(root.getString("start_date"))
            val weeks = a.list { i ->
                val w = a.getJSONObject(i)
                require(w.getInt("week") == i + 1)
                val d = w.getJSONArray("days")
                require(d.length() == 7)
                d.list { j ->
                    val o = d.getJSONObject(j)
                    require(LocalDate.parse(o.getString("date")) == start.plusDays(days.size.toLong()))
                    days.add(Day(days.size, i + 1, o.getString("type")))
                }
                Week(i + 1, w.getString("poster"), w.getInt("strength_sets"), w.getInt("cardio_rounds"), doses(w.getJSONArray("strength_exercises")))
            }
            val warmup = doses(root.getJSONArray("warmup"))
            val cardio = doses(root.getJSONArray("cardio_exercises"))
            val coordination = root.optJSONArray("coordination_games")?.let { doses(it) }.orEmpty()
            require(days.size == 56 && weeks.size == 8 && days.count { it.type == "strength" } == 24 && days.count { it.type == "cardio" } == 8)
            require(days.zipWithNext().none { (a,b) -> a.type == "strength" && b.type == "strength" })
            require((warmup + cardio + weeks.flatMap { it.doses } + coordination).all { it.id in exercises && it.amount > 0 && it.unit in listOf("reps","seconds") })
            val rules = root.getJSONArray("rules")
            return Program(start, days, weeks, exercises, warmup, cardio, root.getString("cooldown"), rules.list { rules.getString(it) }, coordination)
        }
    }
}
fun dayLabel(type: String) = when(type) {
    "strength" -> "Силовая"
    "cardio" -> "Кардио"
    "active" -> "Прогулка / игры"
    else -> "Отдых"
}
