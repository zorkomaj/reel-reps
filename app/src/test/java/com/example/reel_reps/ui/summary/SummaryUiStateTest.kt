package com.example.reel_reps.ui.summary

import com.example.reel_reps.core.game.CastResult
import com.example.reel_reps.core.game.CastSource
import com.example.reel_reps.core.game.CastState
import com.example.reel_reps.core.game.Rarity
import com.example.reel_reps.core.game.Water
import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.Outcome
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.core.logging.SetType
import com.example.reel_reps.core.roster.RosterJson
import com.example.reel_reps.core.roster.Species
import com.example.reel_reps.data.db.ExerciseEntity
import com.example.reel_reps.data.db.FishCatchEntity
import com.example.reel_reps.data.db.GameCastEntity
import com.example.reel_reps.data.db.SetEntryEntity
import com.example.reel_reps.data.db.WorkoutEntity
import com.example.reel_reps.data.db.WorkoutExerciseEntity
import com.example.reel_reps.data.db.WorkoutExerciseWithSets
import com.example.reel_reps.data.db.WorkoutSummary
import com.example.reel_reps.data.db.WorkoutWithExercises
import com.example.reel_reps.data.game.RevealedFish
import com.example.reel_reps.data.game.WaterOverview
import java.io.File
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val WORKOUT = 7L
private const val DAY_MS = 86_400_000L

/** A Friday. */
private val TODAY = LocalDate.of(2026, 12, 25).toEpochDay()

class SummaryUiStateTest {
    private val bench = exercise(
        1, "Bench", SetKind.WEIGHT_REPS,
        set(10, 20.0, 12, type = SetType.WARMUP), set(11, 45.0, 11), set(12, 47.5, 8), set(13, 45.0, 10),
    )
    private val pullUps = exercise(2, "Pull-ups", SetKind.BODYWEIGHT_REPS, set(21, null, 9))
    private val stretch = exercise(3, "Rowing", SetKind.WEIGHT_REPS, set(31, 20.0, 10, type = SetType.WARMUP))
    private val workout = WorkoutWithExercises(
        WorkoutEntity(id = WORKOUT, title = "Push day", startedAtMs = 0),
        listOf(bench, pullUps, stretch),
    )

    private fun brought(
        casts: List<GameCastEntity>,
        catches: List<RevealedFish> = emptyList(),
        waters: List<WaterOverview> = emptyList(),
    ) = brought(workout, casts, catches, waters, TODAY)

    @Test
    fun figuresComeBeforeTheGame() {
        val summary = WorkoutSummary(WORKOUT, "Push day", 0, 48 * 60_000L, 1_325.0, 4, 3, "APP")
        val state = finishedUiState(summary, workout, brought = null, ZoneOffset.UTC)
        assertEquals("48m", state.figures.duration)
        assertEquals("1,325 kg", state.figures.volume)
        assertEquals("4", state.figures.sets)
        assertNull(state.brought)
    }

    /** The best by score, not the heaviest. Rowing had only a warm-up. */
    @Test
    fun liftedIsTheWorkingSetsAndTheBestOfThem() {
        assertEquals(
            listOf(LiftedRow(1, "Bench", "3 × 11 @ 45 kg"), LiftedRow(2, "Pull-ups", "1 × 9")),
            liftedRows(workout),
        )
    }

    @Test
    fun recordsAndBeatenSetsAreInTheOrderOfTheWorkout() {
        val brought = brought(
            listOf(
                cast(1, setId = 21, outcome = Outcome.BEAT),
                cast(2, setId = 11, outcome = Outcome.BEAT),
                cast(3, setId = 12, outcome = Outcome.RECORD),
                cast(4, setId = 13, outcome = Outcome.MATCHED),
            ),
        )
        assertEquals(listOf(BestRow(12, "Bench", "47.5 kg × 8")), brought.records)
        assertEquals(listOf(BestRow(11, "Bench", "45 kg × 11"), BestRow(21, "Pull-ups", "9 reps")), brought.beaten)
        assertEquals(1, brought.matched)
    }

