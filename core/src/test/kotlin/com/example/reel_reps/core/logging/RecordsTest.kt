package com.example.reel_reps.core.logging

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RecordsTest {
    private fun wr(kg: Double?, reps: Int?) = SetPerf(SetKind.WEIGHT_REPS, kg, reps)
    private fun bw(added: Double?, reps: Int) = SetPerf(SetKind.BODYWEIGHT_REPS, added, reps)
    private fun assisted(kg: Double, reps: Int) = SetPerf(SetKind.ASSISTED, kg, reps)
    private fun timed(sec: Int) = SetPerf(SetKind.TIMED, durationSec = sec)
    private fun n(workoutId: Long, atMs: Long, perf: SetPerf) = DatedSet(workoutId, atMs, SetType.NORMAL, perf)
    private fun w(workoutId: Long, atMs: Long, perf: SetPerf) = DatedSet(workoutId, atMs, SetType.WARMUP, perf)

    @Test fun heaviestIsByWeightNotScore() {
        val r = Records.compute(
            listOf(
                n(1, 100, wr(50.0, 3)),
                n(1, 200, wr(45.0, 12)),
                n(1, 300, wr(90.0, 0)),
                n(1, 400, wr(95.0, null)),
                n(1, 500, wr(null, 10)),
            ),
        )
        assertEquals(RecordEntry(50.0, wr(50.0, 3), 100), r.heaviest)
        assertEquals(63.0, r.bestScore!!.value, 1e-9)
        assertEquals(wr(45.0, 12), r.bestScore.perf)
        assertEquals(200L, r.bestScore.atMs)
    }

    @Test fun bestRepsAtWeightPerWeight() {
        val weighted = Records.compute(
            listOf(
                n(1, 100, wr(45.0, 8)),
                n(1, 200, wr(45.0, 10)),
                n(2, 300, wr(50.0, 5)),
                n(2, 400, wr(45.0, 9)),
                n(2, 500, wr(60.0, 0)),
            ),
        )
        assertEquals(
            mapOf(45.0 to RecordEntry(10.0, wr(45.0, 10), 200), 50.0 to RecordEntry(5.0, wr(50.0, 5), 300)),
            weighted.bestRepsAtWeight,
        )

        val bodyweight = Records.compute(listOf(n(1, 100, bw(null, 12)), n(1, 200, bw(0.0, 11)), n(1, 300, bw(10.0, 6))))
        assertEquals(
            mapOf(0.0 to RecordEntry(12.0, bw(null, 12), 100), 10.0 to RecordEntry(6.0, bw(10.0, 6), 300)),
            bodyweight.bestRepsAtWeight,
        )
        assertNull(bodyweight.heaviest)

        val helped = Records.compute(listOf(n(1, 100, assisted(20.0, 8)), n(1, 200, assisted(20.0, 9))))
        assertEquals(mapOf(20.0 to RecordEntry(9.0, assisted(20.0, 9), 200)), helped.bestRepsAtWeight)
        assertNull(helped.heaviest)
    }

    @Test fun setVolume() {
        val r = Records.compute(listOf(n(1, 100, wr(60.0, 5)), n(1, 200, wr(45.0, 10)), n(2, 300, wr(50.0, 8))))
        assertEquals(RecordEntry(450.0, wr(45.0, 10), 200), r.bestSetVolume)

        val bodyweight = Records.compute(listOf(n(1, 100, bw(10.0, 12))))
        assertNull(bodyweight.bestSetVolume)
        assertNull(bodyweight.bestSessionVolume)
    }

    @Test fun sessionVolumeSumsOneWorkout() {
        val r = Records.compute(
            listOf(
                n(1, 100, wr(60.0, 10)), // 600, the best single set, in the smaller workout
                n(2, 200, wr(40.0, 10)), // 400
                n(2, 300, wr(45.0, 10)), // 450
                n(2, 400, wr(40.0, 8)), // 320
                n(2, 500, wr(40.0, 0)), // not counted, so not the time of the record either
            ),
        )
        assertEquals(RecordEntry(1170.0, wr(45.0, 10), 400), r.bestSessionVolume)
        assertEquals(RecordEntry(600.0, wr(60.0, 10), 100), r.bestSetVolume)
    }

    @Test fun warmupsExcluded() {
        val r = Records.compute(listOf(w(1, 100, wr(100.0, 20)), n(1, 200, wr(45.0, 10)), w(1, 300, wr(45.0, 15))))
        val only = wr(45.0, 10)
        assertEquals(RecordEntry(45.0, only, 200), r.heaviest)
        assertEquals(RecordEntry(Scoring.score(only), only, 200), r.bestScore)
        assertEquals(mapOf(45.0 to RecordEntry(10.0, only, 200)), r.bestRepsAtWeight)
        assertEquals(RecordEntry(450.0, only, 200), r.bestSetVolume)
        assertEquals(RecordEntry(450.0, only, 200), r.bestSessionVolume)
    }

    @Test fun tieGoesToEarliest() {
        // Input is newest first, so taking the first or the last of the list would both be caught.
        val sets = listOf(n(3, 300, wr(45.0, 10)), n(1, 100, wr(45.0, 10)), n(2, 200, wr(45.0, 10)))
        val r = Records.compute(sets)
        assertEquals(100L, r.heaviest!!.atMs)
        assertEquals(100L, r.bestScore!!.atMs)
        assertEquals(100L, r.bestRepsAtWeight.getValue(45.0).atMs)
        assertEquals(100L, r.bestSetVolume!!.atMs)
        assertEquals(100L, r.bestSessionVolume!!.atMs)

        // Same time as well: first in the list. 50 x 30 and 100 x 1 both score exactly 100.
        val sameTime = listOf(n(1, 100, wr(50.0, 30)), n(1, 100, wr(100.0, 1)))
        assertEquals(wr(50.0, 30), Records.compute(sameTime).bestScore!!.perf)
        assertEquals(wr(100.0, 1), Records.compute(sameTime.reversed()).bestScore!!.perf)
    }

    @Test fun sessionCountCountsDistinctWorkouts() {
        val r = Records.compute(
            listOf(
                n(1, 100, wr(45.0, 10)),
                n(1, 200, wr(45.0, 10)),
                n(2, 300, wr(45.0, 10)),
                w(3, 400, wr(20.0, 10)), // warm-up only: not a session of this exercise
            ),
        )
        assertEquals(2, r.sessionCount)
    }

    @Test fun trendIsOldestFirstOnePointPerWorkout() {
        val trend = Records.trend(
            listOf(
                n(2, 500, wr(50.0, 30)), // 100
                n(2, 600, wr(80.0, 1)), // 80
                w(2, 700, wr(200.0, 1)),
                n(1, 100, wr(60.0, 1)), // 60
                n(1, 200, wr(70.0, 1)), // 70
                w(3, 900, wr(90.0, 1)),
            ),
        )
        assertEquals(listOf(200L to 70.0, 600L to 100.0), trend)
    }

    @Test fun emptyInputGivesNullsAndZero() {
        assertEquals(ExerciseRecords(null, null, emptyMap(), null, null, 0), Records.compute(emptyList()))
        assertEquals(emptyList<Pair<Long, Double>>(), Records.trend(emptyList()))
    }

    @Test fun timedExerciseHasNoHeaviestButHasBestScore() {
        val r = Records.compute(listOf(n(1, 100, timed(45)), n(2, 200, timed(60)), n(2, 300, timed(50))))
        assertEquals(ExerciseRecords(null, RecordEntry(60.0, timed(60), 200), emptyMap(), null, null, 2), r)
        assertNull(Records.compute(listOf(n(1, 100, timed(0)))).bestScore)
    }

    @Test fun bestFigureOfWeightsIsTheEstimate() {
        val r = Records.bestFigure(listOf(n(1, 100, wr(50.0, 3)), n(1, 200, wr(45.0, 12)), w(1, 300, wr(90.0, 9))))
        val only = wr(45.0, 12)
        assertEquals(RecordEntry(Scoring.score(only), only, 200), r)
        assertEquals(0.0, Records.bestFigure(listOf(n(1, 100, wr(0.0, 10))))!!.value, 0.0)
    }

    @Test fun bestFigureOfBodyweightIsTheMostReps() {
        val sets = listOf(n(1, 100, bw(20.0, 8)), n(1, 200, bw(null, 12)), n(2, 300, bw(5.0, 12)), n(3, 400, bw(5.0, 12)))
        assertEquals(RecordEntry(12.0, bw(5.0, 12), 300), Records.bestFigure(sets))
    }

    @Test fun bestFigureOfTimedIsTheLongest() {
        assertEquals(RecordEntry(60.0, timed(60), 200), Records.bestFigure(listOf(n(1, 100, timed(45)), n(2, 200, timed(60)))))
    }

    @Test fun bestFigureOfAssistedIsTheLowestAssistance() {
        val sets = listOf(
            n(1, 100, assisted(30.0, 15)),
            n(2, 200, assisted(20.0, 5)),
            n(3, 300, assisted(20.0, 7)),
            n(4, 400, assisted(10.0, 0)), // not done
            w(4, 500, assisted(5.0, 5)),
        )
        assertEquals(RecordEntry(20.0, assisted(20.0, 7), 300), Records.bestFigure(sets))
    }

    private fun figures(vararg sets: DatedSet) = Records.figureTrend(sets.toList()).map { it.atMs to it.value }

    @Test fun figureTrendOfWeightsIsTheBestEstimateOfEachWorkout() {
        val trend = figures(
            n(2, 500, wr(50.0, 30)), // 100
            n(2, 600, wr(80.0, 1)), // 80
            w(2, 700, wr(200.0, 1)),
            n(1, 100, wr(60.0, 1)), // 60
            n(1, 200, wr(70.0, 1)), // 70
            w(3, 900, wr(90.0, 1)),
            n(4, 950, wr(90.0, 0)), // not done
        )
        assertEquals(listOf(200L to 70.0, 500L to 100.0), trend)
        assertEquals(emptyList<Pair<Long, Double>>(), figures())
    }

    @Test fun figureTrendOfBodyweightIsReps() =
        // The estimate would rate the added weight higher.
        assertEquals(listOf(100L to 12.0, 300L to 14.0), figures(n(1, 100, bw(null, 12)), n(1, 200, bw(30.0, 6)), n(2, 300, bw(null, 14))))

    @Test fun figureTrendOfTimedIsSeconds() =
        assertEquals(listOf(200L to 60.0, 300L to 50.0), figures(n(1, 100, timed(45)), n(1, 200, timed(60)), n(2, 300, timed(50))))

    @Test fun figureTrendOfAssistedIsTheLowestAssistance() =
        // By the estimate, 30 kg x 12 is the better set of the two workouts.
        assertEquals(
            listOf(200L to 30.0, 300L to 22.5),
            figures(n(1, 100, assisted(35.0, 15)), n(1, 200, assisted(30.0, 12)), n(2, 300, assisted(22.5, 5))),
        )

    @Test fun atTheSameWeightMoreRepsAreTheHeaviest() {
        val r = Records.compute(listOf(n(1, 100, wr(60.0, 5)), n(2, 200, wr(60.0, 8)), n(3, 300, wr(60.0, 8)), n(3, 400, wr(50.0, 20))))
        assertEquals(RecordEntry(60.0, wr(60.0, 8), 200), r.heaviest)
    }

    @Test fun nothingDoneHasNoBestFigure() {
        assertNull(Records.bestFigure(emptyList()))
        assertNull(Records.bestFigure(listOf(n(1, 100, timed(0)), n(1, 200, wr(45.0, null)), w(1, 300, wr(45.0, 10)))))
    }
}
