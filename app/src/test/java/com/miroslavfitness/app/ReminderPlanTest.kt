package com.miroslavfitness.app

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class ReminderPlanTest {
    private val start = LocalDate.of(2026,12,10)
    private val zone = ZoneId.of("Europe/Berlin")
    private val time = LocalTime.of(18,30)
    private val days = listOf(Day(0,1,"strength"),Day(1,1,"active"),Day(2,1,"cardio"),Day(3,1,"rest"),Day(4,1,"strength"))
    private fun now(index: Long, hour: Int) = start.plusDays(index).atTime(hour,0).atZone(zone)
    @Test fun picksTodayAtSelectedTime() {
        val next = nextWorkoutReminder(days,start,emptySet(),time,now(0,17))!!
        assertEquals(0,next.day.index)
        assertEquals(time,next.at.toLocalTime())
    }
    @Test fun skipsCompletedAndRestDays() {
        assertEquals(2,nextWorkoutReminder(days,start,setOf(0),time,now(0,17))!!.day.index)
        assertEquals(4,nextWorkoutReminder(days,start,emptySet(),time,now(2,19))!!.day.index)
    }
    @Test fun skipsDeliveredAndEndsWithProgram() {
        assertEquals(2,nextWorkoutReminder(days,start,emptySet(),time,now(0,17),reminderKey(start,days[0]))!!.day.index)
        assertNull(nextWorkoutReminder(days,start,emptySet(),time,now(5,9)))
    }
    @Test fun dateShiftMovesReminder() {
        val shifted = start.plusDays(2)
        assertEquals(shifted,nextWorkoutReminder(days,shifted,emptySet(),time,now(0,17))!!.at.toLocalDate())
    }
}
