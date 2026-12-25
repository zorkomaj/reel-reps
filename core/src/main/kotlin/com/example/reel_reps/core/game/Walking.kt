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
    /** Known days needed before a day is compared with the average. */
    private const val MIN_AVERAGE_DAYS = 7

    /**
     * The day from which steps pay. [stored] is null before the first reading. One after [today] comes from a
     * clock that was set ahead, and would keep the sea closed until then.
     */
    fun sinceDay(stored: Long?, today: Long): Long = minOf(stored ?: today, today)

    /**
     * [read]: steps by day from Health Connect. [sinceDay]: the day access was first given.
     * One settlement for every day read up to [today], oldest first. Casts, bait and xp of a day only ever rise.
     */
    fun settle(
        read: Map<Long, Int>,
        known: Map<Long, StepDay>,
        today: Long,
        sinceDay: Long,
        config: GameConfig = GameConfig.Default,
    ): List<StepSettlement> {
        val steps = known.mapValues { it.value.steps } + read.mapValues { it.value.coerceAtLeast(0) }
        val firstPaidDay = maxOf(sinceDay, today - config.catchUpDays)
        return read.keys.filter { it <= today }.sorted().map { epochDay ->
            val walked = steps.getValue(epochDay)
            val stored = known[epochDay]
            val counts = stored?.counts == true || epochDay >= firstPaidDay
            val castsBefore = stored?.castsMade ?: 0
            val casts = if (!counts) 0 else {
                (minOf(config.seaCastsPerDay, walked / config.stepsPerCast) - castsBefore).coerceAtLeast(0)
            }
            val bait = if (counts) minOf(config.baitPerDay, walked / config.stepsPerBait) else 0
            val xp = if (counts) walked / config.stepsPerXp else 0
            val day = StepDay(
                epochDay = epochDay,
                steps = walked,
                counts = counts,
                castsMade = castsBefore + casts,
                baitEarned = maxOf(bait, stored?.baitEarned ?: 0),
                xp = maxOf(xp, stored?.xp ?: 0),
            )
            StepSettlement(day, casts, outcome(epochDay, today, steps, config))
        }
    }

    /** Bait is counted by day, so nothing carries over midnight. 0 once the day's bait is all earned. */
    fun stepsToNextBait(stepsToday: Int, config: GameConfig = GameConfig.Default): Int {
        val walked = stepsToday.coerceAtLeast(0)
        if (walked / config.stepsPerBait >= config.baitPerDay) return 0
        return config.stepsPerBait - walked % config.stepsPerBait
    }

    /** Against the mean of the known days before [day]. Never RECORD, and never BELOW for a day that is not over. */
    private fun outcome(day: Long, today: Long, steps: Map<Long, Int>, config: GameConfig): Outcome {
        val before = (day - config.averageDays until day).mapNotNull { steps[it] }
        if (before.size < MIN_AVERAGE_DAYS) return Outcome.MATCHED
        // whole numbers, so that exactly 110 % or 90 % of the average is MATCHED
        val scaled = steps.getValue(day).toLong() * 10 * before.size
        val sum = before.sumOf { it.toLong() }
        return when {
            scaled > sum * 11 -> Outcome.BEAT
            scaled < sum * 9 && day < today -> Outcome.BELOW
            else -> Outcome.MATCHED
        }
    }
}
