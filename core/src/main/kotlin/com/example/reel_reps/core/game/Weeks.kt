package com.example.reel_reps.core.game

/** Calendar weeks, Monday to Sunday, numbered from the one with 1 January 1970. */
object Weeks {
    fun of(epochDay: Long): Long = Math.floorDiv(epochDay + 3, 7L)

    /** [marksByWeek]: working sets, or active days for the Open sea. */
    fun keptUp(
        marksByWeek: Map<Long, Int>,
        currentWeek: Long,
        needed: Int,
        config: GameConfig = GameConfig.Default,
    ): Int = 0
}