    @Test
    fun aBestReadsAsInTheRecordsForEveryKind() {
        fun best(kind: SetKind, weightKg: Double?, reps: Int?, seconds: Int? = null): String {
            val set = set(41, weightKg, 0).copy(reps = reps, durationSec = seconds)
            val one = workout.copy(exercises = listOf(exercise(4, "Move", kind, set)))
            return brought(one, listOf(cast(1, setId = 41, outcome = Outcome.BEAT)), emptyList(), emptyList(), TODAY)
                .beaten.single().value
        }
        assertEquals("45 kg × 11", best(SetKind.WEIGHT_REPS, 45.0, 11))
        assertEquals("25 kg × 8", best(SetKind.ASSISTED, 25.0, 8))
        assertEquals("1 rep", best(SetKind.BODYWEIGHT_REPS, null, 1))
        assertEquals("+5 kg × 10", best(SetKind.BODYWEIGHT_REPS, 5.0, 10))
        assertEquals("40 s", best(SetKind.TIMED, null, null, seconds = 40))
    }

    @Test
    fun withdrawnCastsAndThoseOfOtherWorkoutsAreNotOfThisOne() {
        val brought = brought(
            listOf(
                cast(1, setId = 11, outcome = Outcome.RECORD, state = CastState.WITHDRAWN),
                cast(2, setId = 99, outcome = Outcome.RECORD, workoutId = 6),
            ),
        )
        assertFalse(brought.hasCasts)
        assertEquals(emptyList<BestRow>(), brought.records)
        assertNull(brought.catchNote)
    }

    /** What it is belongs to its reveal. */
    @Test
    fun aCatchIsShownOnceItsRevealWasClosed() {
        val casts = listOf(cast(1, result = CastResult.FISH), cast(2, result = CastResult.FISH))
        val waiting = brought(casts, listOf(fish(1, seen = false), fish(2, seen = false)))
        assertEquals(emptyList<CatchRow>(), waiting.catches)
        assertEquals("Something is still on the line", waiting.catchNote)

        val half = brought(casts, listOf(fish(1), fish(2, seen = false)))
        assertEquals(listOf(1L), half.catches.map { it.catchId })
        assertEquals("1 more still on the line", half.catchNote)

        val all = brought(casts, listOf(fish(1), fish(2, bestBeforeMm = 350, shiny = true)))
        assertEquals(listOf(true, false), all.catches.map { it.isNew })
        assertEquals(listOf(false, true), all.catches.map { it.shiny })
        assertEquals("31 cm", all.catches.first().length)
        assertNull(all.catchNote)
    }

    @Test
    fun withoutACatchItSaysWhy() {
        fun note(vararg casts: GameCastEntity) = catchNote(casts.toList(), shown = 0, unseen = 0)
        val miss = cast(1)
        val fishedOut = cast(2, result = CastResult.FISHED_OUT)
        assertNull(note())
        assertEquals("1 cast, and nothing bit this time", note(miss, fishedOut))
        assertEquals("2 casts, and nothing bit this time", note(miss, miss, cast(3, result = CastResult.NOT_CAST)))
        assertEquals("The water is fished out for today", note(fishedOut))
        assertEquals("Something is still on the line", note(cast(1, state = CastState.WAITING)))
        assertEquals("The journal does not know this animal", note(cast(1, result = CastResult.FISH)))
    }

    /** The third working set of the week makes it count. */
    @Test
    fun aWeekGrowsInTheWorkoutWithItsThirdSet() {
        val waters = listOf(overview(Water.LAKE, 2), overview(Water.COAST, 5))
        fun weeks(vararg casts: GameCastEntity) = weeksRows(casts.toList(), WORKOUT, waters, TODAY)
        val coast = WeeksRow(Water.COAST, 5)

        assertEquals(emptyList<WeeksRow>(), weeks(cast(1), cast(2)))
        assertEquals(listOf(coast), weeks(cast(1), cast(2), cast(3), cast(4)))
        assertEquals(listOf(coast), weeks(cast(3), cast(1, workoutId = 6), cast(2, workoutId = 6)))
        // It had counted before.
        assertEquals(
            emptyList<WeeksRow>(),
            weeks(cast(1, workoutId = 6), cast(2, workoutId = 6), cast(3, workoutId = 6), cast(4)),
        )
        // Neither last week's sets nor withdrawn ones nor those of another water help.
        val monday = TODAY - 4
        assertEquals(emptyList<WeeksRow>(), weeks(cast(1, day = monday - 1), cast(2), cast(3)))
        assertEquals(listOf(coast), weeks(cast(1, day = monday), cast(2), cast(3)))
        assertEquals(emptyList<WeeksRow>(), weeks(cast(1, state = CastState.WITHDRAWN), cast(2), cast(3)))
        assertEquals(emptyList<WeeksRow>(), weeks(cast(1, water = Water.LAKE), cast(2), cast(3)))
    }

