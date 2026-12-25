package com.example.reel_reps.ui.tank

import androidx.compose.ui.graphics.Color
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelMap
import com.example.reel_reps.ui.pixel.PixelPainter
import com.example.reel_reps.ui.pixel.dither
import com.example.reel_reps.ui.pixel.noise
import com.example.reel_reps.ui.pixel.sparkle
import com.example.reel_reps.ui.pixel.sprite
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

/** A favourite as it is drawn in the tank: once with its full tail and once with the short one. */
internal class Swimmer(val full: PixelMap, val short: PixelMap, val shiny: Boolean) {
    val size = FishSize(full.width, full.height, short.width)
}

/** The tank of UI spec 5.11, ported from the mockup's drawing code. */
internal object ReefArt {
    const val WIDTH = 194
    const val HEIGHT = 204

    private val LETTER = listOf("w..w", "w.w.", "ww..", "ww..", "w.w.", "w..w")
    private val STARFISH = listOf("...o...", "...o...", "ooooooo", ".oowoo.", ".oo.oo.", ".o...o.")

    /** What never moves, drawn once. */
    val reef: PixelMap by lazy {
        PixelPainter(WIDTH, HEIGHT).apply {
            water()
            ridge()
            sand()
            kettlebell(140, HEIGHT - 34)
            coral(26, HEIGHT - 20, Pal.pink, Pal.violet)
            coral(92, HEIGHT - 14, Pal.amber, Pal.orange)
            rock(52, HEIGHT - 22, 7)
            rock(62, HEIGHT - 19, 5)
            rock(180, HEIGHT - 18, 8)
            characters(STARFISH, 110, HEIGHT - 10)
        }.finish()
    }

    /** The tank at a time of the mockup's clock. [stillTurn]: see [SwimPath.at]. */
    fun scene(seconds: Double, fish: List<Swimmer>, stillTurn: Int? = null): PixelMap = PixelPainter(reef).apply {
        weed(8, HEIGHT - 18, 72, Pal.green, Pal.pine, seconds)
        weed(16, HEIGHT - 14, 48, Pal.leaf, Pal.green, seconds)
        weed(74, HEIGHT - 20, 40, Pal.green, Pal.pine, seconds)
        weed(172, HEIGHT - 22, 86, Pal.leaf, Pal.green, seconds)
        for (one in SwimPath.at(seconds, fish.map { it.size }, stillTurn)) {
            val swimmer = fish[one.fish]
            val drawing = if (one.shortTail) swimmer.short else swimmer.full
            sprite(drawing, one.x, one.y, one.mirrored)
            if (swimmer.shiny) sparkle(one.boxX, one.y, swimmer.full.width, swimmer.full.height, seconds)
        }
        weed(184, HEIGHT - 8, 44, Pal.green, Pal.pine, seconds)
        weed(36, HEIGHT - 6, 26, Pal.leaf, Pal.green, seconds)
        bubbles(seconds)
    }.finish()

    private fun PixelPainter.water() {
        rect(Pal.sea, 0, 0, WIDTH, HEIGHT)
        dither(Pal.aqua, 0, 0, WIDTH, 110) { 1 - it * 1.02 }
        rect(Pal.white, 0, 0, WIDTH, 2)
        dither(Pal.white, 0, 2, WIDTH, 12) { .5 * (1 - it) }
        for ((x, w) in listOf(26 to 14, 74 to 9, 128 to 18)) {
            for (y in 2 until 120) dither(Pal.white, x - (y shr 2), y, w, 1, .32 * (1 - y / 120.0))
        }
    }

    private fun PixelPainter.ridge() {
        for (x in 0 until WIDTH) {
            val h = 16 + 9 * sin(x / 17.0) + 5 * sin(x / 6.0 + 2)
            dither(Pal.navy, x, (HEIGHT - 30 - h).toInt(), 1, ceil(h + 4).toInt(), .55)
        }
    }

    private fun PixelPainter.sand() {
        for (x in 0 until WIDTH) {
            val h = round(28 + 3 * sin(x / 21.0) + 2 * sin(x / 8.0))
            rect(Pal.sand, x, HEIGHT - h, 1, h)
            rect(Pal.white, x, HEIGHT - h)
            if ((x + h) % 2 != 0) rect(Pal.white, x, HEIGHT - h + 1)
        }
        dither(Pal.tan, 0, HEIGHT - 14, WIDTH, 14) { it * .8 }
        for (i in 0 until 26) {
            rect(Pal.tan, (noise(i * 3) * WIDTH).toInt(), (HEIGHT - 22 + noise(i * 7) * 14).toInt(), 3)
        }
    }

