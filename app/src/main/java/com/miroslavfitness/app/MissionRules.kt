package com.miroslavfitness.app

internal fun missionName(id: String, fallback: String): String = when(id) {
    "balance_wall" -> "Статуя"
    "march" -> "Марш героя"
    "cross_knee" -> "Перекрёстные движения"
    "shadow_box" -> "Бой с тенью"
    "calf_raise" -> "На цыпочках"
    "arm_circles" -> "Ветряная мельница"
    "heel_to_toe" -> "По канату"
    "side_steps" -> "Шаги краба"
    "soft_hops" -> "Тихие прыжки"
    "w_raise" -> "Крылья героя"
    "imaginary_rope" -> "Невидимая скакалка"
    else -> fallback
}

internal fun missionSideLabel(id: String, side: Int): String =
    if(id == "balance_wall") {
        if(side == 0) "Первая нога" else "Другая нога"
    } else if(id == "side_steps") {
        if(side == 0) "Шаги вправо" else "Шаги влево"
    } else {
        if(side == 0) "Первая сторона" else "Другая сторона"
    }

internal fun nextMissionRep(remaining: Int): Int = (remaining - 1).coerceAtLeast(0)

internal fun missionAspectRatio(id: String): Float = when(id) {
    "heel_to_toe","side_steps","soft_hops","w_raise","imaginary_rope" -> 4f / 3f
    else -> 2f
}
