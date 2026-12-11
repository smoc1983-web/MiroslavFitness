package com.miroslavfitness.app

internal val adventureNames = listOf("Начало героя","Мастер равновесия","Быстрые ноги","Крепкая спина",
    "Новый уровень","Ловкий герой","Мастер движений","Финал приключения")
internal val adventureMessages = listOf(
    "Знакомимся с движениями. Не торопись, найди удобный темп.",
    "Двигайся плавно и сохраняй равновесие.",
    "Попробуй двигаться в удобном ритме.",
    "Держи корпус устойчиво и спокойно дыши.",
    "Дополнительный круг только если хочется и хватает сил.",
    "Замечай, какие движения стали удобнее.",
    "Главное — аккуратность, а не скорость.",
    "Выбирай любимые движения. Отдых тоже важен.")
internal val feedbackLabels = mapOf("easy" to "Легко", "ok" to "В самый раз", "hard" to "Тяжело")
internal fun gentleDose(dose: Dose): Dose =
    dose.copy(amount = (dose.amount * 3 / 4).coerceAtLeast(1), max = null)
internal fun recommendGentle(completed: Set<Int>, feedback: Map<Int, String>): Boolean =
    completed.filter { it in feedback }.maxOrNull()?.let { feedback[it] == "hard" } ?: false
internal fun adventureMinutes(week: Int, gentle: Boolean): String =
    if (gentle) "примерно 10–15 мин" else when (week) {
        1,2 -> "примерно 10–15 мин"
        3,4 -> "примерно 15–20 мин"
        5,6 -> "примерно 20–25 мин"
        else -> "примерно 20–30 мин"
    }
