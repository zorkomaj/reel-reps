package com.example.reel_reps.ui.workout

import androidx.compose.ui.graphics.Color
import com.example.reel_reps.ui.pixel.Icon
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelGrid
import com.example.reel_reps.ui.pixel.PixelIcons
import com.example.reel_reps.ui.pixel.PixelMap
import com.example.reel_reps.ui.pixel.PixelPainter
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin

/**
 * The sea scene of UI spec 5.7, ported from the mockup's drawing code. x counts from the left edge
 * of the 412-unit column; a wider window gets more of the same sky, sea and deck on either side.
 */
object PierArt {
    const val HEIGHT = 84
    private const val WIDTH = PixelGrid.COLUMN_ART
    private const val HORIZON = 42

    /** The moment of the mockup's clock at which its reference picture was taken. */
    const val STILL_SECONDS = 4.3

    private val GULL = listOf("..ww....", ".wkwo...", "..wwwww.", "..wwsSSS", "...wwsZ.", "....o...")
    private val GULL_DUCKED = listOf("........", "..ww....", ".wkwwww.", "..wwsSSS", "...wwsZ.", "....o...")
    private val GULL_COLORS = mapOf(
        'w' to Pal.white, 'k' to Pal.ink, 'o' to Pal.orange, 's' to Pal.mist, 'S' to Pal.steel, 'Z' to Pal.slate,
    )

    /** Ordered dither thresholds, 4 × 4. */
    private val BAYER = intArrayOf(0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5)

    /** Nobody resting: the float hangs from the rod over the water. */
    fun idle(seconds: Double, columnsLeft: Int = 0, columnsRight: Int = 0): PixelMap =
        Canvas(columnsLeft, columnsRight).apply {
            sky()
            headland()
            sea()
            clouds(seconds)
            waves(seconds)
            pier(seconds)
            rod()
            rect(Pal.white, ROD_TIP_X, ROD_TIP_Y, 1, 19) // the line
            float(ROD_TIP_X, 46)
        }.finish()

    private const val ROD_TIP_X = 113
    private const val ROD_TIP_Y = 22

    private class Canvas(private val left: Int, right: Int) {
        private val from = -left
        private val to = WIDTH + right
        private val painter = PixelPainter(to - from, HEIGHT)

        fun finish() = painter.finish()

        fun rect(color: Color, x: Int, y: Int, w: Int = 1, h: Int = 1) = painter.rect(color, x + left, y, w, h)

        /** From one edge of the window to the other. */
        private fun band(color: Color, y: Int, h: Int) = rect(color, from, y, to - from, h)

        private fun ditheredBand(color: Color, y: Int, h: Int, density: (Double) -> Double) {
            for (row in y until y + h) {
                val threshold = density((row - y) / h.toDouble()) * 16
                for (x in from until to) {
                    if (BAYER[(row and 3) * 4 + (x and 3)] < threshold) rect(color, x, row)
                }
            }
        }

        fun sky() {
            band(Pal.peach, 0, HORIZON)
            ditheredBand(Pal.sand, 8, 14) { it }
            band(Pal.sand, 22, HORIZON - 22)
            ditheredBand(Pal.yellow, 28, 14) { it * .75 }
            painter.disc(Pal.amber, 189 + left, 27, 9)
            painter.disc(Pal.yellow, 189 + left, 27, 7)
            painter.disc(Pal.white, 187 + left, 25, 3)
        }

        fun headland() {
            for (x in from until 70) {
                val h = floor(12 * (1 - x / 70.0).pow(.7) + 2 * sin(x / 5.0) + .5).toInt()
                rect(Pal.green, x, HORIZON - h, 1, h)
                rect(Pal.leaf, x, HORIZON - h, 1, 2)
                if (x.mod(3) == 0) rect(Pal.pine, x, HORIZON - h + 4, 1, 2)
            }
            for (x in from until 82) rect(Pal.tan, x, HORIZON - if (x < 76) 2 else 1, 1, 2)
            rect(Pal.ink, 87, HORIZON - 3, 5, 3)
            rect(Pal.white, 88, HORIZON - 3, 3, 1)
        }

        fun sea() {
            band(Pal.sea, HORIZON, HEIGHT - HORIZON)
            band(Pal.white, HORIZON, 1)
            ditheredBand(Pal.aqua, HORIZON + 1, 12) { .7 * (1 - it) }
            ditheredBand(Pal.navy, HEIGHT - 16, 16) { it * .35 }
            for (i in 0 until 9) {
                val x = (186 - (9 - i) + noise(i) * 4).toInt()
                rect(if (i < 4) Pal.white else Pal.yellow, x, HORIZON + 2 + i * 2, 14 - i)
            }
        }

