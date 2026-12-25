package com.example.reel_reps.ui.records

import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.DatedSet
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.core.logging.SetPerf
import com.example.reel_reps.core.logging.SetType
import com.example.reel_reps.data.db.ExerciseEntity
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private val UTC = ZoneOffset.UTC

class RecordsUiStateTest {
    private fun day(year: Int, month: Int, day: Int) = LocalDate.of(year, month, day).atStartOfDay(UTC).toInstant().toEpochMilli()

    private val now = day(2026, 12, 24)

    private fun exercise(kind: SetKind, name: String = "Lift", group: MuscleGroup = MuscleGroup.CHEST) =
        ExerciseEntity(name, name, group, equipment = null, kind)

    private fun set(workoutId: Long, atMs: Long, perf: SetPerf, type: SetType = SetType.NORMAL) =
        DatedSet(workoutId, atMs, type, perf)

    private fun kg(kg: Double, reps: Int) = SetPerf(SetKind.WEIGHT_REPS, kg, reps)
    private fun added(kg: Double?, reps: Int) = SetPerf(SetKind.BODYWEIGHT_REPS, kg, reps)

    private fun card(kind: SetKind, vararg sets: DatedSet) = recordCard(exercise(kind), sets.toList(), now, UTC)!!

    @Test
    fun datesAreTheSameInEveryLanguage() {
        val before = Locale.getDefault()
        try {
            for (language in listOf("de", "ar", "en-GB")) {
                Locale.setDefault(Locale.forLanguageTag(language))
                assertEquals("24 Dec 2026", dateText(now, UTC))
                assertEquals("5 Sep 2026", dateText(day(2026, 9, 5), UTC))
            }
        } finally {
            Locale.setDefault(before)
        }
    }

    @Test
    fun aMonthOfAnotherYearSaysSo() {
        assertEquals("May", monthText(day(2026, 5, 20), now, UTC))
        assertEquals("Dec", monthText(now, now, UTC))
        assertEquals("Feb", monthText(day(2026, 2, 1), now, UTC))
        assertEquals("Dec 2025", monthText(day(2025, 12, 20), now, UTC))
    }

    @Test
    fun weightsShowTheEstimate() {
        val card = card(
            SetKind.WEIGHT_REPS,
            set(1, day(2026, 5, 20), kg(30.0, 10)),
            set(2, day(2026, 12, 23), kg(45.0, 8)),
            set(2, day(2026, 12, 23) + 1, kg(43.5, 10)),
        )
        assertEquals("Est. 1 rep max", card.figureLabel)
        assertEquals(Figure("58", "kg"), card.figure)
        assertEquals("40 kg in May", card.since)
        assertEquals(Caption("Heaviest", "45 kg × 8"), card.heaviest)
        assertEquals("43.5 kg × 10", card.bestSet)
    }

    @Test
    fun bodyweightShowsReps() {
        val plain = card(SetKind.BODYWEIGHT_REPS, set(1, now, added(null, 12)))
        assertEquals("12 reps", "${plain.figure}")
        assertNull(plain.heaviest)
        assertEquals("12 reps", plain.bestSet)

        val loaded = card(SetKind.BODYWEIGHT_REPS, set(1, now, added(null, 12)), set(1, now, added(10.0, 9)))
        assertEquals("12 reps", "${loaded.figure}")
        assertEquals(Caption("Most added", "+10 kg × 9"), loaded.heaviest)
        assertEquals("+10 kg × 9", loaded.bestSet)
    }

    @Test
    fun holdsShowSeconds() {
        val card = card(SetKind.TIMED, set(1, now, SetPerf(SetKind.TIMED, durationSec = 75)))
        assertEquals("75 s", "${card.figure}")
        assertNull(card.heaviest)
        assertEquals("75 s", card.bestSet)
    }

    @Test
    fun assistedShowsTheLowestAssistance() {
        val card = card(
            SetKind.ASSISTED,
            set(1, day(2026, 11, 2), SetPerf(SetKind.ASSISTED, 30.0, 12)),
            set(2, now, SetPerf(SetKind.ASSISTED, 22.5, 5)),
        )
        assertEquals("22.5 kg", "${card.figure}")
        assertEquals("30 kg in Nov", card.since)
        assertEquals("30 kg × 12", card.bestSet)
    }

