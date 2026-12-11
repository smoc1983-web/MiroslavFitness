package com.miroslavfitness.app
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class CoordinationTest {
    @Test fun optionalGameDoesNotChangeNormalWorkout() {
        val day=Day(0,1,"strength")
        val dose=Dose("wall_pushup",5,"reps",false,null)
        val p=Program(LocalDate.of(2026,12,10),listOf(day),listOf(Week(1,"",1,1,listOf(dose))),
            emptyMap(),emptyList(),listOf(dose),"cool",emptyList())
        val game=Dose("balance_wall",10,"seconds",true,null)
        val expanded=p.copy(coordination=listOf(game))
        assertEquals(p.steps(day),expanded.steps(day))
        assertEquals(p.steps(day.copy(type="cardio")),expanded.steps(day.copy(type="cardio")))
        assertEquals("10 сек. на сторону",game.label())
    }
}
