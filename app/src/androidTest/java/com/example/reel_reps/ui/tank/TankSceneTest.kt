package com.example.reel_reps.ui.tank

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.reel_reps.ui.PageTest
import com.example.reel_reps.ui.pixel.LocalReducedMotion
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelGridProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The moving picture alone, with a fish of the test's own database in it. */
class TankSceneTest : PageTest() {
    private fun showScene(reducedMotion: Boolean) {
        runBlocking { container.tank.put(0, container.catchFish(BASS)) }
        val vm = TankViewModel(container.tank)
        compose.setContent {
            CompositionLocalProvider(LocalReducedMotion provides reducedMotion) {
                PixelGridProvider {
                    val swimmers by vm.swimmers.collectAsStateWithLifecycle()
                    Box(Modifier.testTag("scene")) { TankScene(swimmers) }
                }
            }
        }
        // Before the first frame there is water only, without the sand on the ground.
        waitUntil { Pal.sand.toArgb() in picture() }
    }

    private fun picture(): IntArray {
        val image = compose.onNodeWithTag("scene").captureToImage()
        return IntArray(image.width * image.height).also { image.readPixels(it) }
    }

    /** The art goes by the phone's clock, its frames by that of the test. */
    private fun letTimePass() {
        repeat(10) {
            Thread.sleep(100)
            compose.mainClock.advanceTimeBy(100)
        }
        compose.waitForIdle()
    }

    @Test
    fun theTankMoves() {
        showScene(reducedMotion = false)
        val first = picture()
        waitUntil {
            letTimePass()
            !first.contentEquals(picture())
        }
    }

    @Test
    fun underReducedMotionNothingSwims() {
        showScene(reducedMotion = true)
        val first = picture()
        repeat(3) {
            letTimePass()
            assertTrue("the picture has changed", first.contentEquals(picture()))
        }
        assertFalse("nothing is drawn", first.all { it == first[0] })
    }
}
