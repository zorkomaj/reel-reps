package com.example.reel_reps.core.game

object Skill {
    fun level(xp: Int, config: GameConfig = GameConfig.Default): Int {
        var level = 1
        while (xp >= startOf(level + 1, config)) level++
        return level
    }

    /** 0 to 1 towards the next level. */
    fun progress(xp: Int, config: GameConfig = GameConfig.Default): Float {
        val level = level(xp, config)
        val start = startOf(level, config)
        return ((xp - start).toFloat() / (startOf(level + 1, config) - start)).coerceIn(0f, 1f)
    }

    /** The xp at which [level] begins. */
    private fun startOf(level: Int, config: GameConfig): Long = config.levelStep.toLong() * level * (level - 1)
}
