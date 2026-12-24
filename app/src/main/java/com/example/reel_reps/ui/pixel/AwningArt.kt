package com.example.reel_reps.ui.pixel

import androidx.compose.ui.graphics.Color
import java.util.concurrent.ConcurrentHashMap

/** UI spec 1.3. The second stripe is white with mist shade on every awning. */
enum class AwningStripe(val color: Color, val shade: Color) {
    Today(Pal.amber, Pal.orange),
    Workout(Pal.red, Pal.wine),
    Journal(Pal.green, Pal.pine),
    Aquarium(Pal.sea, Pal.navy),
    Records(Pal.orange, Pal.rust),
}

/** UI spec 5.4. */
object AwningArt {
    const val HEIGHT = 34
    private val CUT = intArrayOf(4, 2, 1, 1, 0, 0, 0, 0, 0, 0, 0, 0, 1, 1, 2, 4)
    private val drawn = ConcurrentHashMap<Triple<AwningStripe, Int, Int>, PixelMap>()

    /**
     * The mockup's 206 columns, with more of the same pattern on either side for a wider window.
     * `shr` and `and` continue it to negative columns, so the scallops stay where they are.
     */
    fun awning(stripe: AwningStripe, columnsLeft: Int = 0, columnsRight: Int = 0): PixelMap =
        drawn.getOrPut(Triple(stripe, columnsLeft, columnsRight)) { draw(stripe, columnsLeft, columnsRight) }

    private fun draw(stripe: AwningStripe, columnsLeft: Int, columnsRight: Int): PixelMap {
        val painter = PixelPainter(columnsLeft + PixelGrid.COLUMN_ART + columnsRight, HEIGHT)
        for (x in -columnsLeft until PixelGrid.COLUMN_ART + columnsRight) {
            val q = (x + 1) and 15
            val second = ((x + 1) shr 4) and 1 == 1
            val color = if (second) Pal.white else stripe.color
            val shade = if (second) Pal.mist else stripe.shade
            val h = 30 - CUT[q]
            val odd = x and 1 == 1
            val at = x + columnsLeft
            painter.rect(color, at, 0, 1, h)
            painter.rect(shade, at, 20)
            if (odd) painter.rect(shade, at, 19)
            painter.rect(shade, at, h - 3, 1, 3)
            painter.rect(Pal.ink, at, h, 1, 2)
            if (q == 0 || q == 15) painter.rect(Pal.ink, at, 22, 1, h - 20)
            if (odd) painter.rect(Pal.brown, at, h + 2)
            painter.rect(Pal.ink, at, 21)
        }
        return painter.finish()
    }
}
