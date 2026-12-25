package com.example.reel_reps.ui.history

import org.junit.Assert.assertEquals
import org.junit.Test

class HistoryUiStateTest {
    @Test
    fun aRoutineNameIsCutToItsLength() {
        assertEquals("Push day", routineName(" Push day ", emptyList()))
        assertEquals("Upper body and some", routineName("Upper body and some arms", emptyList()))
        // An emoji is two characters, and is not cut in half.
        assertEquals("Nineteen letters ab", routineName("Nineteen letters ab\uD83D\uDCAA", emptyList()))
    }

    @Test
    fun aRoutineNameInUseGetsANumber() {
        assertEquals("Push day 2", routineName("Push day", listOf("Push day")))
        assertEquals("Push day 4", routineName("Push day", listOf("Push day", "Push day 2", "Push day 3")))
        assertEquals("Upper body and som 2", routineName("Upper body and some arms", listOf("Upper body and some")))
    }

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
