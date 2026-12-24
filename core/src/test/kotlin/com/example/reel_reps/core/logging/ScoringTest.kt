package com.example.reel_reps.core.logging

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScoringTest {
    private fun wr(kg: Double, reps: Int) = SetPerf(SetKind.WEIGHT_REPS, kg, reps)
    @Test fun epley() { assertEquals(60.0, Scoring.score(wr(45.0, 10)), 1e-9) }
    @Test fun oneMoreRepCountsLikeMoreWeight() {
        assertEquals(61.5, Scoring.score(wr(45.0, 11)), 1e-9)
        assertEquals(63.3333, Scoring.score(wr(47.5, 10)), 1e-3)
    }
    @Test fun singleRepScoresItsWeight() { assertEquals(100.0, Scoring.score(wr(100.0, 1)), 1e-9) }
    @Test fun zeroOrMissingRepsScoreZero() {
        assertEquals(0.0, Scoring.score(wr(45.0, 0)), 1e-9)
        assertEquals(0.0, Scoring.score(SetPerf(SetKind.WEIGHT_REPS, 45.0, null)), 1e-9)
    }
    @Test fun bodyweight() { assertEquals(98.0, Scoring.score(SetPerf(SetKind.BODYWEIGHT_REPS, null, 12)), 1e-9) }
    @Test fun addedWeightHelpsBodyweight() {
        assertTrue(Scoring.score(SetPerf(SetKind.BODYWEIGHT_REPS, 10.0, 12)) > Scoring.score(SetPerf(SetKind.BODYWEIGHT_REPS, null, 12)))
    }
    @Test fun lessAssistanceIsBetter() {
        val a = SetPerf(SetKind.ASSISTED, 20.0, 8); val b = SetPerf(SetKind.ASSISTED, 30.0, 8)
        assertEquals(63.3333, Scoring.score(a), 1e-3); assertTrue(Scoring.score(a) > Scoring.score(b))
    }
    @Test fun assistanceAboveNominalNeverGoesNegative() { assertEquals(0.0, Scoring.score(SetPerf(SetKind.ASSISTED, 90.0, 8)), 1e-9) }
    @Test fun timed() { assertEquals(45.0, Scoring.score(SetPerf(SetKind.TIMED, durationSec = 45)), 1e-9) }

    @Test fun firstTimeEverIsMatched() { assertEquals(Outcome.MATCHED, Scoring.outcome(60.0, null, null, 1)) }
    @Test fun within2PercentIsMatched() {
        assertEquals(Outcome.MATCHED, Scoring.outcome(60.0, 60.0, 80.0, 5))
        assertEquals(Outcome.MATCHED, Scoring.outcome(60.9, 60.0, 80.0, 5))
        assertEquals(Outcome.MATCHED, Scoring.outcome(59.0, 60.0, 80.0, 5))
    }
    @Test fun above2PercentIsBeat() { assertEquals(Outcome.BEAT, Scoring.outcome(61.5, 60.0, 80.0, 5)) }
    @Test fun below2PercentIsBelow() { assertEquals(Outcome.BELOW, Scoring.outcome(58.0, 60.0, 80.0, 5)) }
    @Test fun recordNeedsThirdSession() {
        assertEquals(Outcome.RECORD, Scoring.outcome(81.0, 60.0, 80.0, 3))
        assertEquals(Outcome.BEAT, Scoring.outcome(81.0, 60.0, 80.0, 2))
    }
    @Test fun equalToBestIsNotARecord() { assertEquals(Outcome.BEAT, Scoring.outcome(80.0, 60.0, 80.0, 5)) }
    @Test fun recordAfterALongBreakNeedsNoReference() {
        assertEquals(Outcome.RECORD, Scoring.outcome(81.0, null, 80.0, 5))
        assertEquals(Outcome.MATCHED, Scoring.outcome(81.0, null, 80.0, 2))
    }
    @Test fun noReferenceBelowTheBestIsMatched() { assertEquals(Outcome.MATCHED, Scoring.outcome(50.0, null, 80.0, 5)) }
    @Test fun xpValues() {
        assertEquals(listOf(10, 15, 20, 35), Outcome.values().map(Xp::forOutcome))
    }
}
