package com.miroslavfitness.app
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class AdventureTest {
    @Test fun gentleNeverIncreasesDose() {
        for(n in 1..60) {
            val d=Dose("x",n,"seconds",true,n+1)
            val g=gentleDose(d)
            assertTrue(g.amount in 1..n)
            assertNull(g.max)
            assertEquals(d.perSide,g.perSide)
            assertEquals(d.unit,g.unit)
        }
    }
    @Test fun gentleUsesOnlyOneRoundAndMoreRest() {
        val day=Day(0,1,"strength")
        val doses=listOf(Dose("a",8,"reps",false,null),Dose("b",20,"seconds",false,null))
        val p=Program(LocalDate.of(2026,12,10),listOf(day),listOf(Week(1,"",2,3,doses)),emptyMap(),emptyList(),emptyList(),"cool",emptyList())
        val regular=p.steps(day)
        val gentle=p.steps(day,true)
        assertEquals(4,regular.count { it.dose!=null })
        assertEquals(2,gentle.count { it.dose!=null })
        assertEquals(60,gentle.first { it.title=="Отдых" }.seconds)
        assertEquals(15,gentle.first { it.dose?.id=="b" }.seconds)
        assertEquals("Заминка",gentle.last().title)
    }
    @Test fun hardFeedbackSuggestsGentleButDoesNotChangePlan() {
        assertTrue(recommendGentle(setOf(0,2),mapOf(0 to "ok",2 to "hard")))
        assertFalse(recommendGentle(setOf(0,2),mapOf(0 to "hard",2 to "easy")))
        assertFalse(recommendGentle(emptySet(),emptyMap()))
    }
}
