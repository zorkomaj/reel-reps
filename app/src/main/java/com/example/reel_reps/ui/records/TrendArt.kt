package com.example.reel_reps.ui.records

import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelMap
import com.example.reel_reps.ui.pixel.PixelPainter
import kotlin.math.abs
import kotlin.math.floor

/** The stepped record chart of UI spec 5.10, one step per value. */
object TrendArt {
    /** The mockup's chart on a card. */
    const val WIDTH = 114
    const val HEIGHT = 34

    /** The lowest value stands a little above the base line. */
    private const val FLOOR_SHARE = .94

    /** [values] are not negative, and at most as many as there are columns. */
    fun chart(values: List<Double>, width: Int = WIDTH, height: Int = HEIGHT): PixelMap {
        val painter = PixelPainter(width, height)
        for (y in 2 until height - 1 step 8) for (x in 0 until width step 4) painter.rect(Pal.sand, x, y, 2, 1)
        if (values.isNotEmpty()) painter.steps(values, width / values.size, height)
        painter.rect(Pal.ink, 0, height - 1, width, 1)
        return painter.finish()
    }

    private fun PixelPainter.steps(values: List<Double>, step: Int, height: Int) {
        val lowest = values.min() * FLOOR_SHARE
        val range = values.max() - lowest
        var previousY: Int? = null
        values.forEachIndexed { index, value ->
            val last = index == values.lastIndex
            val x = index * step
            val share = if (range > 0) (value - lowest) / range else 0.0
            val y = height - 3 - floor(share * (height - 9) + .5).toInt()
            // Half of the 4 × 4 ordered dither is a checkerboard.
            for (row in y + 2 until height - 1) for (column in x until x + step) {
                if ((row + column) % 2 == 0) rect(if (last) Pal.amber else Pal.leaf, column, row)
            }
            previousY?.let { rect(Pal.pine, x, minOf(it, y), 2, abs(it - y) + 2) }
            rect(if (last) Pal.wine else Pal.pine, x, y, step + if (last) 0 else 2, 2)
            previousY = y
            if (last) {
                rect(Pal.ink, x + step - 6, y - 3, 8, 8)
                rect(Pal.yellow, x + step - 5, y - 2, 6, 6)
                rect(Pal.white, x + step - 5, y - 2, 2, 2)
            }
        }
    }
}
