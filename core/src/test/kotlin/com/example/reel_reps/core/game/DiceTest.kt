package com.example.reel_reps.core.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiceTest {
    private fun numbers(seed: Long, serial: Long) = Dice.forCast(seed, serial).let { dice -> List(5) { dice.next() } }

    @Test
    fun theSameSeedAndSerialGiveTheSameNumbers() {
        assertEquals(numbers(42, 7), numbers(42, 7))
        assertNotEquals(numbers(42, 7), numbers(42, 8))
        assertNotEquals(numbers(42, 7), numbers(43, 7))
    }

    @Test
    fun aCastDoesNotGoOnWithTheNumbersOfTheNext() {
        assertEquals(500, (1L..100).flatMap { numbers(1, it) }.toSet().size)
    }

    @Test
    fun numbersAreSpreadEvenlyFrom0Until1() {
        val first = (1L..20_000).map { Dice.forCast(-3, it).next() }
        assertTrue(first.all { it >= 0.0 && it < 1.0 })
        for (tenth in 0..9) assertEquals(2_000.0, first.count { (it * 10).toInt() == tenth }.toDouble(), 200.0)
    }
}
