package com.example.reel_reps.ui.workout

import com.example.reel_reps.core.game.CastResult
import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.Outcome
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.core.logging.SetPerf
import com.example.reel_reps.core.rest.RestPhase
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class WorkoutTextTest {
    private val weighted = SetPerf(SetKind.WEIGHT_REPS, 45.0, 10)
    private val bodyweight = SetPerf(SetKind.BODYWEIGHT_REPS, reps = 10)
    private val assisted = SetPerf(SetKind.ASSISTED, 25.0, 8)
    private val timed = SetPerf(SetKind.TIMED, durationSec = 40)

    @Test
    fun labelsOfTheRestClock() {
        assertEquals("Next rest", restLabel(null))
        assertEquals(listOf("Casting", "Rest", "Rest", "Rest over"), RestPhase.entries.map { restLabel(it) })
    }

    @Test
    fun onlyTheEndOfTheRestSaysThatAFishBites() {
        assertEquals("Next rest", restLabel(null, hooked = true))
        assertEquals(
            listOf("Casting", "Rest", "A bite!", "Rest over"),
            RestPhase.entries.map { restLabel(it, hooked = true) },
        )
    }

    @Test
    fun aStripKeepsItsMessageUntilItsCastLandsWithoutAFish() {
        fun text(landed: CastResult?) = stripTexts(Outcome.BEAT, landed, "Coast").first()
        assertEquals("Beat your best · cast into the Coast", text(null))
        assertEquals("Beat your best · cast into the Coast", text(CastResult.FISH))
        assertEquals("Nothing bit", text(CastResult.NO_BITE))
        assertEquals("The water is fished out", text(CastResult.FISHED_OUT))
        assertEquals("Logged", text(CastResult.NOT_CAST))
    }

    @Test
    fun previousOfEveryKind() {
        assertEquals("45 × 10", previousText(weighted))
        assertEquals("10", previousText(bodyweight))
        assertEquals("10", previousText(bodyweight.copy(weightKg = 0.0)))
        assertEquals("+5 × 10", previousText(bodyweight.copy(weightKg = 5.0)))
        assertEquals("25 × 8", previousText(assisted))
        assertEquals("40 s", previousText(timed))
        assertEquals("–", previousText(null))
    }

    @Test
    fun lastBestOfEveryKind() {
        fun text(perf: SetPerf) = lastBestText(LastBest(3, perf))
        assertEquals("3 × 10 @ 45 kg", text(weighted))
        assertEquals("3 × 10", text(bodyweight))
        assertEquals("3 × 10 @ +5 kg", text(bodyweight.copy(weightKg = 5.0)))
        assertEquals("3 × 8 @ 25 kg assist", text(assisted))
        assertEquals("3 × 40 s", text(timed))
    }

    @Test
    fun upNextCountsWorkingSetsAndNeedsNoHistory() {
        assertEquals("2 sets · last 3 × 10 @ 45 kg", upNextText(block(LastBest(3, weighted), "W", "1", "2")))
        assertEquals("1 set", upNextText(block(null, "1")))
    }

    @Test
    fun volumeIsWrittenTheSameInEveryLanguage() {
        val before = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMANY)
            assertEquals("0 kg", volumeText(0.0))
            assertEquals("1,930 kg", volumeText(1930.0))
            assertEquals("522.5 kg", volumeText(522.5))
            assertEquals("3:00", restText(180))
            assertEquals("1:05", restText(65))
        } finally {
            Locale.setDefault(before)
        }
    }

    @Test
    fun outcomesNameTheWater() {
        fun text(outcome: Outcome) = outcomeTexts(outcome, "Coast").first()
        assertEquals("New record! Big cast into the Coast", text(Outcome.RECORD))
        assertEquals("Beat your best · cast into the Coast", text(Outcome.BEAT))
        assertEquals("Matched your best · cast into the Coast", text(Outcome.MATCHED))
        assertEquals("Logged · cast into the Coast", text(Outcome.BELOW))
    }

    @Test
    fun oneUntickedSetIsNotSets() {
        assertEquals("1 set is not ticked and will be dropped.", untickedText(1))
        assertEquals("3 sets are not ticked and will be dropped.", untickedText(3))
    }

    @Test
    fun removingAnExerciseNamesTheLoggedSetsThatGoWithIt() {
        assertEquals("Remove Bench from this workout?", removeExerciseText("Bench", 0))
        assertEquals("Remove Bench and its logged set?", removeExerciseText("Bench", 1))
        assertEquals("Remove Bench and its 2 logged sets?", removeExerciseText("Bench", 2))
    }

    @Test
    fun anUpNextRowIsSpokenInFull() {
        assertEquals("Open Bench, 2 sets", openText(block(lastBest = null, "1", "2")))
    }

    private fun block(lastBest: LastBest?, vararg labels: String) = ExerciseBlock(
        workoutExerciseId = 1,
        exerciseId = "bench",
        name = "Bench",
        group = MuscleGroup.CHEST,
        kind = SetKind.WEIGHT_REPS,
        settingsNote = "",
        restSec = 180,
        note = "",
        sets = labels.map { SetRow(1, it, null, weighted, done = false, outcome = null, xp = 0) },
        lastBest = lastBest,
    )
}
