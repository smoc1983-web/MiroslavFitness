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
    @Test fun newMissionsHaveDistinctNamesAndCorrectFrameRatio() {
        val ids=listOf("heel_to_toe","side_steps","soft_hops","w_raise","imaginary_rope")
        assertEquals(5,ids.map { missionName(it,"unknown") }.toSet().size)
        assertTrue(ids.all { missionName(it,"unknown") != "unknown" })
        ids.forEach { assertEquals(4f/3f,missionAspectRatio(it),0.001f) }
        assertEquals(2f,missionAspectRatio("march"),0.001f)
        assertEquals("Шаги вправо",missionSideLabel("side_steps",0))
        assertEquals("Шаги влево",missionSideLabel("side_steps",1))
    }
}