    @Test
    fun aWaterWithoutWeeksIsLeftOut() {
        val casts = listOf(cast(1), cast(2), cast(3))
        assertEquals(emptyList<WeeksRow>(), weeksRows(casts, WORKOUT, listOf(overview(Water.COAST, 0)), TODAY))
    }

    @Test
    fun theWorkoutIsAlwaysAroundItself() {
        fun finished(id: Long, day: Int) = WorkoutSummary(id, "", day * DAY_MS, day * DAY_MS, 0.0, 1, 1, "APP")
        val all = listOf(finished(1, 0), finished(2, 5), finished(WORKOUT, 12), finished(3, 30))
        assertEquals(setOf(2L, WORKOUT), all.around(WORKOUT))
        assertEquals(setOf(WORKOUT), emptyList<WorkoutSummary>().around(WORKOUT))
        assertTrue(WORKOUT in all.dropLast(2).around(WORKOUT))
    }

    @Test
    fun counts() {
        assertEquals("Nothing beaten this time", matchedText(0))
        assertEquals("1 set matched your best", matchedText(1))
        assertEquals("5 sets matched your best", matchedText(5))
        assertEquals("1 week", weeksText(1))
        assertEquals("3 weeks", weeksText(3))
    }

    private fun exercise(id: Long, name: String, kind: SetKind, vararg sets: SetEntryEntity) = WorkoutExerciseWithSets(
        WorkoutExerciseEntity(id = id, workoutId = WORKOUT, exerciseId = name, position = id.toInt()),
        ExerciseEntity(id = name, name = name, grp = MuscleGroup.CHEST, equipment = null, kind = kind),
        sets.toList(),
    )

    private fun set(id: Long, weightKg: Double?, reps: Int, type: SetType = SetType.NORMAL) =
        SetEntryEntity(id = id, workoutExerciseId = 0, position = 0, type = type, weightKg = weightKg, reps = reps, doneAtMs = 1)

    private fun cast(
        serial: Long,
        setId: Long? = null,
        outcome: Outcome = Outcome.BELOW,
        state: CastState = CastState.LANDED,
        result: CastResult = CastResult.NO_BITE,
        workoutId: Long = WORKOUT,
        water: Water = Water.COAST,
        day: Long = TODAY,
    ) = GameCastEntity(
        serial = serial, source = CastSource.SET, water = water, setId = setId, workoutId = workoutId, exerciseId = null,
        epochDay = day, atMs = 0, outcome = outcome, xp = 10, state = state, result = result, baited = false,
        landedWater = null, speciesId = null, sizeRoll = null, shiny = false,
    )

    private fun overview(water: Water, weeks: Int) =
        WaterOverview(water, skill = 1, progress = 0f, weeksKeptUp = weeks, caught = 0, total = 80, open = true)

    private fun fish(id: Long, seen: Boolean = true, bestBeforeMm: Int? = null, shiny: Boolean = false) = RevealedFish(
        FishCatchEntity(
            id = id, castId = id, speciesId = species.id, water = species.water, source = CastSource.SET, exerciseId = null,
            lengthMm = 310, shiny = shiny, trophy = false, fullRest = false, atMs = 0, epochDay = TODAY,
            bestBeforeMm = bestBeforeMm, seen = seen,
        ),
        species,
        caughtOn = "Bench",
    )

    private val species: Species by lazy {
        RosterJson.decode(File("src/main/assets/roster/coast.json").readText()).first { it.rarity == Rarity.COMMON }
    }
}
