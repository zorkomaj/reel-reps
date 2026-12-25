package com.example.reel_reps.ui.journal

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelMap
import org.junit.Assert.assertEquals
import org.junit.Test

/** Expected pixels were worked out by hand from the drawing code in the UI spec, 5.9. */
class StageArtTest {
    private val animal = PixelMap(3, 3, IntArray(9) { Pal.red.toArgb() })

    private fun assertPixel(color: Color, map: PixelMap, x: Int, y: Int) =
        assertEquals("pixel $x, $y", color.toArgb().toUInt().toString(16), map[x, y].toUInt().toString(16))

    @Test
    fun theWater() {
        val stage = StageArt.frame(null, shiny = false, 1.3)
        assertEquals(95, stage.width)
        assertEquals(58, stage.height)
        assertPixel(Pal.white, stage, 0, 0)
        assertPixel(Pal.sea, stage, 46, 45)
        assertPixel(Pal.tan, stage, 46, 51)
        assertPixel(Pal.sand, stage, 46, 52)
        // The foot of the first weed, swayed by one.
        assertPixel(Pal.pine, stage, 6, 51)
        assertPixel(Pal.pine, stage, 7, 51)
        assertPixel(Pal.tan, stage, 5, 51)
    }

    @Test
    fun theAnimalBobsInTheMiddle() {
        val low = StageArt.frame(animal, shiny = false, .7)
        assertPixel(Pal.red, low, 46, 25)
        assertPixel(Pal.red, low, 48, 27)
        val high = StageArt.frame(animal, shiny = false, 1.3)
        assertPixel(Pal.red, high, 46, 24)
        assertPixel(Pal.red, high, 48, 26)
    }

    @Test
    fun aFrameLeavesNothingBehindForTheNext() {
        val first = StageArt.frame(null, shiny = false, 1.3).argb.toList()
        StageArt.frame(animal, shiny = true, 2.0)
        assertEquals(first, StageArt.frame(null, shiny = false, 1.3).argb.toList())
    }
}
