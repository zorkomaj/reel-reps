package com.example.reel_reps.core.game

import kotlin.math.ln
import kotlin.math.roundToInt

object TankRules {
    private const val TO_SCALE_UP_TO_CM = 60.0

    fun places(caughtSpecies: Int, config: GameConfig = GameConfig.Default): Int =
        minOf(config.tankMax, config.tankStart + caughtSpecies / config.tankSpeciesPerPlace)

    /** The length to draw a fish at in the tank, in art pixels: to scale up to 60 cm, compressed above. */
    fun bodyLength(lengthMm: Int): Int {
        val cm = lengthMm / 10.0
        val pixels = if (cm <= TO_SCALE_UP_TO_CM) cm * 1.05 else 63 + 16 * ln(cm / TO_SCALE_UP_TO_CM)
        return pixels.roundToInt().coerceIn(10, 120)
    }
}
