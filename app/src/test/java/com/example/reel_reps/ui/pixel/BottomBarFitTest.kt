package com.example.reel_reps.ui.pixel

import java.io.File
import java.nio.ByteBuffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BottomBarFitTest {
    private val labels = mapOf(
        Dest.TODAY to "Today", Dest.JOURNAL to "Journal", Dest.WORKOUT to "Workout",
        Dest.AQUARIUM to "Aquarium", Dest.RECORDS to "Records",
    )

    /** Device pixels free on the left and right of the label's ink, inside the selected ground. */
    private fun room(windowWidthPx: Int, dest: Dest): Pair<Int, Int> {
        val metrics = PixelMetrics(windowWidthPx, realDensity = 2f)
        val fontPixel = TypeToken.S.fontPixelPx(metrics.artPx)
        val label = fontPixels(labels.getValue(dest)) * fontPixel
        val column = dest.ordinal
        val ground = if (dest == Dest.WORKOUT) metrics.centreGround(label) else metrics.selectedGround(column, label)
        val left = metrics.centredTextInColumn(column, label)
        // Every letter ends in one empty font pixel.
        return left - ground.left to ground.right - (left + label - fontPixel)
    }

    /** The mockup's own insets, in its units: nothing may shrink here, nor at any whole multiple of its type. */
    @Test
    fun theGroundsKeepTheirInsetWhereTheLabelsFit() {
        for (width in listOf(824, 1440)) for (dest in labels.keys - Dest.WORKOUT) {
            val metrics = PixelMetrics(width, realDensity = 2f)
            val start = 82.4f * dest.ordinal
            val label = fontPixels(labels.getValue(dest)) * TypeToken.S.fontPixelPx(metrics.artPx)
            val ground = metrics.selectedGround(dest.ordinal, label)
            assertEquals("$dest at $width", metrics.snappedPx(start + 6), metrics.snappedPx(start) + ground.left)
            assertEquals("$dest at $width", metrics.snappedPx(start + 76.4f), metrics.snappedPx(start) + ground.right)
        }
    }

    @Test
    fun onlyTheAquariumsGroundGrowsOnAPhone1080PixelsWide() {
        val metrics = PixelMetrics(1080, realDensity = 2.625f)
        val grown = (labels - Dest.WORKOUT).filter { (dest, label) ->
            metrics.selectedGround(dest.ordinal, fontPixels(label) * 3).left < metrics.inColumn(dest.ordinal, 6f)
        }
        assertEquals(setOf(Dest.AQUARIUM), grown.keys)
        assertEquals(5 to 8, room(1080, Dest.AQUARIUM))
    }

    @Test
    fun everySelectedLabelHasRoomOnBothSides() {
        for (width in listOf(720, 824, 1080, 1220, 1440)) for (dest in labels.keys) {
            val (left, right) = room(width, dest)
            if (width == 720 && dest == Dest.AQUARIUM) {
                // Too narrow even at the least inset: the type is a third larger than the art.
                assertEquals(-3 to -1, left to right)
                continue
            }
            assertTrue("$dest at $width: $left left, $right right", left >= 2 && right >= 2)
        }
    }

    /** Width of a text in font pixels of 75 font units, from the font's own tables. It has no kerning. */
    private fun fontPixels(text: String): Int {
        val font = ByteBuffer.wrap(File("src/main/res/font/jersey10_regular.ttf").readBytes())
        fun u16(at: Int) = font.getShort(at).toInt() and 0xffff
        fun table(tag: String) = (0 until u16(4)).map { 12 + 16 * it }
            .single { at -> String(CharArray(4) { font.get(at + it).toInt().toChar() }) == tag }
            .let { font.getInt(it + 8) }
        val cmap = table("cmap")
        val map = (0 until u16(cmap + 2)).map { cmap + font.getInt(cmap + 4 + 8 * it + 4) }.first { u16(it) == 4 }
        val segments = u16(map + 6) / 2
        val lastWidth = u16(table("hhea") + 34) - 1
        val widths = table("hmtx")
        return text.sumOf { char ->
            val segment = (0 until segments).first { char.code <= u16(map + 14 + 2 * it) }
            val start = u16(map + 16 + 2 * segments + 2 * segment)
            val delta = u16(map + 16 + 4 * segments + 2 * segment)
            val offsetAt = map + 16 + 6 * segments + 2 * segment
            val offset = u16(offsetAt)
            val raw = if (offset == 0) char.code else u16(offsetAt + offset + 2 * (char.code - start))
            u16(widths + 4 * minOf((raw + delta) and 0xffff, lastWidth))
        } / 75
    }
}
