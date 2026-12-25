package com.example.reel_reps.core.game

import com.example.reel_reps.core.logging.Outcome

data class StepDay(
    val epochDay: Long,
    val steps: Int,
    val counts: Boolean,
    val castsMade: Int,
    val baitEarned: Int,
    val xp: Int,
)

/** [day] is the row to store, with castsMade already raised by [casts]. */
data class StepSettlement(val day: StepDay, val casts: Int, val outcome: Outcome)

object Walking {
    /** [read]: steps by day from Health Connect. [sinceDay]: the day access was first given. */
    fun settle(
        read: Map<Long, Int>,
        known: Map<Long, StepDay>,
        today: Long,
        sinceDay: Long,
        config: GameConfig = GameConfig.Default,
    ): List<StepSettlement> = emptyList()

    fun stepsToNextBait(stepsToday: Int, config: GameConfig = GameConfig.Default): Int = config.stepsPerBait
}
