package com.example.reel_reps.ui.workout

import com.example.reel_reps.core.game.CastResult
import com.example.reel_reps.core.game.CastSource
import com.example.reel_reps.core.game.CastState
import com.example.reel_reps.core.game.Water
import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.LoggedSet
import com.example.reel_reps.core.logging.Outcome
import com.example.reel_reps.core.logging.Session
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.core.logging.SetPerf
import com.example.reel_reps.core.logging.SetType
import com.example.reel_reps.data.db.ExerciseEntity
import com.example.reel_reps.data.db.GameCastEntity
import com.example.reel_reps.data.db.SetEntryEntity
import com.example.reel_reps.data.db.WorkoutEntity
import com.example.reel_reps.data.db.WorkoutExerciseEntity
import com.example.reel_reps.data.db.WorkoutExerciseWithSets
import com.example.reel_reps.data.db.WorkoutWithExercises
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private const val DAY_MS = 86_400_000L
private const val START = 1_000 * DAY_MS

class WorkoutUiStateTest {
    private var nextId = 1L

    @Test
    fun currentIndexIsTheFirstExerciseWithAnUntickedSet() {
        val done = exercise("a", set(done = true))
        val open = exercise("b", set(done = true), set(done = false))
        assertEquals(1, state(done, open, exercise("c", set(done = false))).currentIndex)
        assertEquals(0, state(open, done).currentIndex)
    }

    @Test
    fun currentIndexIsTheLastExerciseWhenEverythingIsTicked() {
        assertEquals(1, state(exercise("a", set(done = true)), exercise("b", set(done = true))).currentIndex)
    }

    @Test
    fun currentIndexIsZeroWithoutExercises() = assertEquals(0, state().currentIndex)

    @Test
    fun onlyDoneNormalWeightedSetsMakeVolume() {
        val state = state(
            exercise("bench", set(true, 20.0, 10, SetType.WARMUP), set(true, 60.0, 5), set(false, 60.0, 5)),
            exercise("dips", set(true, 10.0, 8), kind = SetKind.BODYWEIGHT_REPS),
            exercise("pull-up", set(true, 20.0, 6), kind = SetKind.ASSISTED),
        )
        assertEquals(300.0, state.volumeKg, 0.0)
        assertEquals(3, state.doneSets)
        assertEquals(4, state.totalSets)
        assertEquals(45, state.xp) // three first-ever sets
    }

    @Test
    fun warmupsShowTheLastWarmupAndEarnNothing() {
        val history = session(
            1, START - DAY_MS,
            LoggedSet(SetType.WARMUP, kg(20.0, 12)), LoggedSet(SetType.NORMAL, kg(60.0, 5)),
        )
        val rows = state(
            exercise("bench", set(true, 20.0, 12, SetType.WARMUP), set(true, 60.0, 5)),
            history = mapOf("bench" to listOf(history)),
        ).exercises.single().sets

        assertEquals(listOf("W", "1"), rows.map { it.label })
        assertEquals(listOf(kg(20.0, 12), kg(60.0, 5)), rows.map { it.previous })
        assertEquals(listOf(null, Outcome.MATCHED), rows.map { it.outcome })
        assertEquals(listOf(0, 15), rows.map { it.xp })
    }

    /** The 42 days are counted from the start of the workout, whatever time a set is ticked. */
    @Test
    fun previousIsRelativeToTheStart() {
        val inside = mapOf("bench" to listOf(normalSession(1, START - 42 * DAY_MS, 60.0, 5)))
        val outside = mapOf("bench" to listOf(normalSession(1, START - 42 * DAY_MS - 1, 60.0, 5)))
        val bench = exercise("bench", set(true, 60.0, 5, doneAtMs = START + DAY_MS))
        assertEquals(kg(60.0, 5), state(bench, history = inside).exercises.single().sets.single().previous)
        assertNull(state(bench, history = outside).exercises.single().sets.single().previous)
    }

    /** Too old to be the previous value, but still part of the all-time best and the session count. */
    @Test
    fun oldSessionsStillCountForRecords() {
        val old = listOf(
            normalSession(1, START - 200 * DAY_MS, 60.0, 5),
            normalSession(2, START - 100 * DAY_MS, 80.0, 5),
        )
        fun outcome(weightKg: Double) = state(exercise("bench", set(true, weightKg, 5)), history = mapOf("bench" to old))
            .exercises.single().sets.single().outcome
        assertEquals(Outcome.RECORD, outcome(81.0))
        assertEquals(Outcome.MATCHED, outcome(80.0))
    }

