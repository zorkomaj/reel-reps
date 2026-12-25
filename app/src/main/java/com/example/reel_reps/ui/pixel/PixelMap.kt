package com.example.reel_reps.ui.pixel

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlin.math.floor
import kotlin.math.sqrt

/** A finished drawing, one colour per art pixel, row by row. 0 is see-through. */
class PixelMap(val width: Int, val height: Int, val argb: IntArray) {
    init {
        require(argb.size == width * height) { "${argb.size} pixels for $width × $height" }
    }

    operator fun get(x: Int, y: Int): Int = argb[y * width + x]

    /** Every pixel as a [factor] × [factor] square. */
    fun enlarged(factor: Int): PixelMap {
        val source = this
        val wide = width * factor
        return PixelMap(wide, height * factor, IntArray(wide * height * factor) { i ->
            source[i % wide / factor, i / wide / factor]
        })
    }
}

/** The mockup's `R` and `disc` drawing helpers. Whatever falls outside the drawing is cut off. */
class PixelPainter private constructor(private val width: Int, private val height: Int, private val argb: IntArray) {
    constructor(width: Int, height: Int) : this(width, height, IntArray(width * height))

    /** Goes on from a copy of [start]. */
    constructor(start: PixelMap) : this(start.width, start.height, start.argb.copyOf())

    fun rect(color: Color, x: Int, y: Int, w: Int = 1, h: Int = 1) {
        val value = color.toArgb()
        for (row in maxOf(y, 0) until minOf(y + h, height)) {
            for (column in maxOf(x, 0) until minOf(x + w, width)) argb[row * width + column] = value
        }
    }

    fun disc(color: Color, x: Int, y: Int, r: Int) {
        for (b in -r..r) {
            val w = floor(sqrt((r + .35) * (r + .35) - b * b)).toInt()
            rect(color, x - w, y + b, w * 2 + 1, 1)
        }
    }

    fun finish() = PixelMap(width, height, argb.copyOf())
}
