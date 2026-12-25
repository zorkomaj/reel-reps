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
    ): Int {
        fun enough(week: Long) = (marksByWeek[week] ?: 0) >= needed
        val firstWeek = marksByWeek.keys.minOrNull() ?: return 0
        val finished = (firstWeek until currentWeek).fold(0) { kept, week ->
            when {
                enough(week) -> kept + 1
                kept == 0 -> 0
                else -> maxOf(1, kept - config.weekLoss)
            }
        }
        // The current week is not over, so it can only add.
        return if (enough(currentWeek)) finished + 1 else finished
    }
}
