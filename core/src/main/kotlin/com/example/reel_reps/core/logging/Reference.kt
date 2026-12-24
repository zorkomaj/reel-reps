package com.example.reel_reps.core.logging

/** Chooses the "previous" set that a new set is compared with. */
object Reference {
    const val SESSIONS = 3
    const val MAX_AGE_DAYS = 42L

    private const val DAY_MS = 86_400_000L

    /**
     * The best set with this number in the recent sessions. If none of them has that number, the best
     * of their last sets. Null when there is nothing recent. [setNumber] is 1-based among NORMAL sets.
     */
    fun referenceFor(setNumber: Int, history: List<Session>, nowMs: Long): SetPerf? {
        val sessions = recent(history, nowMs)
            .asReversed() // earliest first, so that maxBy gives ties to the earliest
            .map { session -> session.sets.filter { it.type == SetType.NORMAL }.map { it.perf } }
        val candidates = sessions.mapNotNull { it.getOrNull(setNumber - 1) }
            .ifEmpty { sessions.mapNotNull { it.lastOrNull() } }
        return candidates.maxByOrNull(Scoring::score)
    }

    /** The last warm-up of the most recent session that has one, within the same window. */
    fun warmupReference(history: List<Session>, nowMs: Long): SetPerf? =
        recent(history, nowMs).firstNotNullOfOrNull { session ->
            session.sets.lastOrNull { it.type == SetType.WARMUP }?.perf
        }

    /** Newest first. The workout id only settles equal end times, so that input order never matters. */
    private fun recent(history: List<Session>, nowMs: Long): List<Session> =
        history.filter { nowMs - it.endedAtMs <= MAX_AGE_DAYS * DAY_MS }
            .sortedWith(compareByDescending<Session> { it.endedAtMs }.thenByDescending { it.workoutId })
            .take(SESSIONS)
}
