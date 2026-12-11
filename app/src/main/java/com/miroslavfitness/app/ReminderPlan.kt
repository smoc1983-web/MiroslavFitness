package com.miroslavfitness.app

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

internal data class ReminderOccurrence(val day: Day, val at: ZonedDateTime)

internal fun reminderKey(start: LocalDate, day: Day): String = "$start:${day.index}"

internal fun nextWorkoutReminder(days: List<Day>, start: LocalDate, completed: Set<Int>,
    time: LocalTime, now: ZonedDateTime, lastDelivered: String? = null): ReminderOccurrence? =
    days.asSequence()
        .filter { it.type == "strength" || it.type == "cardio" }
        .filter { it.index !in completed && reminderKey(start, it) != lastDelivered }
        .map { ReminderOccurrence(it, start.plusDays(it.index.toLong()).atTime(time).atZone(now.zone)) }
        .filter { it.at.isAfter(now) }
        .minByOrNull { it.at.toInstant() }
