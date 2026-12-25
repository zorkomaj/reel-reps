package com.example.reel_reps.core.game

import com.example.reel_reps.core.logging.LoggedSet
import com.example.reel_reps.core.logging.Outcome
import com.example.reel_reps.core.logging.Reference
import com.example.reel_reps.core.logging.Scoring
import com.example.reel_reps.core.logging.Session
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.core.logging.SetPerf
import com.example.reel_reps.core.logging.SetType
import org.junit.Assert.assertEquals
import org.junit.Test

private const val DAY = 86_400_000L
private const val NOW = 1_000 * DAY

class SetOutcomeTest {
    private fun kg(weight: Double, reps: Int = 5) = SetPerf(SetKind.WEIGHT_REPS, weight, reps)

    private fun session(daysAgo: Int, vararg sets: SetPerf, warmup: SetPerf? = null) = Session(
        workoutId = 1_000L - daysAgo,
        endedAtMs = NOW - daysAgo * DAY,
        sets = listOfNotNull(warmup?.let { LoggedSet(SetType.WARMUP, it) }) + sets.map { LoggedSet(SetType.NORMAL, it) },
    )

    private fun of(perf: SetPerf, number: Int, history: List<Session>) = SetOutcome.of(perf, number, history, NOW)

    private val history = listOf(session(9, kg(100.0), kg(80.0)), session(6, kg(98.0), kg(90.0)), session(3, kg(95.0), kg(85.0)))

    @Test
    fun aSetIsComparedWithTheBestOfItsNumberInTheLastSessions() {
        assertEquals(Outcome.MATCHED, of(kg(100.0), 1, history))
        assertEquals(Outcome.BELOW, of(kg(95.0), 1, history))
        assertEquals(Outcome.BEAT, of(kg(95.0), 2, history))
        assertEquals(Outcome.MATCHED, of(kg(90.0), 2, history))
        assertEquals(Outcome.RECORD, of(kg(100.5), 2, history))
    }

    @Test
    fun aRecordCountsFromTheThirdSession() {
        assertEquals(Outcome.MATCHED, of(kg(50.0), 1, emptyList()))
        assertEquals(Outcome.BEAT, of(kg(120.0), 1, history.takeLast(1)))
        assertEquals(Outcome.RECORD, of(kg(120.0), 1, history.takeLast(2)))
    }

    @Test
    fun anOldBestStillHoldsTheRecordAfterABreak() {
        val old = List(3) { session(100 + it, kg(100.0)) }
        assertEquals(Outcome.MATCHED, of(kg(60.0), 1, old))
        assertEquals(Outcome.RECORD, of(kg(101.0), 1, old))
    }

    @Test
    fun warmUpsNeitherHoldRecordsNorCountAsSessions() {
        val warm = history.takeLast(1) + Session(1, NOW - 20 * DAY, listOf(LoggedSet(SetType.WARMUP, kg(200.0))))
        assertEquals(Outcome.BEAT, of(kg(120.0), 1, warm))
        assertEquals(Outcome.RECORD, of(kg(120.0), 1, history + session(1, kg(90.0), warmup = kg(200.0))))
    }

    @Test
    fun lessAssistanceAndLongerHoldsAreBetter() {
        fun assisted(kg: Double) = SetPerf(SetKind.ASSISTED, kg, 8)
        fun hold(sec: Int) = SetPerf(SetKind.TIMED, durationSec = sec)
        assertEquals(Outcome.BEAT, of(assisted(15.0), 1, listOf(session(2, assisted(20.0)))))
        assertEquals(Outcome.BELOW, of(assisted(25.0), 1, listOf(session(2, assisted(20.0)))))
        assertEquals(Outcome.BEAT, of(hold(70), 1, listOf(session(2, hold(60)))))
    }

    /** The set table puts these two together in the same way. */
    @Test
    fun agreesWithScoringAndReference() {
        val best = history.flatMap { it.sets }.maxOf { Scoring.score(it.perf) }
        for (number in 1..4) for (weight in 70..110) {
            val perf = kg(weight.toDouble())
            val reference = Reference.referenceFor(number, history, NOW)?.let(Scoring::score)
            assertEquals(Scoring.outcome(Scoring.score(perf), reference, best, sessionNumber = 4), of(perf, number, history))
        }
    }
}