        fun clouds(seconds: Double) {
            val drift = floor(seconds * 1.2).toInt() % 260
            cloud((86 + drift) % 260 - 40, 16, 30)
            cloud((176 + drift) % 260 - 40, 11, 22)
        }

        private fun cloud(x: Int, y: Int, w: Int) {
            rect(Pal.white, x + 4, y, w - 10, 2)
            rect(Pal.white, x + 2, y + 2, w - 3, 3)
            rect(Pal.white, x, y + 4, w, 2)
            rect(Pal.peach, x + 2, y + 6, w - 4, 1)
        }

        fun waves(seconds: Double) {
            val frame = quarter(seconds)
            for (i in 0 until 13) {
                val moved = noise(i * 5) * 230 + (if (i % 2 == 1) frame else -frame) * .5
                val x = ((moved % 230 + 230) % 230 - 12).toInt()
                rect(if (i % 3 == 0) Pal.white else Pal.aqua, x, HORIZON + 8 + i * 3, 5 + i % 4 * 2)
            }
        }

        fun pier(seconds: Double) {
            val foam = if (quarter(seconds) and 2 != 0) Pal.white else Pal.aqua
            for (x in listOf(150, 176, 200)) {
                rect(Pal.ink, x - 1, 57, 7, 27)
                rect(Pal.brown, x, 57, 5, 27)
                rect(Pal.wood, x, 57, 2, 27)
                rect(foam, x - 3, 76, 11)
            }
            rect(Pal.ink, 138, 51, to - 138, 8)
            rect(Pal.tan, 139, 52, to - 139, 3)
            rect(Pal.wood, 139, 55, to - 139, 3)
            for (x in 146 until to step 9) rect(Pal.brown, x, 52, 1, 6)
            rect(Pal.ink, 189, 41, 12, 11)
            sprite(PixelIcons.icon(Icon.bucket, flat = true), 189, 42)
            rect(Pal.ink, 168, 34, 7, 18)
            rect(Pal.wood, 169, 35, 5, 17)
            rect(Pal.tan, 169, 35, 5, 2)
            gull(if (floor(seconds * 1.3).toInt() % 5 == 0) GULL_DUCKED else GULL, 167, 29)
        }

        private fun sprite(pixels: PixelMap, x: Int, y: Int) {
            for (row in 0 until pixels.height) for (column in 0 until pixels.width) {
                val argb = pixels[column, row]
                if (argb != 0) rect(Color(argb), x + column, y + row)
            }
        }

        private fun gull(rows: List<String>, x: Int, y: Int) = rows.forEachIndexed { row, line ->
            line.forEachIndexed { column, char -> GULL_COLORS[char]?.let { rect(it, x + column, y + row) } }
        }

        fun rod() {
            val handleX = 150
            val handleY = 49
            for (i in 0..40) {
                val along = i / 40.0
                val x = (handleX + (ROD_TIP_X - handleX) * along).toInt()
                // 3.14 is the mockup's own literal; the last pixel depends on it.
                val y = handleY + (ROD_TIP_Y - handleY) * along + sin(along * 3.14) * -2
                rect(Pal.ink, x, (y + 1).toInt(), 2)
                rect(if (along < .2) Pal.rust else Pal.amber, x, y.toInt(), if (along < .6) 2 else 1)
            }
            rect(Pal.ink, 144, 46, 3, 4)
            rect(Pal.mist, 145, 47, 2, 2)
        }

        /** A quill float, with its water line at [y]. */
        fun float(x: Int, y: Int) {
            rect(Pal.ink, x - 1, y - 11, 3, 6)
            rect(Pal.pink, x, y - 10, 1, 5)
            rect(Pal.ink, x - 2, y - 6, 5, 10)
            rect(Pal.ink, x - 3, y - 4, 7, 6)
            rect(Pal.yellow, x - 1, y - 5, 3, 8)
            rect(Pal.yellow, x - 2, y - 3, 5, 4)
            rect(Pal.leaf, x - 2, y - 2, 5, 2)
            rect(Pal.white, x - 1, y - 4)
        }
    }

    /** Quarter seconds: everything but the clouds moves on this beat. */
    private fun quarter(seconds: Double): Int = floor(seconds * 4).toInt()

    /** The mockup's `rnd`: always the same number from 0 to 1 for the same [n]. */
    private fun noise(n: Int): Double {
        var x = (n xor 61 xor (n ushr 16)) * 9
        x = x xor (x ushr 4)
        x *= 0x27d4eb2d
        x = x xor (x ushr 15)
        return x.toUInt().toDouble() / 4294967296.0
    }
}
