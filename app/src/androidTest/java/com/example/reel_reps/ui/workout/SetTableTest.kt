package com.example.reel_reps.ui.workout

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.example.reel_reps.core.logging.Outcome
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.core.logging.SetPerf
import com.example.reel_reps.ui.pixel.LocalReducedMotion
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelGrid
import com.example.reel_reps.ui.pixel.PixelGridProvider
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** How the row of a freshly ticked set fills, on a clock that the test moves. */
class SetTableTest {
    @get:Rule
    val compose = createComposeRule()

    private var done by mutableStateOf(false)
    private var shown by mutableStateOf(true)

    private fun show(reducedMotion: Boolean = false) {
        compose.setContent {
            PixelGridProvider {
                CompositionLocalProvider(LocalReducedMotion provides reducedMotion) {
                    Box(Modifier.testTag("table").background(Pal.white)) {
                        if (shown) {
                            val perf = SetPerf(SetKind.WEIGHT_REPS, weightKg = 45.0, reps = 10)
                            val outcome = if (done) Outcome.MATCHED else null
                            val row = SetRow(1, "1", perf, perf, done, outcome, xp = 15)
                            SetTable(SetKind.WEIGHT_REPS, listOf(row), "Coast", null, null, {}, { _, _ -> }, {})
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
    }

    /** The colours just above the outcome strip, in the middle of each quarter of the row. */
    private fun quarters(): List<Color> {
        val pixels = compose.onNodeWithTag("table").captureToImage().toPixelMap()
        // The strip is 24 units high, with a line of 2 below it. The tick ends 2 units above it.
        val y = pixels.height - (27 * PixelGrid.unitPx(pixels.width)).toInt()
        return listOf(1, 3, 5, 7).map { pixels[pixels.width * it / 8, y] }
    }

    private fun filled(count: Int) = List(4 - count) { Pal.white } + List(count) { Pal.leaf }

    @Test
    fun aFreshTickUncoversTheRowFromTheRight() {
        show()
        done = true
        // Three frames for the row to notice, then once in the middle of every step of 75 ms.
        repeat(3) { compose.mainClock.advanceTimeByFrame() }
        assertEquals(filled(0), quarters())
        for (count in 1..4) {
            compose.mainClock.advanceTimeBy(80)
            assertEquals(filled(count), quarters())
        }
    }

    @Test
    fun aRowTickedAgainFillsFromTheStart() {
        show()
        done = true
        compose.mainClock.advanceTimeBy(500)
        assertEquals(filled(4), quarters())
        done = false
        compose.mainClock.advanceTimeByFrame()
        done = true
        compose.mainClock.advanceTimeByFrame()
        assertEquals(filled(0), quarters())
    }

    @Test
    fun reducedMotionShowsTheDoneRowAtOnce() {
        show(reducedMotion = true)
        done = true
        compose.mainClock.advanceTimeByFrame()
        assertEquals(filled(4), quarters())
    }

    @Test
    fun aRowThatIsAlreadyDoneDoesNotFillAgain() {
        done = true
        show()
        assertEquals(filled(4), quarters())
        // As when it is scrolled away and back.
        shown = false
        compose.mainClock.advanceTimeByFrame()
        shown = true
        compose.mainClock.advanceTimeByFrame()
        assertEquals(filled(4), quarters())
    }
}
