package com.example.reel_reps.ui.journal

import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelMap
import com.example.reel_reps.ui.pixel.PixelPainter
import com.example.reel_reps.ui.pixel.dither
import com.example.reel_reps.ui.pixel.noise
import com.example.reel_reps.ui.pixel.sparkle
import com.example.reel_reps.ui.pixel.sprite
import kotlin.math.floor
import kotlin.math.sin

/** The water an animal is shown in on its page: UI spec 5.9, `drawPage`. */
object StageArt {
    const val WIDTH = 95
    const val HEIGHT = 58

    private val backdrop: PixelMap by lazy {
        PixelPainter(WIDTH, HEIGHT).apply {
            rect(Pal.sea, 0, 0, WIDTH, HEIGHT)
            dither(Pal.aqua, 0, 0, WIDTH, 30) { 1 - it * .95 }
            rect(Pal.white, 0, 0, WIDTH, 1)
            for (i in 0 until 4) dither(Pal.white, 8 + i * 25, 1, 6, 14) { .4 * (1 - it) }
            rect(Pal.sand, 0, HEIGHT - 7, WIDTH, 7)
            rect(Pal.tan, 0, HEIGHT - 7, WIDTH, 1)
            for (i in 0 until 16) rect(Pal.tan, (noise(i * 3) * WIDTH).toInt(), (HEIGHT - 5 + noise(i) * 5).toInt(), 2, 1)
        }.finish()
    }

    /** Where each weed stands, and how high it is. */
    private val weeds = listOf(5 to 20, 9 to 13, 86 to 24, 90 to 15)

    /** [seconds] into the clock of all moving art. Without an [animal] it is the water alone. */
    fun frame(animal: PixelMap?, shiny: Boolean, seconds: Double): PixelMap = PixelPainter(backdrop).apply {
        for ((x, height) in weeds) for (i in 0 until height) {
            val sway = floor(sin(i / 4.0 + floor(seconds * 2) / 2) + .5).toInt()
            val y = HEIGHT - 7 - i
            rect(Pal.pine, x + sway, y, 2, 1)
            if (i % 4 == 1) rect(Pal.green, x + sway + if (i and 4 != 0) 2 else -2, y, 2, 1)
        }
        for (i in 0 until 4) {
            val y = 50 - (seconds * 7 + i * 14) % 50
            val side = if (i and 1 == 1) 1 else 2
            rect(Pal.white, (80 + sin(y / 5 + i) * 2 - (i and 1) * 70).toInt(), y.toInt(), side, side)
        }
        if (animal != null) {
            val left = (WIDTH - animal.width) shr 1
            val top = ((HEIGHT - 6 - animal.height) shr 1) + (floor(seconds * 1.6).toInt() and 1)
            sprite(animal, left, top)
            if (shiny) sparkle(left, top, animal.width, animal.height, seconds)
        }
    }.finish()
}
