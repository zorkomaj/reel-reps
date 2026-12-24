package com.example.reel_reps.core.logging

object Scoring {
    const val NOMINAL_BODYWEIGHT_KG = 70.0
    const val MATCH_TOLERANCE = 0.02
    const val MIN_SESSIONS_FOR_RECORD = 3

    /** One number per set, higher is better. Only comparable between sets of the same kind. */
    fun score(p: SetPerf): Double {
        val weight = p.weightKg ?: 0.0
        val reps = p.reps ?: 0
        return when (p.kind) {
            SetKind.WEIGHT_REPS -> if (reps == 1) weight else epley(weight, reps)
            SetKind.BODYWEIGHT_REPS -> epley(NOMINAL_BODYWEIGHT_KG + weight, reps)
            SetKind.ASSISTED -> epley(maxOf(0.0, NOMINAL_BODYWEIGHT_KG - weight), reps)
            SetKind.TIMED -> (p.durationSec ?: 0).toDouble()
        }
    }

    /**
     * How [current] compares. A record needs only [allTimeBest]. [reference] is the previous score,
     * null when there is none to compare with, such as the first time ever or after a long break.
     * [sessionNumber] counts the current session.
     */
    fun outcome(current: Double, reference: Double?, allTimeBest: Double?, sessionNumber: Int): Outcome = when {
        allTimeBest != null && current > allTimeBest && sessionNumber >= MIN_SESSIONS_FOR_RECORD -> Outcome.RECORD
        reference == null -> Outcome.MATCHED
        current > reference * (1 + MATCH_TOLERANCE) -> Outcome.BEAT
        current >= reference * (1 - MATCH_TOLERANCE) -> Outcome.MATCHED
        else -> Outcome.BELOW
    }

    private fun epley(load: Double, reps: Int): Double = if (reps <= 0) 0.0 else load * (1 + reps / 30.0)
}

object Xp {
    fun forOutcome(o: Outcome): Int = when (o) {
        Outcome.BELOW -> 10
        Outcome.MATCHED -> 15
        Outcome.BEAT -> 20
        Outcome.RECORD -> 35
    }
}