    /** A session with only a warm-up is no session of the exercise. */
    @Test
    fun warmupOnlySessionsDoNotCountTowardsARecord() {
        val history = listOf(
            normalSession(1, START - 3 * DAY_MS, 60.0, 5),
            session(2, START - 2 * DAY_MS, LoggedSet(SetType.WARMUP, kg(100.0, 5))),
        )
        val set = state(exercise("bench", set(true, 70.0, 5)), history = mapOf("bench" to history))
            .exercises.single().sets.single()
        assertEquals(Outcome.BEAT, set.outcome)
    }

    @Test
    fun askedSetIsDroppedWhenItIsGone() {
        val bench = exercise("bench", set(false))
        val id = bench.sets.single().id
        assertEquals(id, state(bench, asked = id).askValueSetId)
        assertNull(state(bench, asked = id + 1_000).askValueSetId)
    }

    /** Set 1 was best in the older session, set 2 in the newer one; the warm-up and the empty history count for nothing. */
    @Test
    fun lastBestCountsSetsWithAPreviousValueAndKeepsTheBest() {
        val history = listOf(
            session(2, START - DAY_MS, LoggedSet(SetType.NORMAL, kg(40.0, 10)), LoggedSet(SetType.NORMAL, kg(47.5, 8))),
            session(1, START - 2 * DAY_MS, LoggedSet(SetType.WARMUP, kg(100.0, 10)), LoggedSet(SetType.NORMAL, kg(45.0, 10))),
        )
        val blocks = state(
            exercise("bench", set(false, type = SetType.WARMUP), set(true), set(false)),
            exercise("new", set(false)),
            history = mapOf("bench" to history),
        ).exercises
        assertEquals(listOf(kg(45.0, 10), kg(47.5, 8)), blocks[0].sets.drop(1).map { it.previous })
        assertEquals(LastBest(sets = 2, best = kg(47.5, 8)), blocks[0].lastBest)
        assertNull(blocks[1].lastBest)
    }

    /** With the same history, the sets of a workout in progress would be records. */
    @Test
    fun aFinishedWorkoutHasNoOutcomes() {
        val history = List(2) { normalSession(it + 1L, START - (it + 1) * DAY_MS, 40.0, 5) }
        val state = finished(exercise("bench", set(true), set(true)), history)
        assertEquals(listOf(null to 0, null to 0), state.exercises.single().sets.map { it.outcome to it.xp })
        assertEquals(0, state.xp)
        assertEquals(500.0, state.volumeKg, 0.0)
        assertEquals(2, state.doneSets)
        assertEquals(List(2) { kg(40.0, 5) }, state.exercises.single().sets.map { it.previous })
    }

    /** What was lifted later was not the previous value then. */
    @Test
    fun previousOfAFinishedWorkoutIsFromBeforeIt() {
        val history = listOf(
            normalSession(3, START + 7 * DAY_MS, 90.0, 5),
            normalSession(1, START - DAY_MS, 40.0, 5),
        )
        val block = finished(exercise("bench", set(true)), history).exercises.single()
        assertEquals(kg(40.0, 5), block.sets.single().previous)
        assertEquals(LastBest(sets = 1, best = kg(40.0, 5)), block.lastBest)
    }

    /** An edit after the tick changes the numbers, not what the cast was made with. */
    @Test
    fun aCastKeepsTheOutcomeAndXpOfItsTick() {
        val history = mapOf("bench" to listOf(normalSession(1, START - DAY_MS, 60.0, 5)))
        val bench = exercise("bench", set(true, 40.0, 5), set(true, 40.0, 5))
        val cast = cast(bench.sets[0].id, outcome = Outcome.BEAT, xp = 20)
        val state = state(bench, history = history, casts = listOf(cast))
        assertEquals(listOf(Outcome.BEAT to 20, Outcome.BELOW to 10), state.exercises.single().sets.map { it.outcome to it.xp })
        assertEquals(30, state.xp)
    }

    @Test
    fun whatCameOfACastShowsOnlyOnceItHasLanded() {
        val bench = exercise("bench", set(true), set(true), set(true))
        val (first, second, third) = bench.sets.map { it.id }
        val state = state(
            bench,
            casts = listOf(
                cast(first, CastState.LANDED, CastResult.NO_BITE),
                cast(second, CastState.WAITING, CastResult.FISH),
                cast(third, CastState.WAITING, CastResult.NO_BITE),
            ),
        )
        assertEquals(listOf(CastResult.NO_BITE, null, null), state.exercises.single().sets.map { it.landed })
        assertEquals(setOf(second), state.hookedSetIds)
    }

