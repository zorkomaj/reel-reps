package com.example.reel_reps.core.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TankRulesTest {
    @Test
    fun theTankGrowsWithTheSpeciesCaught() {
        assertEquals(listOf(4, 4, 5, 6, 23, 24, 24), listOf(0, 14, 15, 30, 299, 300, 600).map { TankRules.places(it) })
    }

    @Test
    fun lengthsAreToScaleUpTo60CmAndCompressedAbove() {
        assertEquals(21, TankRules.bodyLength(200))
        assertEquals(48, TankRules.bodyLength(460))
        assertEquals(63, TankRules.bodyLength(600))
        assertEquals(63, TankRules.bodyLength(601))
        assertEquals(96, TankRules.bodyLength(4800))
    }

    @Test
    fun theSmallestCanBeSeenAndTheLargestFits() {
        assertEquals(10, TankRules.bodyLength(5))
        assertEquals(120, TankRules.bodyLength(30_000))
        assertTrue((5..30_000).map(TankRules::bodyLength).zipWithNext().all { (a, b) -> a <= b })
    }
}
