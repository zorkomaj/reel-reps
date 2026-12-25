package com.example.reel_reps.ui.exercises

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseTextTest {
    @Test
    fun aSearchMatchesEveryWordAnywhereInTheName() {
        for (query in listOf("", "chest", "CHE", "ress", "machine press", "press  ch")) {
            assertTrue(query, matchesSearch("Chest Press (Machine)", query))
        }
        for (query in listOf("chest fly", "chestpress", "%")) {
            assertFalse(query, matchesSearch("Chest Press (Machine)", query))
        }
    }

    @Test
    fun aNameMustBeThereAndNew() {
        val taken = listOf("Bench Press", "Squat")
        assertNull(nameProblem("Bench Press 2", taken))
        assertEquals("Give it a name.", nameProblem("   ", taken))
        assertEquals("You already have one with this name.", nameProblem(" bench PRESS ", taken))
    }
}
