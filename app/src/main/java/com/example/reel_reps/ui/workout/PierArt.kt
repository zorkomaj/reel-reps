package com.example.reel_reps.ui.workout

import androidx.compose.ui.graphics.Color
import com.example.reel_reps.ui.pixel.Icon
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelGrid
import com.example.reel_reps.ui.pixel.PixelIcons
import com.example.reel_reps.ui.pixel.PixelMap
import com.example.reel_reps.ui.pixel.PixelPainter
import com.example.reel_reps.ui.pixel.noise
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin

/** What the rod's line is doing. */
sealed interface Tackle {
    /** Nobody is resting: the float hangs from the rod. */
    data object Hanging : Tackle

    /** The cast, from 0 at the rod's tip to 1 in the water. */
    data class Flying(val progress: Double) : Tackle
    data object Bobbing : Tackle

    /** In the water and quite still: the end of a rest. */
    data object Settled : Tackle

    /** A fish pulls at the line: the end of a rest that brings one. */
    data object Biting : Tackle
}

/**
 * The sea scene of UI spec 5.7, ported from the mockup's drawing code. x counts from the left edge
 * of the 412-unit column; a wider window gets more of the same sky, sea and deck on either side.
 */
object PierArt {
    const val HEIGHT = 84
    private const val WIDTH = PixelGrid.COLUMN_ART
    private const val HORIZON = 42

    private val GULL = listOf("..ww....", ".wkwo...", "..wwwww.", "..wwsSSS", "...wwsZ.", "....o...")
    private val GULL_DUCKED = listOf("........", "..ww....", ".wkwwww.", "..wwsSSS", "...wwsZ.", "....o...")
    private val GULL_COLORS = mapOf(
        'w' to Pal.white, 'k' to Pal.ink, 'o' to Pal.orange, 's' to Pal.mist, 'S' to Pal.steel, 'Z' to Pal.slate,
    )

    /** Ordered dither thresholds, 4 × 4. */
    private val BAYER = intArrayOf(0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5)

    /** The scene at a time of the mockup's clock. */
    fun scene(seconds: Double, tackle: Tackle, columnsLeft: Int = 0, columnsRight: Int = 0): PixelMap {
        val still = backdrops.getOrPut(columnsLeft to columnsRight) {
            Canvas(columnsLeft, PixelPainter(columnsLeft + WIDTH + columnsRight, HEIGHT), columnsRight).apply {
                sky()
                headland()
                sea()
            }.finish()
        }
        return Canvas(columnsLeft, PixelPainter(still), columnsRight).apply {
            clouds(seconds)
            waves(seconds)
            pier(seconds)
            val quarter = quarter(seconds)
            if (tackle == Tackle.Biting) {
                rod(BITE_TIP_X + (quarter and 1), BITE_TIP_Y, bow = -9)
            } else {
                rod(ROD_TIP_X, ROD_TIP_Y, bow = -2)
            }
            tackle(tackle, quarter)
        }.finish()
    }

    /** What never moves, drawn once for each width: in practice there is one. */
    private val backdrops = ConcurrentHashMap<Pair<Int, Int>, PixelMap>()

    private const val ROD_TIP_X = 113
    private const val ROD_TIP_Y = 22

    /** Where a fish pulls the tip to. It shakes 1 pixel to the right of it. */
    private const val BITE_TIP_X = 112
    private const val BITE_TIP_Y = 30

    /** Where the float lies in the water. */
    private const val FLOAT_X = 84
    private const val FLOAT_Y = 62

    /** Around the float during a bite. */
    private val SPLASHES = listOf(-9 to -4, 9 to -5, -12 to 0, 12 to -1)

    private class Canvas(private val left: Int, private val painter: PixelPainter, right: Int) {
        private val from = -left
        private val to = WIDTH + right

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