    @Test
    fun aLandedOrWithdrawnFishIsNotOnTheLine() {
        val bench = exercise("bench", set(true), set(false))
        val casts = listOf(
            cast(bench.sets[0].id, CastState.LANDED, CastResult.FISH),
            cast(bench.sets[1].id, CastState.WITHDRAWN, CastResult.FISH),
        )
        assertEquals(emptySet<Long>(), state(bench, casts = casts).hookedSetIds)
    }

    /** Landed XP is earned for good; a cast that was taken back earns nothing. */
    @Test
    fun landedXpOutlivesItsSet() {
        val bench = exercise("bench", set(false), set(false), set(true, type = SetType.WARMUP))
        val state = state(
            bench,
            casts = listOf(
                cast(bench.sets[0].id, CastState.LANDED, xp = 20),
                cast(bench.sets[1].id, CastState.WITHDRAWN, xp = 35),
                cast(bench.sets[2].id, CastState.LANDED, xp = 15),
                cast(setId = null, CastState.LANDED, xp = 10),
                cast(setId = null, CastState.WITHDRAWN, xp = 35),
                cast(setId = null, CastState.LANDED, xp = 35).copy(workoutId = 98),
            ),
        )
        assertEquals(45, state.xp)
        assertEquals(listOf(0, 0, 0), state.exercises.single().sets.map { it.xp })
        assertEquals(listOf(null, null, null), state.exercises.single().sets.map { it.outcome })
    }

    private fun cast(
        setId: Long?,
        state: CastState = CastState.WAITING,
        result: CastResult = CastResult.NO_BITE,
        outcome: Outcome = Outcome.MATCHED,
        xp: Int = 15,
    ) = GameCastEntity(
        serial = nextId++,
        source = CastSource.SET,
        water = Water.COAST,
        setId = setId,
        workoutId = 99,
        exerciseId = "bench",
        epochDay = 1_000,
        atMs = START + 1,
        outcome = outcome,
        xp = xp,
        state = state,
        result = result,
        baited = false,
        landedWater = null,
        speciesId = null,
        sizeRoll = null,
        shiny = false,
    )

    private fun finished(exercise: WorkoutExerciseWithSets, history: List<Session>) = finishedWorkoutUiState(
        WorkoutWithExercises(WorkoutEntity(id = 99, title = "Push", startedAtMs = START), listOf(exercise)),
        mapOf(exercise.exercise.id to history),
        askValueSetId = null,
    )

    private fun state(
        vararg exercises: WorkoutExerciseWithSets,
        history: Map<String, List<Session>> = emptyMap(),
        asked: Long? = null,
        casts: List<GameCastEntity> = emptyList(),
    ) = workoutUiState(
        WorkoutWithExercises(WorkoutEntity(id = 99, title = "Push", startedAtMs = START), exercises.toList()),
        history,
        asked,
        casts,
    )

    private fun exercise(id: String, vararg sets: SetEntryEntity, kind: SetKind = SetKind.WEIGHT_REPS) =
        WorkoutExerciseWithSets(
            WorkoutExerciseEntity(id = nextId++, workoutId = 99, exerciseId = id, position = 0),
            ExerciseEntity(id, id, MuscleGroup.CHEST, equipment = null, kind = kind),
            sets.toList(),
        )

    private fun set(
        done: Boolean,
        weightKg: Double? = 50.0,
        reps: Int? = 5,
        type: SetType = SetType.NORMAL,
        doneAtMs: Long = START + 1,
    ) = SetEntryEntity(
        id = nextId++,
        workoutExerciseId = 0,
        position = 0,
        type = type,
        weightKg = weightKg,
        reps = reps,
        doneAtMs = doneAtMs.takeIf { done },
    )

    private fun kg(weightKg: Double, reps: Int) = SetPerf(SetKind.WEIGHT_REPS, weightKg, reps)

    private fun session(workoutId: Long, endedAtMs: Long, vararg sets: LoggedSet) =
        Session(workoutId, endedAtMs, sets.toList())

    private fun normalSession(workoutId: Long, endedAtMs: Long, weightKg: Double, reps: Int) =
        session(workoutId, endedAtMs, LoggedSet(SetType.NORMAL, kg(weightKg, reps)))
}
