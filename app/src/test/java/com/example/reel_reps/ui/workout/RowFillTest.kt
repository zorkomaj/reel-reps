package com.example.reel_reps.ui.workout

import org.junit.Assert.assertEquals
import org.junit.Test

class RowFillTest {
    @Test
    fun uncoversInFourStepsOf75Milliseconds() {
        val expected = mapOf(
            0L to 0f, 74L to 0f,
            75L to .25f, 149L to .25f,
            150L to .5f, 224L to .5f,
            225L to .75f, 299L to .75f,
            300L to 1f, 5_000L to 1f,
        )
        assertEquals(expected, expected.mapValues { (elapsedMs, _) -> rowFillFraction(elapsedMs) })
    }
}