        fun rod(tipX: Int, tipY: Int, bow: Int) {
            val handleX = 150
            val handleY = 49
            for (i in 0..40) {
                val along = i / 40.0
                val x = (handleX + (tipX - handleX) * along).toInt()
                // 3.14 is the mockup's own literal; the last pixel depends on it.
                val y = handleY + (tipY - handleY) * along + sin(along * 3.14) * bow
                rect(Pal.ink, x, (y + 1).toInt(), 2)
                rect(if (along < .2) Pal.rust else Pal.amber, x, y.toInt(), if (along < .6) 2 else 1)
            }
            rect(Pal.ink, 144, 46, 3, 4)
            rect(Pal.mist, 145, 47, 2, 2)
        }

        fun tackle(tackle: Tackle, quarter: Int) {
            when (tackle) {
                Tackle.Hanging -> {
                    rect(Pal.white, ROD_TIP_X, ROD_TIP_Y, 1, 19) // the line
                    float(ROD_TIP_X, 46)
                }
                is Tackle.Flying -> {
                    val s = tackle.progress
                    val lift = sin(s * 3.14) * 14
                    cast(ROD_TIP_X + (FLOAT_X - ROD_TIP_X) * s, ROD_TIP_Y + (FLOAT_Y - ROD_TIP_Y) * s - lift)
                }
                Tackle.Bobbing -> {
                    val y = FLOAT_Y + (quarter shr 1 and 1)
                    slack(FLOAT_X.toDouble(), y.toDouble())
                    val out = quarter % 8
                    rect(Pal.white, FLOAT_X - 6 - out, y + 3, 4 + out)
                    rect(Pal.white, FLOAT_X + 4, y + 3, 4 + out)
                    rect(Pal.aqua, FLOAT_X - 9, y + 5, 19)
                    afloat(FLOAT_X, y)
                }
                Tackle.Settled -> {
                    slack(FLOAT_X.toDouble(), FLOAT_Y.toDouble())
                    rect(Pal.aqua, FLOAT_X - 9, FLOAT_Y + 5, 19)
                    afloat(FLOAT_X, FLOAT_Y)
                }
                Tackle.Biting -> bite(quarter)
            }
        }

        private fun bite(quarter: Int) {
            val odd = quarter and 1
            val x = FLOAT_X
            val y = FLOAT_Y + 3 + odd * 2
            line(BITE_TIP_X + odd, BITE_TIP_Y, x.toDouble(), y.toDouble(), sag = 0)
            val out = quarter % 3 * 3
            rect(Pal.white, x - 6 - out, y + 3, 4 + out)
            rect(Pal.white, x + 4, y + 3, 4 + out)
            afloat(x, y)
            // The speech box with its tail, and the exclamation mark in it.
            rect(Pal.ink, x - 6, y - 31, 13, 16)
            rect(Pal.white, x - 5, y - 30, 11, 14)
            rect(Pal.ink, x - 2, y - 15, 5)
            rect(Pal.white, x - 1, y - 16, 3, 2)
            rect(Pal.red, x - 1, y - 28, 3, 6)
            rect(Pal.red, x - 1, y - 20, 3, 2)
            for ((dx, dy) in SPLASHES) rect(Pal.white, x + dx, y + dy - odd * 2, 2, 2)
        }

        private fun cast(x: Double, y: Double) {
            slack(x, y)
            afloat(floor(x + .5).toInt(), floor(y + .5).toInt())
        }

        /** The line from the rod to the float at [x], [y], hanging through in the middle. */
        private fun slack(x: Double, y: Double) = line(ROD_TIP_X, ROD_TIP_Y, x, y, sag = 5)

        private fun line(tipX: Int, tipY: Int, x: Double, y: Double, sag: Int) {
            for (i in 0..30) {
                val s = i / 30.0
                val lineY = tipY + (y - 9 - tipY) * s + sin(s * 3.14) * sag
                rect(Pal.white, (tipX + (x - tipX) * s).toInt(), lineY.toInt())
            }
        }

        /** The float with the water in front of its lower half. */
        private fun afloat(x: Int, y: Int) {
            float(x, y + 1)
            rect(Pal.sea, x - 6, y + 2, 13, 5)
            rect(Pal.white, x - 3, y + 1, 7)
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
}
