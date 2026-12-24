package com.example.reel_reps.ui.shell

import org.junit.Assert.assertEquals
import org.junit.Test

class ElapsedTimeTest {
    @Test
    fun belowOneHour() {
        assertEquals("0:00", formatElapsed(0))
        assertEquals("0:00", formatElapsed(999))
        assertEquals("0:01", formatElapsed(1_000))
        assertEquals("24:10", formatElapsed((24 * 60 + 10) * 1_000L))
        assertEquals("59:59", formatElapsed(3_599_999))
    }

    @Test
    fun fromOneHour() {
        assertEquals("1:00:00", formatElapsed(3_600_000))
        assertEquals("1:02:33", formatElapsed((3_600 + 2 * 60 + 33) * 1_000L))
        assertEquals("25:00:05", formatElapsed((25 * 3_600 + 5) * 1_000L))
    }

    /** The clock can be set back while a workout runs. */
    @Test
    fun neverNegative() = assertEquals("0:00", formatElapsed(-5_000))

    @Test
    fun nextChangeIsAtTheNextWholeSecond() {
        assertEquals(1_000, msToNextSecond(0))
        assertEquals(1, msToNextSecond(1_999))
        assertEquals(500, msToNextSecond(-500))
    }
}
