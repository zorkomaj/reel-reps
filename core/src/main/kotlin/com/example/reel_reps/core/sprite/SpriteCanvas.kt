package com.example.reel_reps.core.sprite

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sqrt

/** What a pixel belongs to. Only THREAD matters to the outline: threads have none. */
enum class Part { BODY, FIN, TAIL, THREAD, EYE }

/**
 * Where an animal is drawn. Every pixel of the canvas may be used: [finish] adds the room for the
 * outline itself and crops the rest. Later pixels cover earlier ones.
 */
class SpriteCanvas(val width: Int, val height: Int) {
    private val tones = arrayOfNulls<Tone>(width * height)
    private val parts = arrayOfNulls<Part>(width * height)

    /** How many pixels were put outside the canvas, where they are lost. A finished drawing has none. */
    var lost: Int = 0
        private set

    fun put(x: Int, y: Int, c: Tone, part: Part = Part.BODY) {
        if (x !in 0 until width || y !in 0 until height) {
            lost++
            return
        }
        tones[y * width + x] = c
        parts[y * width + x] = part
    }

    /** Null where nothing is drawn. */
    fun toneAt(x: Int, y: Int): Tone? = if (x in 0 until width && y in 0 until height) tones[y * width + x] else null

    fun partAt(x: Int, y: Int): Part? = if (x in 0 until width && y in 0 until height) parts[y * width + x] else null

    fun rect(x: Int, y: Int, w: Int, h: Int, c: Tone, part: Part = Part.BODY) {
        for (row in y until y + h) for (column in x until x + w) put(column, row, c, part)
    }

    /** A filled circle around the pixel [x], [y], 2 × [r] + 1 wide. */
    fun disc(x: Int, y: Int, r: Int, c: Tone, part: Part = Part.BODY) {
        for (b in -r..r) {
            val w = floor(sqrt((r + .35) * (r + .35) - b * b)).toInt()
            rect(x - w, y + b, w * 2 + 1, 1, c, part)
        }
    }

    /** A stepped line, both ends included. */
    fun line(x0: Int, y0: Int, x1: Int, y1: Int, c: Tone, part: Part = Part.BODY) {
        val steps = maxOf(abs(x1 - x0), abs(y1 - y0), 1)
        for (i in 0..steps) {
            put(nearest(x0 + (x1 - x0) * i / steps.toDouble()), nearest(y0 + (y1 - y0) * i / steps.toDouble()), c, part)
        }
    }

    /** Paints [density] of the pixels, 0 to 1, in the 4 × 4 ordered pattern of UI spec 5.1. */
    fun dither(x: Int, y: Int, w: Int, h: Int, c: Tone, density: Double, part: Part = Part.BODY) =
        dither(x, y, w, h, c, part) { density }

    /** The same with a [density] that changes from 0 at the top towards 1 at the bottom of the rectangle. */
    fun dither(x: Int, y: Int, w: Int, h: Int, c: Tone, part: Part = Part.BODY, density: (Double) -> Double) {
        for (row in y until y + h) {
            val threshold = density((row - y).toDouble() / h) * 16
            for (column in x until x + w) {
                if (BAYER[(row and 3) * 4 + (column and 3)] < threshold) put(column, row, c, part)
            }
        }
    }

    /**
     * UI spec 5.2, steps 11 and 12: every empty pixel beside a filled one becomes outline, in [outline]
     * over a lit upper edge and in ink elsewhere, then the drawing is cropped and, if [look] asks for
     * it, turned into a silhouette. [finOutline] is for upper edges that are not the body's.
     */
    fun finish(outline: Tone, look: SpriteLook, finOutline: Tone = outline): Sprite {
        val wide = width + 2
        val high = height + 2
        val drawn = IntArray(wide * high) { i ->
            val x = i % wide - 1
            val y = i / wide - 1
            val inside = toneAt(x, y)
            val tone = if (inside != null) {
                look.silhouette ?: inside
            } else {
                edgeAt(x, y, outline, finOutline)?.let { if (look.silhouette == null) it else look.edge ?: look.silhouette }
            }
            tone?.argb ?: 0
        }
        return cropped(drawn, wide, high)
    }

    /** The colour of the outline at an empty pixel, or null if it has none. */
    private fun edgeAt(x: Int, y: Int, outline: Tone, finOutline: Tone): Tone? {
        partAt(x, y + 1)?.let { below ->
            return when (below) {
                Part.THREAD -> null
                Part.BODY -> outline
                else -> finOutline
            }
        }
        val beside = partAt(x + 1, y) ?: partAt(x - 1, y) ?: partAt(x, y - 1)
        return if (beside == null || beside == Part.THREAD) null else Tone.ink
    }

    private fun cropped(argb: IntArray, wide: Int, high: Int): Sprite {
        val filled = argb.indices.filter { argb[it] != 0 }
        if (filled.isEmpty()) return Sprite(1, 1, IntArray(1))
        val left = filled.minOf { it % wide }
        val right = filled.maxOf { it % wide }
        val top = filled.first() / wide
        val bottom = filled.last() / wide
        val w = right - left + 1
        return Sprite(w, bottom - top + 1, IntArray(w * (bottom - top + 1)) { argb[(top + it / w) * wide + left + it % w] })
    }

    private fun nearest(value: Double): Int = floor(value + .5).toInt()

    private companion object {
        val BAYER = intArrayOf(0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5)
    }
}

/** The colours after merging, shiny included. */
class TemplatePaint(
    val c: Colours,
    val pat: Pattern,
    val spots: Spots?,
    val variant: Int,
    val deep: Double,
    val shortTail: Boolean,
)

/** Faces right. The length is the animal's longest side in art pixels, 10 to 120; it must be recognisable from 22 on. */
fun interface TemplateArt {
    fun paint(length: Int, p: TemplatePaint): SpriteCanvas
}
