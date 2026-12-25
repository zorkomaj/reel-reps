package com.example.reel_reps.core.game

object Skill {
    fun level(xp: Int, config: GameConfig = GameConfig.Default): Int = 1

    /** 0 to 1 towards the next level. */
    fun progress(xp: Int, config: GameConfig = GameConfig.Default): Float = 0f
}
