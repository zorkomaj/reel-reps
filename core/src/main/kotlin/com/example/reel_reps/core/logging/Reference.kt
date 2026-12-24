package com.example.reel_reps.core.logging

/** Chooses the "previous" set that a new set is compared with. */
object Reference {
    const val SESSIONS = 3
    const val MAX_AGE_DAYS = 42L

    private const val DAY_MS = 86_400_000L

    /**
     * The best set with this number in the last [SESSIONS] recent sessions that have a NORMAL set. If
     * none of them has that number, the best of their last sets. Null when there is nothing recent.
     * [setNumber] is 1-based among NORMAL sets.
     */
    fun referenceFor(setNumber: Int, history: List<Session>, nowMs: Long): SetPerf? {
        val sessions = recentSets(SetType.NORMAL, history, nowMs)
            .take(SESSIONS)
            .asReversed() // earliest first, so that maxBy gives ties to the earliest
        val candidates = sessions.mapNotNull { it.getOrNull(setNumber - 1) }
            .ifEmpty { sessions.map { it.last() } }
        return candidates.maxByOrNull(Scoring::score)
    }

    /** The last warm-up of the most recent session that has one, within [MAX_AGE_DAYS]. */
    fun warmupReference(history: List<Session>, nowMs: Long): SetPerf? =
        recentSets(SetType.WARMUP, history, nowMs).firstOrNull()?.last()

    /**
     * The sets of one type per session, newest session first, without the sessions that have none.
     * The workout id only settles equal end times, so that input order never matters.
     */
    private fun recentSets(type: SetType, history: List<Session>, nowMs: Long): List<List<SetPerf>> =
        history.filter { nowMs - it.endedAtMs <= MAX_AGE_DAYS * DAY_MS }
            .sortedWith(compareByDescending<Session> { it.endedAtMs }.thenByDescending { it.workoutId })
            .map { session -> session.sets.filter { it.type == type }.map { it.perf } }
            .filter { it.isNotEmpty() }
}
