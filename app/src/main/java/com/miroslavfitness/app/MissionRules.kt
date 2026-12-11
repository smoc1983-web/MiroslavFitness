package com.miroslavfitness.app

internal fun missionName(id: String, fallback: String): String = when(id) {
    "balance_wall" -> "Статуя"
    "march" -> "Марш героя"
    "cross_knee" -> "Перекрёстные движения"
    "shadow_box" -> "Бой с тенью"
    "calf_raise" -> "На цыпочках"
    "arm_circles" -> "Ветряная мельница"
    else -> fallback
}

internal fun missionSideLabel(id: String, side: Int): String =
    if(id == "balance_wall") {
        if(side == 0) "Первая нога" else "Другая нога"
    } else {
        if(side == 0) "Первая сторона" else "Другая сторона"
    }

internal fun nextMissionRep(remaining: Int): Int = (remaining - 1).coerceAtLeast(0)
