package com.example.reel_reps.ui.pixel

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.floor
import kotlin.math.hypot

/** UI spec 5.6: the bottom bar's centre button, 41 × 42, with a dumbbell in its hole. */
object LifeRingArt {
    private const val CENTRE = 20

    /** Offset from the centre and half height of the dumbbell's four plates. */
    private val PLATES = listOf(-6 to 6, 4 to 6, -9 to 4, 7 to 4)

    val ring: PixelMap by lazy {
        val painter = PixelPainter(41, 42)
        painter.disc(Pal.ink, CENTRE, CENTRE + 1, 20)
        painter.disc(Pal.ink, CENTRE, CENTRE, 20)
        for (y in -18..18) for (x in -18..18) {
            colorAt(x, y)?.let { painter.rect(it, CENTRE + x, CENTRE + y) }
        }
        painter.rect(Pal.ink, CENTRE - 6, CENTRE - 2, 13, 5)
        painter.rect(Pal.mist, CENTRE - 6, CENTRE - 1, 13, 2)
        painter.rect(Pal.steel, CENTRE - 6, CENTRE + 1, 13, 1)
        for ((x, h) in PLATES) {
            painter.rect(Pal.ink, CENTRE + x - 1, CENTRE - h, 5, h * 2 + 1)
            painter.rect(Pal.slate, CENTRE + x, CENTRE - h + 1, 3, h * 2 - 1)
            painter.rect(Pal.mist, CENTRE + x, CENTRE - h + 1, 1, h * 2 - 1)
        }
        painter.finish()
    }

    private fun colorAt(x: Int, y: Int) = run {
        val d = hypot(x.toDouble(), y.toDouble())
        when {
            d > 18.6 -> null
            d > 10.4 && d < 11.6 -> Pal.ink
            d < 11.6 -> if (y < -7) Pal.amber else Pal.yellow
            else -> {
                val sector = floor((atan2(y.toDouble(), x.toDouble()) / PI * 4 + 8 + .5) % 8).toInt()
                val l = x * .5 + y
                val shaded = l > 13 || (l > 11 && (x + y) and 1 == 1) || (d < 13 && y < 0 && l < -6)
                when {
                    sector and 1 == 1 -> if (shaded) Pal.mist else Pal.white
                    shaded -> Pal.rust
                    l < -15 -> Pal.amber
                    else -> Pal.orange
                }
            }
        }
    }
}
