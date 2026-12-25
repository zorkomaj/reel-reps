package com.example.reel_reps.ui.pixel

import androidx.compose.ui.graphics.Color
import kotlin.math.abs
import kotlin.math.floor

// The mockup's shared drawing helpers: UI spec 5.1 and 5.9. The colour comes first, as in PixelPainter.

/** Ordered dither thresholds, 4 × 4. */
private val BAYER = intArrayOf(0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5)

/** Paints a part of the pixels: [density], 0 to 1, is asked for each row, from 0 at the top towards 1 at the bottom. */
fun PixelPainter.dither(color: Color, x: Int, y: Int, w: Int, h: Int, density: (Double) -> Double) {
    for (row in y until y + h) {
        val threshold = density((row - y).toDouble() / h) * 16
        for (column in x until x + w) if (BAYER[(row and 3) * 4 + (column and 3)] < threshold) rect(color, column, row)
    }
}

/** The same with one [density] everywhere. */
fun PixelPainter.dither(color: Color, x: Int, y: Int, w: Int, h: Int, density: Double) = dither(color, x, y, w, h) { density }

/** A stepped line, both ends included. */
fun PixelPainter.line(color: Color, x0: Int, y0: Int, x1: Int, y1: Int) {
    val steps = maxOf(abs(x1 - x0), abs(y1 - y0), 1)
    for (i in 0..steps) {
        rect(color, floor(x0 + (x1 - x0) * i / steps.toDouble() + .5).toInt(), floor(y0 + (y1 - y0) * i / steps.toDouble() + .5).toInt())
    }
}

/** Lays [pixels] over what is there. [mirrored] turns it to face the other way. */
fun PixelPainter.sprite(pixels: PixelMap, x: Int, y: Int, mirrored: Boolean = false) {
    for (row in 0 until pixels.height) for (column in 0 until pixels.width) {
        val argb = pixels[if (mirrored) pixels.width - 1 - column else column, row]
        if (argb != 0) rect(Color(argb), x + column, y + row)
    }
}

/** The stars of a shiny one, [timeSec] seconds into the clock of all moving art, in the box around the animal. */
fun PixelPainter.sparkle(x: Int, y: Int, w: Int, h: Int, timeSec: Double) {
    for (i in 0 until 7) {
        val cycle = timeSec * 1.1 + i * .37
        val phase = cycle % 1.6
        if (phase > .8) continue
        val centreX = (x + noise(i * 7 + 1 + floor(cycle / 1.6).toInt() * 13) * w).toInt()
        val centreY = (y + noise(i * 19 + 2) * h).toInt()
        val arm = if (phase < .2 || phase > .6) 1 else if (phase < .35 || phase > .5) 2 else 3
        for (d in -arm..arm) {
            val color = if (abs(d) > 1) Pal.yellow else Pal.white
            rect(color, centreX + d, centreY)
            rect(color, centreX, centreY + d)
        }
    }
}
