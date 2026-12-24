package com.example.reel_reps.core.logging

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReferenceTest {
    private val day = 86_400_000L
    private val now = 1_000 * day

    private fun wr(kg: Double, reps: Int) = SetPerf(SetKind.WEIGHT_REPS, kg, reps)
    private fun n(kg: Double, reps: Int) = LoggedSet(SetType.NORMAL, wr(kg, reps))
    private fun w(kg: Double, reps: Int) = LoggedSet(SetType.WARMUP, wr(kg, reps))
    private fun session(daysAgo: Long, vararg sets: LoggedSet) =
        Session(workoutId = 1_000 - daysAgo, endedAtMs = now - daysAgo * day, sets = sets.toList())

    @Test fun picksBestOfLastThree() {
        val history = listOf(session(2, n(45.0, 11)), session(5, n(47.5, 10)), session(9, n(45.0, 10)))
        assertEquals(wr(47.5, 10), Reference.referenceFor(1, history, now))

        // 50 x 30 and 100 x 1 both score exactly 100: the earlier session wins.
        val tied = listOf(session(2, n(50.0, 30)), session(5, n(100.0, 1)))
        assertEquals(wr(100.0, 1), Reference.referenceFor(1, tied, now))
    }

    @Test fun ignoresAFourthOlderSession() {
        val history = listOf(
            session(2, w(20.0, 5), n(45.0, 10)),
            session(5, n(45.0, 11)),
            session(9, n(45.0, 9)),
            session(12, w(30.0, 5), n(80.0, 10)),
        )
        assertEquals(wr(45.0, 11), Reference.referenceFor(1, history, now))
        assertEquals(wr(20.0, 5), Reference.warmupReference(history, now))

        // Sessions without a warm-up do not use up the places: the fourth one still gives its warm-up.
        val warmupOnlyInFourth = history.drop(1).take(2) + session(1, n(45.0, 10)) + history.last()
        assertEquals(wr(30.0, 5), Reference.warmupReference(warmupOnlyInFourth, now))
    }

    @Test fun ignoresSessionsOlderThan42Days() {
        val old = session(43, w(20.0, 10), n(45.0, 10))
        assertNull(Reference.referenceFor(1, listOf(old), now))
        assertNull(Reference.warmupReference(listOf(old), now))
        assertEquals(wr(40.0, 10), Reference.referenceFor(1, listOf(old, session(3, n(40.0, 10))), now))
    }

    @Test fun aSessionExactly42DaysOldCounts() {
        val history = listOf(session(42, w(20.0, 10), n(45.0, 10)))
        assertEquals(wr(45.0, 10), Reference.referenceFor(1, history, now))
        assertEquals(wr(20.0, 10), Reference.warmupReference(history, now))
        assertNull(Reference.referenceFor(1, history, now + 1))
        assertNull(Reference.warmupReference(history, now + 1))
    }

    @Test fun warmupsAreNotNumbered() {
        val history = listOf(session(2, w(20.0, 10), n(45.0, 10), n(42.5, 10)))
        assertEquals(wr(45.0, 10), Reference.referenceFor(1, history, now))
        assertEquals(wr(42.5, 10), Reference.referenceFor(2, history, now))

        // Only warm-ups: nothing to number, but still a warm-up reference (the last one logged).
        val warmupsOnly = listOf(session(1, w(20.0, 10), w(30.0, 5)))
        assertNull(Reference.referenceFor(1, warmupsOnly, now))
        assertEquals(wr(30.0, 5), Reference.warmupReference(warmupsOnly, now))
    }

    @Test fun warmupOnlySessionDoesNotTakeAPlace() {
        val history = listOf(
            session(1, w(20.0, 10)),
            session(3, n(45.0, 10)),
            session(6, n(45.0, 9)),
            session(9, n(47.5, 10)),
        )
        assertEquals(wr(47.5, 10), Reference.referenceFor(1, history, now))
    }

    @Test fun fourthSetFallsBackToLastSet() {
        val history = listOf(
            session(2, n(60.0, 10), n(50.0, 10), n(40.0, 10)),
            session(5, n(60.0, 10), n(50.0, 10), n(42.5, 10)),
            session(9, n(60.0, 10), n(50.0, 10), n(40.0, 9)),
        )
        assertEquals(wr(42.5, 10), Reference.referenceFor(4, history, now))

        // One session does have a fourth set, so only fourth sets compete, however weak it is.
        val withFourth = history.drop(1) + session(1, n(60.0, 10), n(50.0, 10), n(40.0, 10), n(30.0, 8))
        assertEquals(wr(30.0, 8), Reference.referenceFor(4, withFourth, now))
    }

    @Test fun emptyHistoryIsNull() {
        assertNull(Reference.referenceFor(1, emptyList(), now))
        assertNull(Reference.warmupReference(emptyList(), now))
    }

    @Test fun historyOrderDoesNotMatter() {
        val a = session(2, w(20.0, 8), n(50.0, 30))
        val b = session(5, w(25.0, 8), n(100.0, 1))
        val c = session(9, n(45.0, 9))
        val tooOld = session(12, w(30.0, 8), n(120.0, 5))
        listOf(
            listOf(a, b, c, tooOld),
            listOf(tooOld, c, b, a),
            listOf(c, a, tooOld, b),
            listOf(b, tooOld, a, c),
        ).forEach { history ->
            assertEquals(wr(100.0, 1), Reference.referenceFor(1, history, now))
            assertEquals(wr(20.0, 8), Reference.warmupReference(history, now))
        }
    }
}