    /** Judged by the estimate, the first of these workouts was the better one. */
    @Test
    fun theChartOfAnAssistedExerciseRisesAsTheAssistanceFalls() {
        val card = card(
            SetKind.ASSISTED,
            set(1, day(2026, 11, 2), SetPerf(SetKind.ASSISTED, 30.0, 12)),
            set(2, day(2026, 12, 2), SetPerf(SetKind.ASSISTED, 25.0, 8)),
            set(3, now, SetPerf(SetKind.ASSISTED, 22.5, 5)),
        )
        val steps = chartSteps(SetKind.ASSISTED, listOf(30.0, 25.0, 22.5))
        assertEquals(listOf(22.5, 27.5, 30.0), steps)
        assertArrayEquals(TrendArt.chart(steps).argb, card.chart.argb)
    }

    @Test
    fun theChartShowsTheHeadlinesFigure() {
        val reps = card(
            SetKind.BODYWEIGHT_REPS,
            set(1, day(2026, 11, 2), added(20.0, 10)),
            set(2, now, added(null, 14)),
        )
        assertArrayEquals(TrendArt.chart(listOf(10.0, 14.0)).argb, reps.chart.argb)
        assertEquals("10 reps in Nov", reps.since)
        assertEquals(listOf(40.0, 58.0), chartSteps(SetKind.WEIGHT_REPS, listOf(40.0, 58.0)))
    }

    /** Imported weights keep all their decimals. */
    @Test
    fun weightsThatReadTheSameAreOneRow() {
        val page = exerciseRecordsUiState(
            exercise(SetKind.WEIGHT_REPS),
            listOf(
                set(1, day(2026, 12, 1), kg(20.4117, 8)),
                set(2, day(2026, 12, 8), kg(20.41, 10)),
                set(3, day(2026, 12, 9), kg(20.4117, 10)),
                set(3, day(2026, 12, 9), kg(15.0, 12)),
            ),
            now, UTC,
        )
        assertEquals(
            listOf(RepsAtWeight("20.41 kg", "10 reps", "8 Dec 2026"), RepsAtWeight("15 kg", "12 reps", "9 Dec 2026")),
            page.repsAtWeights,
        )
    }

    @Test
    fun warmupsAloneMakeNoCard() =
        assertNull(recordCard(exercise(SetKind.WEIGHT_REPS), listOf(set(1, now, kg(20.0, 10), SetType.WARMUP)), now, UTC))

    @Test
    fun theLastTrainedExerciseComesFirst() {
        val cards = recordCards(
            listOf(
                exercise(SetKind.WEIGHT_REPS, "Old") to listOf(set(1, 100, kg(20.0, 10))),
                exercise(SetKind.WEIGHT_REPS, "New b") to listOf(set(2, 200, kg(20.0, 10))),
                exercise(SetKind.WEIGHT_REPS, "New a") to listOf(set(2, 200, kg(20.0, 10))),
            ),
            now, UTC,
        )
        assertEquals(listOf("New a", "New b", "Old"), cards.map { it.name })
    }

    @Test
    fun aGroupWithoutRecordsIsNotAnEmptyLog() {
        val cards = recordCards(listOf(exercise(SetKind.WEIGHT_REPS) to listOf(set(1, 100, kg(20.0, 10)))), now, UTC)
        val legs = recordsUiState(cards, MuscleGroup.LEGS)
        assertTrue(legs.cards.isEmpty() && !legs.nothingLogged)
        assertEquals(1, recordsUiState(cards, MuscleGroup.CHEST).cards.size)
        assertTrue(recordsUiState(emptyList(), null).nothingLogged)
    }

    @Test
    fun thePageHasEveryRecordWithItsDate() {
        val page = exerciseRecordsUiState(
            exercise(SetKind.WEIGHT_REPS),
            listOf(
                set(1, day(2026, 12, 1), kg(60.0, 5)),
                set(2, day(2026, 12, 8), kg(45.0, 10)),
                set(2, day(2026, 12, 8), kg(45.0, 9)),
            ),
            now, UTC,
        )
        assertEquals(
            listOf(
                Fact("Est. 1 rep max", "70 kg", null, "1 Dec 2026"),
                Fact("Heaviest", "60 kg × 5", null, "1 Dec 2026"),
                Fact("Best set", "60 kg × 5", null, "1 Dec 2026"),
                Fact("Best set volume", "450 kg", "45 kg × 10", "8 Dec 2026"),
                Fact("Best session volume", "855 kg", null, "8 Dec 2026"),
            ),
            page.facts,
        )
        assertEquals(
            listOf(RepsAtWeight("60 kg", "5 reps", "1 Dec 2026"), RepsAtWeight("45 kg", "10 reps", "8 Dec 2026")),
            page.repsAtWeights,
        )
    }

    @Test
    fun thePageOfAnExerciseWithoutSetsIsEmpty() =
        assertNull(exerciseRecordsUiState(exercise(SetKind.TIMED), emptyList(), now, UTC).card)
}
