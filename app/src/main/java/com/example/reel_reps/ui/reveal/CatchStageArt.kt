package com.example.reel_reps.ui.reveal

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.example.reel_reps.core.roster.Species
import com.example.reel_reps.core.sprite.SpriteLook
import com.example.reel_reps.core.sprite.Sprites
import com.example.reel_reps.core.sprite.Tone
import com.example.reel_reps.ui.fish.FishBox
import com.example.reel_reps.ui.fish.FishImages
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelMap
import com.example.reel_reps.ui.pixel.PixelPainter
import com.example.reel_reps.ui.pixel.dither
import com.example.reel_reps.ui.pixel.sparkle
import com.example.reel_reps.ui.pixel.sprite
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What came of drawing a catch: no [drawings] for an animal that cannot be drawn. */
internal class Drawn(val drawings: CatchDrawings?)

/** The animal of a catch, in its colours and as the four growing silhouettes. */
internal class CatchDrawings(val fish: PixelMap, val silhouettes: List<PixelMap>) {
    companion object {
        private val SILHOUETTE_WIDTHS = listOf(26, 46, 64, 80)

        suspend fun of(species: Species, shiny: Boolean): CatchDrawings = withContext(Dispatchers.Default) {
            CatchDrawings(
                fish = FishImages.fit(species, FishBox.CATCH, SpriteLook(shiny = shiny)),
                silhouettes = SILHOUETTE_WIDTHS.map { width ->
                    val look = SpriteLook(silhouette = Tone.white, edge = Tone.ink)
                    val drawn = Sprites.fit(species.sprite, width, FishBox.CATCH.h, look)
                    PixelMap(drawn.width, drawn.height, drawn.argb)
                },
            )
        }
    }
}

/** The stage above the name of a catch, at 4 units a pixel: UI spec 4.5 and 5.9. */
internal object CatchStageArt {
    const val WIDTH = 93
    const val HEIGHT = 60
    private const val CENTRE_X = 46
    private const val CENTRE_Y = 32
    private const val BURST = 14

    /** The direction of each pixel, seen from the centre. */
    private val angles by lazy {
        DoubleArray(WIDTH * HEIGHT) { atan2((it / WIDTH - CENTRE_Y).toDouble(), (it % WIDTH - CENTRE_X).toDouble()) }
    }

    /**
     * [timeSec] is the clock of all moving art. Without [drawings] there are only the rays, whose
     * colours are [rayA] and [rayB].
     */
    fun paint(
        step: StageStep,
        drawings: CatchDrawings?,
        shiny: Boolean,
        rayA: Color,
        rayB: Color,
        timeSec: Double,
    ): PixelMap {
        if (step == StageStep.Flash) {
            return PixelPainter(WIDTH, HEIGHT).apply { rect(Pal.white, 0, 0, WIDTH, HEIGHT) }.finish()
        }
        val painter = PixelPainter(rays(rayA, rayB, timeSec))
        when {
            drawings == null -> Unit
            step is StageStep.Silhouette -> {
                val pixels = drawings.silhouettes[step.index]
                painter.sprite(pixels, (WIDTH - pixels.width) shr 1, CENTRE_Y - (pixels.height shr 1))
            }
            step is StageStep.Fish -> {
                painter.fish(drawings.fish, shiny, timeSec)
                if (step.burst != null) painter.burst(step.burst)
            }
        }
        return painter.finish()
    }

    /** 18 sectors in turn, which jump on three times a second. */
    private fun rays(a: Color, b: Color, timeSec: Double): PixelMap {
        val turn = floor(timeSec * 3) * .05
        val (first, second) = a.toArgb() to b.toArgb()
        return PixelMap(
            WIDTH,
            HEIGHT,
            IntArray(WIDTH * HEIGHT) {
                if (floor((angles[it] + turn) / (PI / 9) + 18).toInt() and 1 == 1) first else second
            },
        )
    }

    private fun PixelPainter.fish(pixels: PixelMap, shiny: Boolean, timeSec: Double) {
        val x = (WIDTH - pixels.width) shr 1
        val y = CENTRE_Y - (pixels.height shr 1) + (floor(timeSec * 1.6).toInt() and 1)
        dither(Pal.ink, x + 8, 56, pixels.width - 16, 2, .5)
        sprite(pixels, x, y)
        if (shiny) sparkle(x - 4, y - 4, pixels.width + 8, pixels.height + 8, timeSec)
    }

    /** Squares on their way out, [distance] from the centre. */
    private fun PixelPainter.burst(distance: Double) {
        for (i in 0 until BURST) {
            val angle = i / BURST.toDouble() * 6.283
            rect(
                if (i and 1 == 1) Pal.red else Pal.ink,
                (CENTRE_X + cos(angle) * distance).toInt(),
                (CENTRE_Y + sin(angle) * distance * .7).toInt(),
                2,
                2,
            )
        }
    }
}
