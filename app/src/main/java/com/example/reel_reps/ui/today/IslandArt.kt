package com.example.reel_reps.ui.today

import androidx.compose.ui.graphics.Color
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelMap
import com.example.reel_reps.ui.pixel.PixelPainter
import com.example.reel_reps.ui.pixel.noise
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin

/** The island with its waters: UI spec 5.8, ported from the mockup's drawing code. */
object IslandArt {
    const val WIDTH = 198
    const val HEIGHT = 196

    private val drawing = lazy { Island().draw() }

    /** Drawn once, on first use. That takes long enough to be kept off the main thread. */
    val map: PixelMap by drawing

    /** The map if it has been drawn already. */
    val mapIfDrawn: PixelMap? get() = if (drawing.isInitialized()) drawing.value else null

    private const val SEA = 0
    private const val LAND = 1
    private const val INLAND_WATER = 2

    private class Island {
        private val painter = PixelPainter(WIDTH, HEIGHT)
        private val cells = IntArray(WIDTH * HEIGHT)

        private fun rect(color: Color, x: Int, y: Int, w: Int = 1, h: Int = 1) = painter.rect(color, x, y, w, h)

        fun draw(): PixelMap {
            layOut()
            ground()
            waveMarks()
            mountains()
            woods()
            mangroves()
            kioskAndPalms()
            reef()
            boat()
            fog()
            return painter.finish()
        }

        private fun layOut() {
            val river = path(listOf(122 to 62, 136 to 78, 128 to 96, 146 to 112, 142 to 146), width = 6)
            val stream = path(listOf(34 to 30, 52 to 40, 60 to 52, 82 to 54), width = 3)
            for (y in 0 until HEIGHT) for (x in 0 until WIDTH) {
                val i = y * WIDTH + x
                cells[i] = when {
                    !isLand(x, y) -> SEA
                    isLake(x, y) || i in river || i in stream -> INLAND_WATER
                    else -> LAND
                }
            }
        }

        private fun isLand(x: Int, y: Int): Boolean {
            val u = (x - 98) / 90.0
            val v = (y - 66) / (66 + 4 * sin(x / 9.0))
            val r = abs(u).pow(3.2) + abs(v).pow(3.2)
            return r < 1 + .12 * sin(x / 11.0 + y / 17.0) + .07 * sin(x / 4.0 - y / 6.0)
        }

        private fun isLake(x: Int, y: Int): Boolean =
            ((x - 104) / 27.0).pow(2) + ((y - 54) / 15.0).pow(2) < 1 + .18 * sin(x / 4.0) + .12 * sin(y / 3.0)

        /** The cells of a winding line through [points], [width] cells wide. */
        private fun path(points: List<Pair<Int, Int>>, width: Int): Set<Int> = buildSet {
            val steps = 40
            points.zipWithNext().forEachIndexed { i, (from, to) ->
                for (k in 0..steps) {
                    val x = from.first + (to.first - from.first) * k / steps.toDouble() +
                        sin((i * steps + k) / 9.0) * 2
                    val y = from.second + (to.second - from.second) * k / steps.toDouble()
                    for (dx in 0 until width) for (dy in 0 until width) {
                        add((y + dy).toInt() * WIDTH + (x + dx).toInt())
                    }
                }
            }
        }

        /** Whether a cell within [radius] of x, y is of a kind that [matches]. Beyond the map is sea. */
        private inline fun near(x: Int, y: Int, radius: Int, matches: (Int) -> Boolean): Boolean {
            for (dy in -radius..radius) for (dx in -radius..radius) {
                if (dx * dx + dy * dy > radius * radius + 1) continue
                val cx = x + dx
                val cy = y + dy
                val inside = cx in 0 until WIDTH && cy in 0 until HEIGHT
                if (matches(if (inside) cells[cy * WIDTH + cx] else SEA)) return true
            }
            return false
        }

        private fun ground() {
            for (y in 0 until HEIGHT) for (x in 0 until WIDTH) {
                val color = when (cells[y * WIDTH + x]) {
                    LAND -> landColor(x, y)
                    INLAND_WATER -> if (near(x, y, 1) { it == LAND }) Pal.aqua else Pal.sea
                    else -> seaColor(x, y)
                }
                rect(color, x, y)
            }
        }

        private fun landColor(x: Int, y: Int): Color {
            val beach = if (y > 96) 9 else 4
            return when {
                near(x, y, 1) { it == SEA } -> Pal.wood
                near(x, y, beach) { it == SEA } -> if (noise(x * 7 + y * 331) > .94) Pal.tan else Pal.sand
                near(x, y, 1) { it == INLAND_WATER } -> Pal.pine
                near(x, y, beach + 1) { it == SEA } -> Pal.green
                else -> if (noise(x * 3 + y * 977) > .95) Pal.green else Pal.leaf
            }
        }

        private fun seaColor(x: Int, y: Int): Color = when {
            near(x, y, 2) { it == LAND } -> Pal.white
            near(x, y, 5) { it == LAND } -> Pal.aqua
            near(x, y, 8) { it == LAND } -> if ((x + y) and 1 == 1) Pal.aqua else Pal.sea
            else -> Pal.sea
        }

        private fun waveMarks() {
            for (i in 0 until 46) {
                val x = (noise(i * 3) * WIDTH).toInt()
                val y = (noise(i * 11 + 5) * HEIGHT).toInt()
                if (cells[y * WIDTH + x] == SEA && !near(x, y, 7) { it != SEA }) {
                    rect(Pal.aqua, x, y, 4)
                    rect(Pal.aqua, x + 4, y - 1, 3)
                }
            }
            for (i in 0 until 7) rect(Pal.white, 88 + i * 6 % 34, 48 + i * 2, 5)
        }

