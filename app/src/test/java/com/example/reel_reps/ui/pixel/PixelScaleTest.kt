package com.example.reel_reps.ui.pixel

import org.junit.Assert.assertEquals
import org.junit.Test

class PixelScaleTest {
    @Test
    fun artPixelIsAWholeNumberOfDevicePixels() {
        assertEquals(5, PixelGrid.artPx(1080))
        assertEquals(4, PixelGrid.artPx(824))
        assertEquals(1, PixelGrid.artPx(100))
    }

    @Test
    fun unitIsHalfAnArtPixel() {
        assertEquals(2.5f, PixelGrid.unitPx(1080))
        assertEquals(2f, PixelGrid.unitPx(824))
    }

    @Test
    fun spriteScalesAreWholeNumbers() {
        assertEquals(listOf(3, 5, 8, 10, 13), (1..5).map { PixelGrid.spritePx(it, artPx = 5) })
        assertEquals(listOf(2, 4, 6, 8, 10), (1..5).map { PixelGrid.spritePx(it, artPx = 4) })
    }

    @Test
    fun fontPixelsAreWholeNumbers() {
        assertEquals(listOf(2, 2, 4, 6, 8), TypeToken.entries.map { it.fontPixelPx(artPx = 4) })
        assertEquals(listOf(3, 3, 5, 7, 10), TypeToken.entries.map { it.fontPixelPx(artPx = 5) })
    }

    /** The table in UI spec 1.5; the browser drops the half of m's 21.5. */
    @Test
    fun baselinesAreThoseOfTheSpec() {
        fun baseline(token: TypeToken, lineHeight: Int) =
            PixelType.baselineUnits(PixelType.style(token, lineHeight, PixelMetrics(824, realDensity = 2f)))
        assertEquals(15f, baseline(TypeToken.S, 20))
        assertEquals(14f, baseline(TypeToken.S, 18))
        assertEquals(21f, baseline(TypeToken.M, 28))
        assertEquals(28f, baseline(TypeToken.L, 36))
        assertEquals(26f, baseline(TypeToken.L, 32))
        assertEquals(33f, baseline(TypeToken.XL, 36))
        assertEquals(47f, baseline(TypeToken.XXL, 54))
    }

    @Test
    fun columnIsCentredInTheWindow() {
        assertEquals(0, PixelMetrics(windowWidthPx = 824, realDensity = 2f).columnLeftPx)
        assertEquals(25, PixelMetrics(windowWidthPx = 1080, realDensity = 2.625f).columnLeftPx)
    }

    @Test
    fun realDpAreConvertedToUnits() {
        val grid = PixelMetrics(windowWidthPx = 1080, realDensity = 2.625f)
        assertEquals(48 * 2.625f, grid.unitsForRealDp(48f) * grid.unitPx, 0.001f)
    }
}
