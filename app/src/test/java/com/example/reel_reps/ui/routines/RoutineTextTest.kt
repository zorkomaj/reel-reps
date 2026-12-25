package com.example.reel_reps.ui.routines

import org.junit.Assert.assertEquals
import org.junit.Test

class RoutineTextTest {
    @Test
    fun movingStopsAtTheEnds() {
        val list = listOf("a", "b", "c")
        assertEquals(listOf("b", "a", "c"), list.moved(0, up = false))
        assertEquals(listOf("a", "c", "b"), list.moved(2, up = true))
        assertEquals(list, list.moved(0, up = true))
        assertEquals(list, list.moved(2, up = false))
        assertEquals(list, list.moved(-1, up = false))
    }

    @Test
    fun contentIsCountedInWords() {
        assertEquals("No exercises yet", contentText(0, 0))
        assertEquals("1 exercise · 1 set", contentText(1, 1))
        assertEquals("3 exercises · 9 sets", contentText(3, 9))
    }
}
