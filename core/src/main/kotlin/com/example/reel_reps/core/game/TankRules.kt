package com.example.reel_reps.core.game

object TankRules {
    fun places(caughtSpecies: Int, config: GameConfig = GameConfig.Default): Int = config.tankStart

    /** The length to draw a fish at in the tank, in art pixels. */
    fun bodyLength(lengthMm: Int): Int = 40
}
