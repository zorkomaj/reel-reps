package com.example.reel_reps.core.rest

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val NOW = 1_000_000L

class RestStateTest {
    private val rest = RestState(endsAtMs = NOW + 90_000, totalSec = 90, workoutExerciseId = 7, setId = 3)

    @Test
    fun startingAtEndsTheTotalLater() = assertEquals(rest, RestState.startingAt(NOW, 90, 7, 3))

    @Test
    fun withoutSecondsThereIsNoRest() {
        assertNull(RestState.startingAt(NOW, 0, 7, 3))
        assertNull(RestState.startingAt(NOW, -5, 7, 3))
    }

    /** The mockup rounds up: a second shows until it is over, and 0:00 only at the end. */
    @Test
    fun remainingSecondsAreRoundedUp() {
        val expected = mapOf(0L to 90, 1L to 90, 999L to 90, 1_000L to 89, 89_000L to 1, 89_999L to 1, 90_000L to 0)
        for ((elapsed, seconds) in expected) assertEquals("after $elapsed ms", seconds, rest.remainingSec(NOW + elapsed))
    }

    @Test
    fun remainingIsNeverNegativeNorMoreThanTheTotal() {
        assertEquals(0, rest.remainingSec(NOW + 10 * 60_000))
        assertEquals("the phone's clock was set back", 90, rest.remainingSec(NOW - 3_600_000))
    }

    @Test
    fun hasNotBegunWhenMoreIsLeftThanTheTotal() {
        assertTrue(rest.hasBegun(NOW))
        assertTrue(rest.hasBegun(NOW + 90_000))
        assertFalse(rest.hasBegun(NOW - 1))
    }

    @Test
    fun isOverFromTheEndTimeOn() {
        assertFalse(rest.isOver(NOW + 89_999))
        assertTrue(rest.isOver(NOW + 90_000))
        assertTrue(rest.isOver(NOW + 10_000_000))
    }

    @Test
    fun progressRunsFromNothingToOne() {
        for ((elapsed, progress) in mapOf(-5_000L to 0.0, 0L to 0.0, 45_000L to .5, 90_000L to 1.0, 99_000L to 1.0)) {
            assertEquals(progress, rest.progress(NOW + elapsed), 1e-9)
        }
    }

    /** The cast and the ending last as long as in the mockup's 5-second rest, whatever the total is. */
    @Test
    fun theCastAndTheEndingKeepTheirLength() {
        val phases = mapOf(
            0L to RestPhase.CASTING,
            449L to RestPhase.CASTING,
            450L to RestPhase.RESTING,
            88_899L to RestPhase.RESTING,
            88_900L to RestPhase.SETTLING,
            89_999L to RestPhase.SETTLING,
            90_000L to RestPhase.OVER,
        )
        for ((elapsed, phase) in phases) assertEquals("after $elapsed ms", phase, rest.phase(NOW + elapsed))
    }

    @Test
    fun aRestShorterThanBothSkipsTheBobbing() {
        val short = RestState.startingAt(NOW, 1, 7, 3)!!.copy(endsAtMs = NOW + 1_000)
        assertEquals(RestPhase.CASTING, short.phase(NOW + 449))
        assertEquals(RestPhase.SETTLING, short.phase(NOW + 450))
        assertEquals(RestPhase.OVER, short.phase(NOW + 1_000))
    }

    @Test
    fun theCastRunsFromNothingToOne() {
        for ((elapsed, progress) in mapOf(0L to 0.0, 225L to .5, 450L to 1.0, 5_000L to 1.0)) {
            assertEquals(progress, rest.castProgress(NOW + elapsed), 1e-9)
        }
    }
}
