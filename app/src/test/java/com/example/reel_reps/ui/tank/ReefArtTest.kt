package com.example.reel_reps.ui.tank

import androidx.compose.ui.graphics.toArgb
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelMap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReefArtTest {
    /** The UI spec's check hash: FNV-1a over the RGBA bytes, row by row. */
    private fun hash(map: PixelMap): String {
        var hash = 0x811c9dc5.toInt()
        for (argb in map.argb) {
            for (byte in listOf(argb shr 16, argb shr 8, argb, argb shr 24)) hash = (hash xor (byte and 0xff)) * 0x01000193
        }
        return hash.toUInt().toString(16).padStart(8, '0')
    }

    @Test
    fun reefMatchesTheCheckHash() {
        assertEquals(194, ReefArt.reef.width)
        assertEquals(204, ReefArt.reef.height)
        assertEquals(39576, ReefArt.reef.argb.count { it != 0 })
        assertEquals("c80f2e49", hash(ReefArt.reef))
    }

    /**
     * The hashes are of a separate port of the mockup's code. At 4.15 seconds it matched the reference
     * picture in every pixel outside the boxes of the six fish.
     */
    @Test
    fun weedAndBubblesMatchTheReferencePicture() {
        assertEquals("4a12f53a", hash(ReefArt.scene(4.15, emptyList())))
        assertEquals("05f6e26d", hash(ReefArt.scene(1.3, emptyList())))
    }

    /** Black in front and plum behind, 9 wide, or 8 with the short tail. */
    private fun fish(shiny: Boolean = false): Swimmer {
        fun drawing(width: Int) = PixelMap(width, 3, IntArray(width * 3) { i ->
            (if (i % width == width - 1) Pal.black else Pal.plum).toArgb()
        })
        return Swimmer(drawing(9), drawing(8), shiny)
    }

    private fun PixelMap.columnsOf(argb: Int) = argb.let { wanted ->
        this.argb.indices.filter { this.argb[it] == wanted }.map { it % width }.distinct().sorted()
    }

    @Test
    fun fishFaceTheWayTheySwim() {
        val right = ReefArt.scene(6.0, listOf(fish())) // the middle is at 10 + 6 × 9 = 64
        assertEquals((60..67).toList(), right.columnsOf(Pal.plum.toArgb()))
        assertEquals(listOf(68), right.columnsOf(Pal.black.toArgb()))
        val left = ReefArt.scene(40.0, listOf(fish())) // 10 + 360, turned round at 264: 158
        assertEquals(listOf(153), left.columnsOf(Pal.black.toArgb()))
        assertEquals((154..161).toList(), left.columnsOf(Pal.plum.toArgb()))
    }

    @Test
    fun onlyShinyOnesSparkle() {
        fun yellows(shiny: Boolean) = ReefArt.scene(6.0, listOf(fish(shiny))).argb.count { it == Pal.yellow.toArgb() }
        assertEquals(0, yellows(shiny = false))
        assertTrue(yellows(shiny = true) > 0)
    }
}