    /** One that somebody dropped in, now a cave. */
    private fun PixelPainter.kettlebell(x: Int, y: Int) {
        disc(Pal.ink, x, y, 17)
        for (dy in -15..15) {
            val w = floor(sqrt(15.4 * 15.4 - dy * dy)).toInt()
            for (dx in -w..w) {
                val light = dx + dy * .8
                rect(if (light > 13) Pal.wine else if (light < -13) Pal.pink else Pal.red, x + dx, y + dy)
            }
        }
        rect(Pal.ink, x - 13, y - 27, 27, 4)
        rect(Pal.ink, x - 14, y - 25, 7, 14)
        rect(Pal.ink, x + 8, y - 25, 7, 14)
        rect(Pal.slate, x - 12, y - 26, 25, 2)
        rect(Pal.steel, x - 12, y - 26, 25, 1)
        rect(Pal.slate, x - 13, y - 24, 5, 11)
        rect(Pal.steel, x - 13, y - 24, 2, 11)
        rect(Pal.slate, x + 9, y - 24, 5, 11)
        disc(Pal.white, x, y + 1, 8)
        disc(Pal.red, x, y + 1, 6)
        characters(LETTER, x - 2, y - 2)
        rect(Pal.sand, x - 20, y + 12, 40, 8)
        rect(Pal.white, x - 14, y + 12, 28, 1)
        dither(Pal.leaf, x - 14, y - 8, 8, 5, .6)
    }

    private fun PixelPainter.coral(x: Int, y: Int, light: Color, dark: Color) {
        for ((dx, h) in listOf(-7 to 9, -4 to 15, 0 to 19, 4 to 14, 7 to 10)) {
            rect(Pal.ink, x + dx - 1, y - h - 1, 4, h + 1)
            rect(light, x + dx, y - h, 2, h)
            rect(dark, x + dx + 1, y - h + 2, 1, h - 2)
            rect(Pal.white, x + dx, y - h)
        }
        rect(Pal.ink, x - 8, y - 4, 18, 4)
        rect(light, x - 7, y - 4, 16, 3)
    }

    private fun PixelPainter.rock(x: Int, y: Int, r: Int) {
        disc(Pal.ink, x, y, r + 1)
        disc(Pal.slate, x, y, r)
        disc(Pal.steel, x - 1, y - 1, r - 2)
        rect(Pal.mist, x - 3, y - r + 2, 3)
        rect(Pal.sand, x - r - 2, y + r - 3, r * 2 + 5, 6)
    }

    private fun PixelPainter.characters(rows: List<String>, x: Int, y: Int) = rows.forEachIndexed { row, line ->
        line.forEachIndexed { column, char ->
            if (char != '.') rect(if (char == 'w') Pal.white else Pal.orange, x + column, y + row)
        }
    }

    private fun PixelPainter.weed(x: Int, y: Int, h: Int, light: Color, dark: Color, seconds: Double) {
        val beat = floor(seconds * 2.5) / 2.5
        for (i in 0 until h) {
            val left = x + round(sin(i / 7.0 + beat + x) * (i.toDouble() / h) * 4)
            rect(Pal.ink, left - 1, y - i, 5)
            rect(light, left, y - i, 3)
            rect(dark, left + 2, y - i)
            if (i % 7 < 3 && i > 4) rect(light, left + if (i / 7 % 2 == 1) 3 else -3, y - i, 3)
        }
    }

    private val BUBBLES = listOf(20, 22, 120, 142, 144, 146, 60, 176, 90, 92, 186)

    private fun PixelPainter.bubbles(seconds: Double) = BUBBLES.forEachIndexed { i, start ->
        val y = HEIGHT - 30 - (seconds * 16 + i * 37) % (HEIGHT - 34)
        val x = start + round(sin(y / 9 + i) * 2)
        val size = i % 3 + 1
        rect(Pal.white, x, y.toInt(), size, size)
        if (size == 3) rect(Pal.aqua, x + 1, y.toInt() + 1)
    }

    /** As the mockup rounds: halves go up. */
    private fun round(value: Double): Int = floor(value + .5).toInt()
}