        private fun mountains() {
            for ((mx, my, h) in listOf(Triple(30, 34, 22), Triple(48, 30, 17), Triple(16, 36, 14))) {
                for (j in 0 until h) {
                    val w = floor(j * .8 + .5).toInt()
                    val y = my - h + j
                    for (a in -w..w) {
                        val snow = j < h * .38 + (a * 7 + 99) % 3
                        val color = when {
                            snow -> if (a > w * .2) Pal.mist else Pal.white
                            else -> if (a > w * .1) Pal.slate else Pal.steel
                        }
                        rect(color, mx + a, y)
                    }
                    rect(Pal.ink, mx - w - 1, y)
                    rect(Pal.ink, mx + w + 1, y)
                }
            }
        }

        private fun woods() {
            val trees = mutableListOf<Pair<Int, Int>>()
            for (i in 0 until 420) {
                val x = (6 + noise(i * 17) * 186).toInt()
                val y = (16 + noise(i * 29 + 3) * 104).toInt()
                val free = !near(x, y, 7) { it != LAND } &&
                    !(x < 66 && y < 44) && // the mountains
                    !(x > 140 && y < 48) && // the fog
                    trees.all { (tx, ty) -> abs(tx - x) > 6 || abs(ty - y) > 5 }
                if (free) trees += x to y
            }
            trees.sortedBy { it.second }.take(60).forEachIndexed { i, (x, y) -> tree(x, y, dark = x < 70 || i % 3 == 0) }
        }

        private fun tree(x: Int, y: Int, dark: Boolean) {
            rect(Pal.ink, x - 3, y - 7, 7, 7)
            rect(Pal.ink, x - 2, y - 8, 5, 1)
            rect(if (dark) Pal.pine else Pal.green, x - 2, y - 7, 5, 6)
            rect(if (dark) Pal.green else Pal.leaf, x - 2, y - 7, 3, 2)
            rect(Pal.brown, x - 1, y - 1, 3, 2)
        }

        private fun mangroves() {
            for ((x, y) in listOf(10 to 112, 19 to 118, 8 to 122, 27 to 124, 17 to 128, 36 to 128)) {
                rect(Pal.ink, x - 5, y - 10, 11, 8)
                rect(Pal.pine, x - 4, y - 9, 9, 6)
                rect(Pal.green, x - 3, y - 9, 5, 2)
                for (stilt in listOf(-4, -1, 2, 4)) rect(Pal.brown, x + stilt, y - 2, 1, 4)
            }
        }

        private fun kioskAndPalms() {
            rect(Pal.ink, 85, 130, 7, 26)
            for (y in 131 until 155 step 2) rect(Pal.tan, 86, y, 5)
            rect(Pal.wood, 86, 132, 5)
            rect(Pal.ink, 75, 113, 19, 14)
            rect(Pal.sand, 76, 119, 17, 7)
            rect(Pal.brown, 79, 120, 5, 6)
            for (x in 0 until 17) rect(if ((x shr 2) and 1 == 1) Pal.white else Pal.red, 76 + x, 114, 1, 5)
            for ((x, y) in listOf(62 to 128, 110 to 130)) {
                rect(Pal.brown, x, y - 8, 2, 9)
                rect(Pal.pine, x - 4, y - 10, 10, 2)
                rect(Pal.green, x - 5, y - 9, 3, 3)
                rect(Pal.green, x + 4, y - 9, 3, 3)
                rect(Pal.leaf, x - 2, y - 11, 5)
            }
        }

        private fun reef() {
            val corals = (0 until 26).map { i ->
                Triple(i, (150 + noise(i * 7) * 40).toInt(), (146 + noise(i * 13 + 1) * 34).toInt())
            }.filterNot { (_, x, y) -> near(x, y, 3) { it != SEA } }
            for ((_, x, y) in corals) painter.disc(Pal.aqua, x + 1, y + 1, 5)
            val colors = listOf(Pal.pink, Pal.orange, Pal.violet, Pal.yellow)
            for ((i, x, y) in corals) {
                rect(colors[i and 3], x, y, 3, 2)
                rect(colors[i and 3], x + 1, y - 1, 1, 4)
                rect(Pal.white, x, y)
            }
        }

        private fun boat() {
            rect(Pal.ink, 29, 159, 1, 14)
            rect(Pal.white, 30, 160, 7, 8)
            rect(Pal.white, 30, 158, 4, 2)
            rect(Pal.mist, 23, 162, 5, 6)
            rect(Pal.ink, 20, 170, 20, 2)
            rect(Pal.red, 22, 171, 16, 3)
            rect(Pal.ink, 23, 174, 14)
            rect(Pal.white, 17, 176, 26)
        }

        /** It lies over the water nobody has charted. */
        private fun fog() {
            fun bank(color: Color, vararg discs: Triple<Int, Int, Int>) =
                discs.forEach { (x, y, r) -> painter.disc(color, x, y, r) }
            bank(
                Pal.steel,
                Triple(164, 19, 11), Triple(178, 25, 12), Triple(158, 31, 8), Triple(188, 15, 9), Triple(172, 35, 8),
            )
            bank(
                Pal.mist,
                Triple(164, 17, 10), Triple(178, 23, 11), Triple(158, 29, 7), Triple(188, 13, 8), Triple(172, 33, 7),
            )
            bank(Pal.white, Triple(162, 14, 6), Triple(177, 19, 7), Triple(187, 10, 4))
        }
    }
}
