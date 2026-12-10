package com.miroslavfitness.app

import org.junit.Assert.assertEquals
import org.junit.Test

class CountdownTest {
    @Test fun roundsUpBeforeDeadline() {
        assertEquals(30, remainingSeconds(30000L, 0L))
        assertEquals(30, remainingSeconds(30000L, 1L))
        assertEquals(29, remainingSeconds(30000L, 1000L))
        assertEquals(1, remainingSeconds(30000L, 29999L))
    }
    @Test fun neverReturnsNegativeTime() {
        assertEquals(0, remainingSeconds(30000L, 30000L))
        assertEquals(0, remainingSeconds(30000L, 31000L))
        assertEquals(0, remainingSeconds(0L, 31000L))
    }
}
