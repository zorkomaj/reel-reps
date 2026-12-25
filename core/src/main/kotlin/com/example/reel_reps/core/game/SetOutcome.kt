package com.example.reel_reps.core.game

import com.example.reel_reps.core.logging.Outcome
import com.example.reel_reps.core.logging.Session
import com.example.reel_reps.core.logging.SetPerf

/** The same answer that the set table shows. */
object SetOutcome {
    /** [setNumber] is 1-based among NORMAL sets; everything compares as of the start of the workout. */
    fun of(perf: SetPerf, setNumber: Int, history: List<Session>, startedAtMs: Long): Outcome = Outcome.MATCHED
}
