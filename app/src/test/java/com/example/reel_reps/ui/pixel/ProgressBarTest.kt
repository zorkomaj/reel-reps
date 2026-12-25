package com.example.reel_reps.ui.pixel

import org.junit.Assert.assertEquals
import org.junit.Test

class ProgressBarTest {
    private val grid = PixelMetrics(windowWidthPx = 824, realDensity = 2f)
    private val phone = PixelMetrics(windowWidthPx = 1080, realDensity = 2.625f)

    /** Today's bar is 162 units wide, the journal's 356; the mockup fills 156 and 53 of them. */
    @Test
    fun theFillEndsOnTheUnitItEndsOnInTheMockup() {
        assertEquals(156 * 2f, grid.fillEndPx(162 * 2f, 0.965f))
        assertEquals(156 * 2.5f, phone.fillEndPx(162 * 2.5f, 0.965f))
        assertEquals(53 * 2f, grid.fillEndPx(356 * 2f, 12 / 80f))
    }

    @Test
    fun anEmptyBarIsEmptyAndAFullOneFull() {
        for (metrics in listOf(grid, phone)) for (width in listOf(324f, 405f, 712f, 713f)) {
            assertEquals(0f, metrics.fillEndPx(width, 0f))
            assertEquals(0f, metrics.fillEndPx(width, -1f))
            assertEquals(width, metrics.fillEndPx(width, 1f))
            assertEquals(width, metrics.fillEndPx(width, 2f))
        }
    }

    @Test
    fun theFillNeverLeavesTheBar() {
        for (width in 700..720) for (step in 0..1000) {
            val end = phone.fillEndPx(width.toFloat(), step / 1000f)
            assert(end in 0f..width.toFloat()) { "$end of $width at $step" }
        }
    }
}
