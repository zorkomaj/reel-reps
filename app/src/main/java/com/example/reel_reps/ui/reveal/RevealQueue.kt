package com.example.reel_reps.ui.reveal

import com.example.reel_reps.core.game.CastSource
import com.example.reel_reps.data.game.RevealedFish

/** What is to be shown next. */
sealed interface Reveal {
    data class OfCatch(val fish: RevealedFish) : Reveal

    /** All that walking has caught, at once. */
    data class OfHaul(val fish: List<RevealedFish>) : Reveal
}

/**
 * The [unseen] catches, oldest first, as the database last told them. Those in [closed] were closed
 * since, and are only waiting to be marked as seen: they must not come up again.
 */
internal data class RevealQueue(val unseen: List<RevealedFish> = emptyList(), val closed: Set<Long> = emptySet()) {
    /** Once the database no longer has a closed one among the [unseen], there is nothing left to remember. */
    fun told(unseen: List<RevealedFish>) = RevealQueue(unseen, closed intersect unseen.mapTo(mutableSetOf()) { it.catch.id })

    fun close(catchIds: List<Long>) = copy(closed = closed + catchIds)

    /** Catches of sets come first, one by one. The haul never comes over a workout in progress. */
    fun next(workoutInProgress: Boolean): Reveal? {
        val (sets, steps) = unseen.filter { it.catch.id !in closed }.partition { it.catch.source == CastSource.SET }
        return when {
            sets.isNotEmpty() -> Reveal.OfCatch(sets.first())
            steps.isNotEmpty() && !workoutInProgress -> Reveal.OfHaul(steps)
            else -> null
        }
    }
}
