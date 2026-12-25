package com.example.reel_reps.core.game

import com.example.reel_reps.core.logging.DatedSet
import com.example.reel_reps.core.logging.Outcome
import com.example.reel_reps.core.logging.Records
import com.example.reel_reps.core.logging.Reference
import com.example.reel_reps.core.logging.Scoring
import com.example.reel_reps.core.logging.Session
import com.example.reel_reps.core.logging.SetPerf

/** The same answer that the set table shows. */
object SetOutcome {
    /** [setNumber] is 1-based among NORMAL sets; everything compares as of the start of the workout. */
    fun of(perf: SetPerf, setNumber: Int, history: List<Session>, startedAtMs: Long): Outcome {
        val records = Records.compute(
            history.flatMap { session -> session.sets.map { DatedSet(session.workoutId, session.endedAtMs, it.type, it.perf) } },
        )
        return Scoring.outcome(
            current = Scoring.score(perf),
            reference = Reference.referenceFor(setNumber, history, startedAtMs)?.let(Scoring::score),
            allTimeBest = records.bestScore?.value,
            sessionNumber = records.sessionCount + 1,
        )
    }
}
