package com.miroslavfitness.app

/** Monotonic milliseconds to whole seconds, rounding up while a countdown is active. */
internal fun remainingSeconds(deadlineMs: Long, nowMs: Long): Int {
    if (deadlineMs <= nowMs) return 0
    val diff = deadlineMs - nowMs
    return (diff / 1000L + if (diff % 1000L == 0L) 0L else 1L)
        .coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
}
