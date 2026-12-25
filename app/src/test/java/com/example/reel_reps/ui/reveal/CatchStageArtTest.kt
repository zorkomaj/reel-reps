package com.example.reel_reps.ui.reveal

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelMap
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The hashes come from a separate port of the mockup's code, whose rays equal its two pictures pixel for
 * pixel. A plain rectangle stands for the animal.
 */
class CatchStageArtTest {
    private fun hash(map: PixelMap): String {
        var hash = 0x811c9dc5.toInt()
        for (argb in map.argb) {
            for (byte in listOf(argb shr 16, argb shr 8, argb, argb shr 24)) {
                hash = (hash xor (byte and 0xff)) * 0x01000193
            }
        }
        return hash.toUInt().toString(16).padStart(8, '0')
    }

    private fun block(color: Color, w: Int, h: Int) = PixelMap(w, h, IntArray(w * h) { color.toArgb() })

    private fun drawings(color: Color, w: Int, h: Int) = CatchDrawings(block(color, w, h), listOf(block(color, 26, 11)))

    @Test
    fun aRareFishAtRest() = assertEquals(
        "f909d671",
        hash(CatchStageArt.paint(StageStep.Fish(null), drawings(Pal.plum, 80, 30), false, Pal.aqua, Pal.white, 1.3)),
    )

    @Test
    fun aShinyOneSparkles() = assertEquals(
        "58831f10",
        hash(CatchStageArt.paint(StageStep.Fish(null), drawings(Pal.plum, 60, 21), true, Pal.sand, Pal.white, 7.7)),
    )

    @Test
    fun theBurst() = assertEquals(
        "62002194",
        hash(CatchStageArt.paint(StageStep.Fish(.249 * 70), drawings(Pal.yellow, 80, 46), false, Pal.plum, Pal.violet, 40.0)),
    )

    @Test
    fun aSilhouette() = assertEquals(
        "4187d95d",
        hash(CatchStageArt.paint(StageStep.Silhouette(0), drawings(Pal.plum, 80, 30), false, Pal.aqua, Pal.white, 2.0)),
    )

    @Test
    fun theFlash() = assertEquals(
        "d2efc355",
        hash(CatchStageArt.paint(StageStep.Flash, null, false, Pal.aqua, Pal.white, 2.0)),
    )
}
