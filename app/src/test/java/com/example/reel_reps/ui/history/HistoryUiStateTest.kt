package com.example.reel_reps.ui.history

import org.junit.Assert.assertEquals
import org.junit.Test

class HistoryUiStateTest {
    @Test
    fun durations() {
        val minute = 60_000L
        assertEquals("48m", durationText(48 * minute + 59_999))
        assertEquals("59m", durationText(60 * minute - 1))
        assertEquals("1h 00m", durationText(60 * minute))
        assertEquals("1h 05m", durationText(65 * minute))
        assertEquals("12h 40m", durationText(760 * minute))
        assertEquals("0m", durationText(-minute))
    }
}
