package com.miroslavfitness.app
import org.junit.Assert.*
import org.junit.Test
class MissionRulesTest {
    @Test fun repetitionCounterCannotGoNegative() {
        assertEquals(5,nextMissionRep(6))
        assertEquals(0,nextMissionRep(1))
        assertEquals(0,nextMissionRep(0))
    }
    @Test fun namesAndSidesMatchExercise() {
        assertEquals("Статуя",missionName("balance_wall",""))
        assertEquals("Марш героя",missionName("march",""))
        assertEquals("Первая нога",missionSideLabel("balance_wall",0))
        assertEquals("Другая сторона",missionSideLabel("cross_knee",1))
    }
}
