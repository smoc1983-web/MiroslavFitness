package com.miroslavfitness.app

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class RepeatLevelTest {
    private val day=Day(14,3,"strength")
    private val earlier=listOf(Dose("a",8,"reps",false,null),Dose("b",30,"seconds",true,null))
    private val current=listOf(Dose("a",12,"reps",false,null),Dose("b",15,"seconds",true,null))
    private val p=Program(LocalDate.of(2026,12,10),listOf(day),
        listOf(Week(1,"",1,1,earlier),Week(2,"",1,1,earlier),Week(3,"",2,3,current)),
        emptyMap(),emptyList(),current,"cool",emptyList())
    @Test fun repeatNeverIncreasesDoseOrRounds() {
        val steps=p.steps(day,level=1).mapNotNull{it.dose}
        assertEquals(2,steps.size)
        assertEquals(8,steps[0].amount)
        assertEquals(15,steps[1].amount)
        assertTrue(steps[1].perSide)
    }
    @Test fun invalidFutureLevelClampsToCurrent() {
        assertEquals(p.steps(day),p.steps(day,level=8))
    }
    @Test fun gentleCanCombineWithRepeat() {
        assertEquals(6,p.steps(day,true,1).first{it.dose?.id=="a"}.dose!!.amount)
    }
    @Test fun cardioRepeatReducesRounds() {
        assertEquals(2,p.steps(day.copy(type="cardio"),level=1).count{it.dose!=null})
    }
    @Test fun speechKeepsSideAndRange() {
        assertEquals("от 5 до 10 повторений на каждую сторону.",spokenDose(Dose("x",5,"reps",true,10)))
    }
}
