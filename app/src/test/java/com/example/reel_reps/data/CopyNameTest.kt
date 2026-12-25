package com.example.reel_reps.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CopyNameTest {
    @Test
    fun copiesAreCounted() {
        assertEquals("Push day (copy)", copyName("Push day", listOf("Push day")))
        assertEquals("Push day (copy 2)", copyName("Push day (copy)", listOf("Push day", "Push day (copy)")))
        assertEquals("Push day (copy 2)", copyName("Push day", listOf("Push day", "Push day (copy)")))
        assertEquals("Push day (copy)", copyName("Push day (copy 2)", listOf("Push day", "Push day (copy 2)")))
    }

    @Test
    fun aLongNameIsCutBetweenCharacters() {
        assertEquals("Push day at t (copy)", copyName("Push day at the gym", listOf("Push day at the gym")))
        // The emoji is two Chars, the 13th and the 14th; the accent is a Char of its own.
        assertEquals("Twelve chars (copy)", copyName("Twelve chars\uD83D\uDC1F fish", listOf("x")))
        assertEquals("Twelve chars (copy)", copyName("Twelve charse\u0301 fish", listOf("x")))
        val names = mutableListOf("x".repeat(20))
        repeat(12) { names += copyName(names.last(), names) }
        assertEquals(names.toSet().size, names.size)
        assertTrue("$names", names.all { it.length <= RoutineRepository.MAX_NAME_LENGTH })
    }
}
