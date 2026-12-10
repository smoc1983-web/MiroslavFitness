package com.miroslavfitness.app

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class ProgramTest {
    @Test fun doseFormatting() {
        assertEquals("5–10 раз", Dose("j",5,"reps",false,10).label())
        assertEquals("4 раз на сторону", Dose("b",4,"reps",true,null).label())
        assertEquals("30 сек.", Dose("p",30,"seconds",false,null).label())
    }
    @Test fun sessionUsesOptionalSecondRound() {
        val d=Day(0,1,"strength")
        val dose=Dose("x",5,"reps",false,null)
        val p=Program(LocalDate.of(2026,12,10),listOf(d),listOf(Week(1,"",2,1,listOf(dose))),emptyMap(),emptyList(),emptyList(),"cool",emptyList())
        val steps=p.steps(d)
        assertEquals(2,steps.count { it.dose==dose })
        assertTrue(steps.any { it.dose==dose && it.optional })
        assertEquals("Заминка",steps.last().title)
    }
}
