package com.example.reel_reps.ui.workout

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.reel_reps.core.game.CastResult
import com.example.reel_reps.core.game.CastSource
import com.example.reel_reps.core.game.CastState
import com.example.reel_reps.core.game.Water
import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.Outcome
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.core.logging.SetPerf
import com.example.reel_reps.core.logging.SetType
import com.example.reel_reps.data.DAY_MS
import com.example.reel_reps.data.ExerciseRepository
import com.example.reel_reps.data.NOW
import com.example.reel_reps.data.RoutineRepository
import com.example.reel_reps.data.WorkoutRepository
import com.example.reel_reps.data.WriteQueue
import com.example.reel_reps.data.db.AppDatabase
import com.example.reel_reps.data.db.GameCastEntity
import com.example.reel_reps.data.db.WorkoutStatus
import com.example.reel_reps.data.inMemoryDatabase
import com.example.reel_reps.data.logExercise
import com.example.reel_reps.data.logSession
import com.example.reel_reps.data.setsOf
import com.example.reel_reps.data.targetContext
import com.example.reel_reps.data.testContainer
import com.example.reel_reps.rest.FakeRestAlarms
import com.example.reel_reps.rest.FakeRestNotifier
import com.example.reel_reps.rest.RestTimer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WorkoutViewModelTest {
    private lateinit var db: AppDatabase
    private lateinit var workouts: WorkoutRepository
    private lateinit var routines: RoutineRepository
    private lateinit var exercises: ExerciseRepository
    private lateinit var writeScope: CoroutineScope
    private lateinit var writes: WriteQueue
    private lateinit var restTimer: RestTimer
    private val alarms = FakeRestAlarms()
    private val notifier = FakeRestNotifier()
    private val casts = FakeCasts()
    private val stores = mutableListOf<ViewModelStore>()
    private val viewModelJobs = mutableListOf<Job>()

    @Volatile
    private var now = NOW

    @Before
    fun setUp() {
        db = inMemoryDatabase()
        workouts = WorkoutRepository(db)
        routines = RoutineRepository(db)
        exercises = ExerciseRepository(db)
        writeScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        writes = WriteQueue(writeScope)
        restTimer = RestTimer(db, writes, alarms, notifier) { now }
    }

    @After
    fun tearDown() {
        stores.forEach { it.clear() }
        // A query still running when the database closes would crash the test process.
        runBlocking {
            viewModelJobs.joinAll()
            writeScope.coroutineContext.job.cancelAndJoin()
        }
        db.close()
    }

    @Test
    fun stateIsNullWithNoWorkout() = runTest {
        val viewModel = viewModel()
        viewModel.ready.await { it }
        assertNull(viewModel.state.value)
    }

    @Test
    fun readyComesWithTheWorkoutAlreadyInTheState() = runTest {
        val id = workouts.start(null, "Today", NOW)
        val viewModel = viewModel()
        viewModel.ready.await { it }
        assertEquals(id, viewModel.state.value?.workoutId)
    }

    @Test
    fun startFromRoutineShowsPrefilledRows() = runTest {
        val bench = exercise("Bench")
        val plank = exercise("Plank", SetKind.TIMED)
        exercises.setSettingsNote(bench, "Seat 4")
        workouts.logSession(bench, NOW - DAY_MS, 45.0 to 10, 45.0 to 9)
        val routineId = routines.create("Push")
        routines.setExercises(routineId, listOf(bench to 2, plank to 1))
        val viewModel = viewModel()

        viewModel.start(routineId, "Push")

        val state = viewModel.awaitWorkout()
        assertEquals("Push", state.title)
        assertEquals(NOW, state.startedAtMs)
        assertEquals(listOf(0, 3, 0, 0), listOf(state.doneSets, state.totalSets, state.xp, state.currentIndex))
        val (first, second) = state.exercises
        assertEquals(listOf(bench, "Bench", "Seat 4"), listOf(first.exerciseId, first.name, first.settingsNote))
        assertEquals(MuscleGroup.CHEST, first.group)
        assertEquals(180, first.restSec)
        assertEquals(listOf(kg(45.0, 10), kg(45.0, 9)), first.sets.map { it.perf })
        assertEquals(listOf(kg(45.0, 10), kg(45.0, 9)), first.sets.map { it.previous })
        assertTrue(first.sets.none { it.done || it.outcome != null || it.xp != 0 })
        assertEquals(SetKind.TIMED, second.kind)
        assertEquals(listOf(SetPerf(SetKind.TIMED)), second.sets.map { it.perf })
        assertNull(second.sets.single().previous)
    }

    @Test
    fun startWhileInProgressIsANoOp() = runTest {
        val viewModel = viewModel()
        viewModel.start(null, "First")
        val id = viewModel.awaitWorkout().workoutId

        viewModel.start(null, "Second")
        viewModel.addExercise(exercise("Bench")) // writes run in order, so the second start is over

        val state = viewModel.await { it.exercises.isNotEmpty() }
        assertEquals(id to "First", state.workoutId to state.title)
    }

    @Test
    fun warmupRowIsLabelledWAndNormalRowsNumberFromOne() = runTest {
        val viewModel = startedWith(exercise("Bench"))
        val rows = viewModel.awaitWorkout().rows()
        assertEquals(listOf("1", "2", "3"), rows.map { it.label })

        viewModel.toggleWarmup(rows[0].id)
        val state = viewModel.await { it.rows()[0].label == "W" }
        assertEquals(listOf("W", "1", "2"), state.rows().map { it.label })
        assertEquals(2, state.totalSets)

        viewModel.toggleWarmup(rows[0].id)
        viewModel.await { state -> state.rows().map { it.label } == listOf("1", "2", "3") }
    }

    @Test
    fun tickMarksDoneAndComputesOutcomeAndXp() = runTest {
        val bench = exercise("Bench")
        workouts.logSession(bench, NOW - DAY_MS, 45.0 to 10)
        val viewModel = startedWith(bench)
        val set = viewModel.awaitWorkout().rows().single()
        now = NOW + 77

        // Straight after each other: the tick must see the edit.
        viewModel.edit(set.id, 45.0, 11, null)
        viewModel.tick(set.id)

        val state = viewModel.await { it.doneSets == 1 }
        val ticked = state.rows().single()
        assertEquals(kg(45.0, 11), ticked.perf)
        assertTrue(ticked.done)
        assertEquals(Outcome.BEAT, ticked.outcome)
        assertEquals(20, ticked.xp)
        assertEquals(20, state.xp)
        assertEquals(NOW + 77, storedSet(set.id)!!.doneAtMs)
    }

    /** A second tap that arrives late must not move the time of the set. */
    @Test
    fun tickingADoneSetKeepsItsTime() = runTest {
        val viewModel = startedWith(exercise("Bench"))
        val rows = viewModel.awaitWorkout().rows()
        viewModel.edit(rows[0].id, 45.0, 10, null)
        now = NOW + 1
        viewModel.tick(rows[0].id)
        now = NOW + 2
        viewModel.tick(rows[0].id)
        viewModel.removeSet(rows[2].id)

        viewModel.await { it.totalSets == 2 }
        assertEquals(NOW + 1, storedSet(rows[0].id)!!.doneAtMs)
    }

    @Test
    fun firstEverExerciseTicksAsMatched() = runTest {
        val viewModel = startedWith(exercise("Bench"))
        val set = viewModel.awaitWorkout().rows().first()
        assertNull(set.previous)

        viewModel.edit(set.id, 45.0, 10, null)
        viewModel.tick(set.id)

        val ticked = viewModel.await { it.doneSets == 1 }.rows().first()
        assertEquals(Outcome.MATCHED to 15, ticked.outcome to ticked.xp)
    }

    @Test
    fun fourthSetGetsAPreviousFromTheThird() = runTest {
        val bench = exercise("Bench")
        workouts.logSession(bench, NOW - DAY_MS, 60.0 to 5, 55.0 to 5, 50.0 to 5)
        val viewModel = startedWith(bench)
        val state = viewModel.awaitWorkout()

        viewModel.addSet(state.exercises.single().workoutExerciseId)

        val fourth = viewModel.await { it.totalSets == 4 }.rows().last()
        assertEquals("4", fourth.label)
        assertEquals(kg(50.0, 5), fourth.previous)
        viewModel.tick(fourth.id)
        assertEquals(Outcome.MATCHED, viewModel.await { it.doneSets == 1 }.rows().last().outcome)
    }

    @Test
    fun recordOnlyFromThirdSession() = runTest {
        val bench = exercise("Bench")
        workouts.logSession(bench, NOW - 3 * DAY_MS, 45.0 to 10)
        val viewModel = startedWith(bench)
        val state = viewModel.awaitWorkout()
        val first = state.rows().single()
        viewModel.edit(first.id, 60.0, 10, null)
        viewModel.tick(first.id)
        assertEquals(Outcome.BEAT, viewModel.await { it.doneSets == 1 }.rows().single().outcome)
        now = NOW + 1
        assertEquals(FinishResult.Finished(1, state.workoutId), viewModel.finish())
        viewModel.state.await { it == null }

        now = NOW + DAY_MS
        viewModel.start(null, "Third")
        viewModel.addExercise(bench)
        val third = viewModel.await { it.exercises.isNotEmpty() }.rows().single()
        viewModel.edit(third.id, 65.0, 10, null)
        viewModel.tick(third.id)
        val ticked = viewModel.await { it.doneSets == 1 }.rows().single()
        assertEquals(Outcome.RECORD to 35, ticked.outcome to ticked.xp)
    }

    @Test
    fun untickRemovesOutcome() = runTest {
        val viewModel = startedWith(exercise("Bench"))
        val set = viewModel.awaitWorkout().rows().first()
        viewModel.edit(set.id, 45.0, 10, null)
        viewModel.tick(set.id)
        viewModel.await { it.doneSets == 1 }

        viewModel.untick(set.id)

        val state = viewModel.await { it.doneSets == 0 }
        val row = state.rows().first()
        assertEquals(listOf(false, null, 0), listOf(row.done, row.outcome, row.xp))
        assertEquals(kg(45.0, 10), row.perf)
        assertEquals(0, state.xp)
    }

    @Test
    fun tickingAnEmptyWeightedSetIsRefused() = runTest {
        val viewModel = startedWith(exercise("Bench"))
        val rows = viewModel.awaitWorkout().rows()

        viewModel.tick(rows[0].id)
        val refused = viewModel.await { it.askValueSetId != null }
        assertEquals(rows[0].id, refused.askValueSetId)
        assertEquals(0, refused.doneSets)
        assertNull(storedSet(rows[0].id)!!.doneAtMs)

        // Another set's edit does not answer the question, this set's does.
        viewModel.edit(rows[1].id, 40.0, 5, null)
        assertEquals(rows[0].id, viewModel.await { it.rows()[1].perf.reps == 5 }.askValueSetId)
        viewModel.edit(rows[0].id, 45.0, 10, null)
        viewModel.await { it.askValueSetId == null }

        viewModel.tick(rows[0].id)
        assertNull(viewModel.await { it.doneSets == 1 }.askValueSetId)
    }

    @Test
    fun editingADoneSetToAnEmptyValueIsRefused() = runTest {
        val viewModel = startedWith(exercise("Bench"))
        val set = viewModel.awaitWorkout().rows().first()
        viewModel.edit(set.id, 45.0, 10, null)
        viewModel.tick(set.id)
        val logged = viewModel.await { it.doneSets == 1 }
        val stored = storedSet(set.id)

        for ((weightKg, reps) in listOf(null to 10, 45.0 to null, 45.0 to 0, -1.0 to 10)) {
            viewModel.edit(set.id, weightKg, reps, null)
            val refused = viewModel.await { it.askValueSetId != null }
            assertEquals(logged.copy(askValueSetId = set.id), refused)
            assertEquals(stored, storedSet(set.id))

            viewModel.edit(set.id, 45.0, 10, null) // an accepted edit answers the question
            assertEquals(logged, viewModel.await { it.askValueSetId == null })
        }
    }

    @Test
    fun editingADoneSetToAValidValueUpdatesItsOutcome() = runTest {
        val bench = exercise("Bench")
        workouts.logSession(bench, NOW - DAY_MS, 45.0 to 10)
        val viewModel = startedWith(bench)
        val set = viewModel.awaitWorkout().rows().single()
        viewModel.tick(set.id)
        assertEquals(Outcome.MATCHED, viewModel.await { it.doneSets == 1 }.rows().single().outcome)
        val doneAtMs = storedSet(set.id)!!.doneAtMs
        now = NOW + 60_000

        viewModel.edit(set.id, 45.0, 12, null)

        val state = viewModel.await { it.rows().single().perf == kg(45.0, 12) }
        assertEquals(Outcome.BEAT to 20, state.rows().single().let { it.outcome to it.xp })
        assertEquals(1, state.doneSets)
        assertEquals(540.0, state.volumeKg, 0.0)
        assertNull(state.askValueSetId)
        assertEquals(doneAtMs, storedSet(set.id)!!.doneAtMs)
    }

    @Test
    fun bodyweightSetTicksWithoutAddedWeight() = runTest {
        val viewModel = startedWith(exercise("Push-up", SetKind.BODYWEIGHT_REPS))
        val set = viewModel.awaitWorkout().rows().first()
        viewModel.edit(set.id, null, 12, null)
        viewModel.tick(set.id)
        val state = viewModel.await { it.doneSets == 1 }
        assertEquals(0.0, state.volumeKg, 0.0)
        assertNull(state.askValueSetId)
    }

    @Test
    fun writesToRowsThatAreGoneChangeNothing() = runTest {
        val bench = exercise("Bench")
        val viewModel = startedWith(bench)
        val before = viewModel.awaitWorkout()

        viewModel.tick(999)
        viewModel.untick(999)
        viewModel.edit(999, 45.0, 10, null)
        viewModel.toggleWarmup(999)
        viewModel.addSet(999)
        viewModel.swap(999, bench)
        viewModel.addExercise("missing") // rejected by the database; later writes must still run
        viewModel.setNote(before.exercises.single().workoutExerciseId, "last")

        val after = viewModel.await { it.exercises.first().note == "last" }
        assertEquals(before.copy(exercises = before.exercises.map { it.copy(note = "last") }), after)
    }

    @Test
    fun volumeAndCountsFollowTicks() = runTest {
        val viewModel = startedWith(exercise("Bench"))
        val rows = viewModel.awaitWorkout().rows()
        assertEquals(0 to 3, viewModel.awaitWorkout().let { it.doneSets to it.totalSets })
        rows.forEach { viewModel.edit(it.id, 50.0, 10, null) }

        viewModel.tick(rows[0].id)
        assertEquals(500.0, viewModel.await { it.doneSets == 1 }.volumeKg, 0.0)
        viewModel.tick(rows[1].id)
        assertEquals(1_000.0, viewModel.await { it.doneSets == 2 }.volumeKg, 0.0)
        // A ticked set that becomes a warm-up counts no more.
        viewModel.toggleWarmup(rows[0].id)
        val warmedUp = viewModel.await { it.totalSets == 2 }
        assertEquals(1, warmedUp.doneSets)
        assertEquals(500.0, warmedUp.volumeKg, 0.0)
        viewModel.untick(rows[1].id)
        assertEquals(0.0, viewModel.await { it.doneSets == 0 }.volumeKg, 0.0)
    }

    @Test
    fun stateSurvivesANewViewModel() = runTest {
        val bench = exercise("Bench")
        workouts.logSession(bench, NOW - DAY_MS, 45.0 to 10, 45.0 to 10)
        val first = startedWith(bench)
        val rows = first.awaitWorkout().rows()
        first.edit(rows[0].id, 47.5, 10, null)
        first.tick(rows[0].id)
        val before = first.await { it.doneSets == 1 }

        now = NOW + 50 * DAY_MS // even much later nothing is recomputed differently
        assertEquals(before, viewModel().awaitWorkout())
    }

    @Test
    fun aTickSurvivesTheViewModelBeingCleared() = runTest {
        val store = ViewModelStore()
        val viewModel = viewModel(store)
        val bench = exercise("Bench")
        val entryId = workouts.addExercise(workouts.start(null, "Today", NOW), bench, NOW)
        val set = viewModel.await { it.exercises.isNotEmpty() }.rows().first()

        viewModel.edit(set.id, 45.0, 10, null)
        viewModel.tick(set.id)
        store.clear()

        val stored = workouts.observeInProgress().await { workout ->
            workout!!.exercises.single { it.entry.id == entryId }.sets.first().doneAtMs != null
        }!!.exercises.single().sets.first()
        assertEquals(45.0 to 10, stored.weightKg to stored.reps)
    }

    /** What the owner touches after Finish, before the screen has gone, must not reach logged rows. */
    @Test
    fun writesQueuedBehindAFinishChangeNothing() = runTest {
        val bench = exercise("Bench")
        exercises.setSettingsNote(bench, "Seat 4")
        val lateWrites = listOf<suspend WorkoutViewModel.(setId: Long, entryId: Long) -> Unit>(
            { setId, _ -> untick(setId) },
            { setId, _ -> edit(setId, null, null, null) },
            { setId, _ -> edit(setId, 99.0, 9, null) },
            { setId, _ -> toggleWarmup(setId) },
            // The only answer that could remove it: the finish left the exercise with this one set.
            { setId, _ -> removeSet(setId, Confirmed.Exercise(loggedSets = 1)) },
            { _, entryId -> setNote(entryId, "late") },
            { _, entryId -> addSet(entryId) },
            { _, entryId -> swap(entryId, bench) },
            { _, _ -> setSettingsNote(bench, "late") },
        )
        val viewModel = viewModel()
        lateWrites.forEachIndexed { index, lateWrite ->
            val id = workouts.start(null, "Today", NOW)
            val entryId = workouts.addExercise(id, bench, NOW)
            val setId = workouts.setsOf(id, entryId).first().id
            viewModel.edit(setId, 45.0, 10, null)
            viewModel.tick(setId)
            assertEquals(FinishResult.Finished(1, id), viewModel.finish())
            val finished = workouts.get(id)

            viewModel.lateWrite(setId, entryId)
            viewModel.finish() // waits for the late write

            assertEquals("late write $index", finished, workouts.get(id))
        }
    }

    /** The same with a new workout in progress: a row of the old one is still out of reach. */
    @Test
    fun aNewWorkoutDoesNotOpenTheRowsOfTheLastOne() = runTest {
        val bench = exercise("Bench")
        val viewModel = startedWith(bench)
        val state = viewModel.awaitWorkout()
        val setId = state.rows().first().id
        val entryId = state.exercises.single().workoutExerciseId
        viewModel.edit(setId, 45.0, 10, null)
        viewModel.tick(setId)
        assertEquals(FinishResult.Finished(1, state.workoutId), viewModel.finish())
        val finished = workouts.get(state.workoutId)

        viewModel.start(null, "Next")
        viewModel.untick(setId)
        viewModel.addSet(entryId)
        viewModel.swap(entryId, exercise("Squat"))
        viewModel.removeSet(setId, Confirmed.Exercise(loggedSets = 1))
        viewModel.finish() // waits for all of them

        assertEquals(finished, workouts.get(state.workoutId))
    }

    @Test
    fun aWriteAfterTheViewModelIsClearedIsStillWritten() = runTest {
        val store = ViewModelStore()
        val id = workouts.start(null, "Today", NOW)
        val entryId = workouts.addExercise(id, exercise("Bench"), NOW)
        val setId = workouts.setsOf(id, entryId).first().id
        val viewModel = viewModel(store)
        store.clear()

        viewModel.edit(setId, 45.0, 10, null)
        viewModel.tick(setId)

        val finished = withContext(Dispatchers.Default) { withTimeout(10_000) { viewModel.finish() } }
        assertEquals(FinishResult.Finished(1, id), finished)
        assertEquals(listOf(setId), workouts.setsOf(id, entryId).map { it.id })
    }

    @Test
    fun writesFromTwoViewModelsKeepTheirOrder() = runTest {
        val first = startedWith(exercise("Bench"))
        val second = viewModel()
        val state = first.awaitWorkout()
        val setId = state.rows().first().id

        // Enough work to keep a queue of the first one's own busy while the second finishes.
        repeat(50) { first.edit(setId, it.toDouble(), 10, null) }
        first.tick(setId)

        assertEquals(FinishResult.Finished(1, state.workoutId), second.finish())
        val kept = workouts.get(state.workoutId)!!.exercises.single().sets.single()
        assertEquals(setId to 49.0, kept.id to kept.weightKg)
    }

    @Test
    fun aCancelledOrFailedWriteDoesNotStopTheNextTick() = runTest {
        val viewModel = startedWith(exercise("Bench"))
        val set = viewModel.awaitWorkout().rows().first()
        viewModel.edit(set.id, 45.0, 10, null)

        writes.add { throw CancellationException("only this write") }
        writes.add { error("only this write") }
        viewModel.tick(set.id)

        viewModel.await { it.doneSets == 1 }
    }

    /** It cannot happen while the app lives, but waiting for ever would hide it if it did. */
    @Test
    fun finishFailsWhenTheQueueHasStopped() = runTest {
        val viewModel = startedWith(exercise("Bench"))
        val blocked = CompletableDeferred<Unit>()
        writes.add {
            blocked.complete(Unit)
            awaitCancellation()
        }
        blocked.await()
        val waiting = async(start = CoroutineStart.UNDISPATCHED) { runCatching { viewModel.finish() } }

        writeScope.coroutineContext.job.cancelAndJoin()

        val waited = withContext(Dispatchers.Default) { withTimeout(10_000) { waiting.await() } }
        assertTrue("$waited", waited.exceptionOrNull().let { it is IllegalStateException && it !is CancellationException })
        val late = runCatching { viewModel.finish() }.exceptionOrNull()
        assertTrue("$late", late is IllegalStateException && late !is CancellationException)
    }

    @Test
    fun previousFollowsChangesToFinishedWorkouts() = runTest {
        val bench = exercise("Bench")
        workouts.logSession(bench, NOW - 2 * DAY_MS, 45.0 to 10)
        val best = workouts.logSession(bench, NOW - DAY_MS, 60.0 to 10)
        val viewModel = startedWith(bench)
        assertEquals(kg(60.0, 10), viewModel.awaitWorkout().rows().single().previous)

        workouts.delete(best)

        viewModel.await { it.rows().single().previous == kg(45.0, 10) }
    }

    @Test
    fun finishWithNothingTickedReturnsNothingDone() = runTest {
        val viewModel = startedWith(exercise("Bench"))
        val before = viewModel.awaitWorkout()

        assertEquals(FinishResult.NothingDone, viewModel.finish())

        assertEquals(WorkoutStatus.IN_PROGRESS, workouts.get(before.workoutId)!!.workout.status)
        assertEquals(before, viewModel().awaitWorkout())
    }

    @Test
    fun finishWithoutAWorkoutReturnsNothingDone() = runTest {
        assertEquals(FinishResult.NothingDone, viewModel().finish())
    }

    @Test
    fun finishDropsUntickedSets() = runTest {
        val viewModel = startedWith(exercise("Bench"))
        val state = viewModel.awaitWorkout()
        val set = state.rows()[1]
        viewModel.edit(set.id, 45.0, 10, null)
        viewModel.tick(set.id)
        now = NOW + 500

        assertEquals(FinishResult.Finished(1, state.workoutId), viewModel.finish()) // waits for the tick before it

        viewModel.state.await { it == null }
        val finished = workouts.get(state.workoutId)!!
        assertEquals(WorkoutStatus.FINISHED, finished.workout.status)
        assertEquals(NOW + 500, finished.workout.endedAtMs)
        assertEquals(listOf(set.id), finished.exercises.single().sets.map { it.id })
    }

    @Test
    fun finishWithOnlyAWarmupIsFinishedWithZero() = runTest {
        val viewModel = startedWith(exercise("Bench"))
        val state = viewModel.awaitWorkout()
        val set = state.rows().first()
        viewModel.toggleWarmup(set.id)
        viewModel.edit(set.id, 20.0, 10, null)
        viewModel.tick(set.id)

        assertEquals(FinishResult.Finished(0, state.workoutId), viewModel.finish())
        assertEquals(WorkoutStatus.FINISHED, workouts.get(state.workoutId)!!.workout.status)
    }

    @Test
    fun swapKeepsDoneSetsOfOtherExercises() = runTest {
        val bench = exercise("Bench")
        val squat = exercise("Squat")
        val press = exercise("Press")
        workouts.logSession(press, NOW - DAY_MS, 40.0 to 10)
        val id = workouts.start(null, "Today", NOW)
        workouts.logExercise(id, bench, NOW, 60.0 to 5, 60.0 to 5)
        workouts.addExercise(id, squat, NOW)
        val viewModel = viewModel()
        val before = viewModel.awaitWorkout()

        viewModel.swap(before.exercises[1].workoutExerciseId, press)

        val after = viewModel.await { it.exercises[1].exerciseId == press }
        assertEquals(before.exercises[0], after.exercises[0])
        assertEquals(2, after.doneSets)
        assertEquals(listOf(kg(40.0, 10)), after.exercises[1].sets.map { it.perf })
    }

    @Test
    fun notesAndRemovalsReachTheState() = runTest {
        val bench = exercise("Bench")
        val viewModel = startedWith(bench)
        val state = viewModel.awaitWorkout()
        val entryId = state.exercises.single().workoutExerciseId

        viewModel.setNote(entryId, "slow")
        viewModel.setSettingsNote(bench, "Seat 4")
        viewModel.removeSet(state.rows().last().id)
        val changed = viewModel.await { it.totalSets == 2 }.exercises.single()
        assertEquals("slow" to "Seat 4", changed.note to changed.settingsNote)

        viewModel.removeSet(changed.sets[1].id)
        assertEquals(Removal.Removed, viewModel.removeSet(changed.sets[0].id, Confirmed.Exercise(loggedSets = 0)))
        assertEquals(0, viewModel.await { it.exercises.isEmpty() }.currentIndex)
    }

    @Test
    fun aLoggedSetIsRemovedOnlyWhenThatWasConfirmed() = runTest {
        val viewModel = startedWith(exercise("Bench"))
        val id = viewModel.awaitWorkout().rows().first().id
        viewModel.edit(id, 45.0, 10, null)
        viewModel.tick(id)
        assertEquals(Removal.AskAboutLoggedSet, viewModel.removeSet(id))
        assertEquals(Removal.AskAboutLoggedSet, viewModel.removeSet(id, Confirmed.Exercise(loggedSets = 1)))
        assertNotNull(storedSet(id))
        assertEquals(Removal.Removed, viewModel.removeSet(id, Confirmed.LoggedSet))
        assertNull(storedSet(id))
    }

    /** Asked for faster than the state on the screen can follow. */
    @Test
    fun theLastSetIsRemovedOnlyWithItsExercise() = runTest {
        val viewModel = startedWith(exercise("Bench"))
        val (first, second, last) = viewModel.awaitWorkout().rows().map { it.id }
        viewModel.edit(last, 45.0, 10, null)
        assertEquals(Removal.Removed, viewModel.removeSet(first))
        assertEquals(Removal.Removed, viewModel.removeSet(second))
        assertEquals(Removal.AskAboutExercise, viewModel.removeSet(last))
        viewModel.tick(last)
        // Confirmed before the tick was known, or as one set among others.
        assertEquals(Removal.AskAboutExercise, viewModel.removeSet(last, Confirmed.Exercise(loggedSets = 0)))
        assertEquals(Removal.AskAboutExercise, viewModel.removeSet(last, Confirmed.LoggedSet))
        assertNotNull(storedSet(last))
        assertEquals(Removal.Removed, viewModel.removeSet(last, Confirmed.Exercise(loggedSets = 1)))
        assertEquals(0, workouts.observeInProgress().first()!!.exercises.size)
    }

    @Test
    fun aConfirmationThatNoLongerFitsRemovesNothing() = runTest {
        val viewModel = startedWith(exercise("Bench"))
        val id = viewModel.awaitWorkout().rows().first().id
        assertEquals(Removal.Changed, viewModel.removeSet(id, Confirmed.LoggedSet))
        assertEquals(Removal.Changed, viewModel.removeSet(id, Confirmed.Exercise(loggedSets = 0)))
        assertNotNull(storedSet(id))
        assertEquals(Removal.Removed, viewModel.removeSet(-1))
    }

    /** Every write to this table fails from here, as with a full disk. */
    private fun failWrites(event: String, table: String = "set_entry") = db.openHelper.writableDatabase.execSQL(
        "CREATE TRIGGER no_${event.lowercase()} BEFORE $event ON $table BEGIN SELECT RAISE(ABORT, 'no'); END",
    )

    @Test
    fun aChangeThatCannotBeSavedSaysSo() = runTest {
        val (viewModel, sets) = readyToTick()
        val entryId = viewModel.awaitWorkout().exercises.single().workoutExerciseId
        assertFalse(viewModel.notSaved.value)
        failWrites("UPDATE")
        failWrites("INSERT")
        val changes = mapOf<String, () -> Unit>(
            "tick" to { viewModel.tick(sets[0]) },
            "edit" to { viewModel.edit(sets[0]) { it.copy(reps = 11) } },
            "kind" to { viewModel.toggleWarmup(sets[0]) },
            "added set" to { viewModel.addSet(entryId) },
        )
        for ((name, change) in changes) {
            change()
            settle()
            assertTrue(name, viewModel.notSaved.value)
            viewModel.notSavedSeen()
            assertFalse(name, viewModel.notSaved.value)
        }
        assertNoRest(viewModel)
        assertEquals(emptyList<String>(), casts.calls)
    }

    @Test
    fun twoQuickEditsOfOneSetBothStay() = runTest {
        val (viewModel, sets) = readyToTick()
        allAtOnce(
            { viewModel.edit(sets[0]) { it.copy(weightKg = 50.0) } },
            { viewModel.edit(sets[0]) { it.copy(reps = 8) } },
        )
        assertEquals(50.0 to 8, storedSet(sets[0])?.let { it.weightKg to it.reps })
    }

    /**
     * Writes down what the game is asked for, with the number of done sets, the state of the rest and that
     * of the workout at that moment.
     */
    private inner class FakeCasts : WorkoutCasts {
        val calls = mutableListOf<String>()
        val rolled = MutableStateFlow(emptyList<GameCastEntity>())

        @Volatile
        var fails = false

        private suspend fun called(name: String) {
            val done = workouts.observeInProgress().first()?.exercises?.flatMap { it.sets }?.count { it.doneAtMs != null }
            calls += "$name, done $done, rest ${restTimer.state.value != null}"
            if (fails) error("only the game")
        }

        override suspend fun onTicked(setId: Long, restWasOver: Boolean) = called("ticked $restWasOver")
        override suspend fun reconcile() = called("reconcile")
        override suspend fun landWaiting(fullRest: Boolean) = called("land $fullRest")
        override suspend fun rollMissing() = called("roll missing")
        override fun of(workoutId: Long): Flow<List<GameCastEntity>> =
            if (fails) flow { error("only the game") } else rolled
    }

    private fun takeCalls() = casts.calls.toList().also { casts.calls.clear() }

    @Test
    fun aTickCastsOnceItIsCommitted() = runTest {
        val (viewModel, sets) = readyToTick()
        allAtOnce({ viewModel.tick(sets[0]) }, { viewModel.tick(sets[0]) })
        assertEquals(listOf("ticked false, done 1, rest true"), takeCalls())
        now = NOW + 89_999
        allAtOnce({ viewModel.tick(sets[1]) })
        assertEquals("the rest was cut short", listOf("ticked false, done 2, rest true"), takeCalls())
        now = NOW + 89_999 + 90_000
        allAtOnce({ viewModel.tick(sets[2]) })
        assertEquals("the rest was over", listOf("ticked true, done 3, rest true"), takeCalls())
    }

    @Test
    fun aRefusedTickCastsNothing() = runTest {
        val (viewModel, sets) = readyToTick()
        allAtOnce({ viewModel.edit(sets[0], null, null, null) }, { viewModel.tick(sets[0]) }, { viewModel.tick(999) })
        assertEquals(emptyList<String>(), takeCalls())
    }

    @Test
    fun withoutARestTheCastLandsWithTheTick() = runTest {
        val (viewModel, sets) = readyToTick(restSec = 0)
        allAtOnce({ viewModel.tick(sets[0]) })
        assertEquals(listOf("ticked false, done 1, rest false", "land false, done 1, rest false"), takeCalls())
    }

    @Test
    fun aWarmupIsNoCastButItsRestEndsTheOneBefore() = runTest {
        val (viewModel, sets) = readyToTick()
        allAtOnce({ viewModel.toggleWarmup(sets[1]) }, { viewModel.tick(sets[0]) })
        takeCalls()
        allAtOnce({ viewModel.tick(sets[1]) })
        assertEquals(listOf("land false, done 2, rest true"), takeCalls())
        allAtOnce({ viewModel.toggleWarmup(sets[1]) })
        assertEquals(listOf("reconcile, done 2, rest true", "roll missing, done 2, rest true"), takeCalls())
        allAtOnce({ viewModel.toggleWarmup(sets[1]) })
        assertEquals(listOf("reconcile, done 2, rest true"), takeCalls())
    }

    /** The end of the rest lands what is waiting, so the cast has to be taken back before it. */
    @Test
    fun aCastIsTakenBackBeforeItsRestEnds() = runTest {
        val (viewModel, sets) = readyToTick()
        allAtOnce({ viewModel.tick(sets[0]) })
        takeCalls()
        allAtOnce({ viewModel.untick(sets[0]) })
        assertEquals(listOf("reconcile, done 0, rest true"), takeCalls())
        assertNoRest(viewModel)

        allAtOnce({ viewModel.tick(sets[0]) })
        takeCalls()
        assertEquals(Removal.AskAboutLoggedSet, viewModel.removeSet(sets[0]))
        assertEquals("only asked", emptyList<String>(), takeCalls())
        assertEquals(Removal.Removed, viewModel.removeSet(sets[0], Confirmed.LoggedSet))
        assertEquals(listOf("reconcile, done 0, rest true"), takeCalls())
        assertNoRest(viewModel)
    }

    @Test
    fun aFinishLandsWhatIsWaitingFirst() = runTest {
        val (viewModel, sets) = readyToTick()
        allAtOnce({ viewModel.tick(sets[0]) })
        takeCalls()
        assertTrue(viewModel.finish() is FinishResult.Finished)
        assertEquals(listOf("roll missing, done 1, rest true", "land false, done 1, rest true"), takeCalls())
        viewModel.finish()
        assertEquals("no workout, no casts", emptyList<String>(), takeCalls())
    }

    @Test
    fun aGameThatFailsLosesNothingOfTheWorkout() = runTest {
        casts.fails = true
        val (viewModel, sets) = readyToTick()
        allAtOnce({ viewModel.tick(sets[0]) }, { viewModel.tick(sets[1]) })
        assertEquals(sets[1], viewModel.rest.value?.setId)
        assertEquals(2, viewModel.await { it.doneSets == 2 }.doneSets)
        allAtOnce({ viewModel.untick(sets[1]) })
        assertNoRest(viewModel)
        allAtOnce({ viewModel.toggleWarmup(sets[1]) })
        assertEquals(SetType.WARMUP, storedSet(sets[1])?.type)
        assertEquals(Removal.Removed, viewModel.removeSet(sets[1]))
        assertFalse(viewModel.notSaved.value)
        assertEquals(1, (viewModel.finish() as FinishResult.Finished).doneSets)
    }

    /** The set is logged, so nothing may say that it is not. */
    @Test
    fun aRestThatCannotBeStoredDoesNotFailTheTick() = runTest {
        val (viewModel, sets) = readyToTick()
        failWrites("INSERT", table = "meta")
        allAtOnce({ viewModel.tick(sets[0]) })
        assertEquals(NOW, storedSet(sets[0])?.doneAtMs)
        assertFalse(viewModel.notSaved.value)
        assertEquals(listOf("ticked false, done 1, rest false", "land false, done 1, rest false"), takeCalls())
    }

    @Test
    fun theStoredCastReachesTheState() = runTest {
        val (viewModel, sets) = readyToTick()
        allAtOnce({ viewModel.tick(sets[0]) })
        val waiting = GameCastEntity(
            serial = 1,
            source = CastSource.SET,
            water = Water.COAST,
            setId = sets[0],
            workoutId = viewModel.awaitWorkout().workoutId,
            exerciseId = null,
            epochDay = 0,
            atMs = NOW,
            outcome = Outcome.RECORD,
            xp = 35,
            state = CastState.WAITING,
            result = CastResult.FISH,
            baited = false,
            landedWater = Water.COAST,
            speciesId = "a",
            sizeRoll = .5,
            shiny = false,
        )
        casts.rolled.value = listOf(waiting)
        val hooked = viewModel.await { it.hookedSetIds == setOf(sets[0]) }
        assertEquals(Triple(Outcome.RECORD, 35, null), hooked.rows()[0].let { Triple(it.outcome, it.xp, it.landed) })
        casts.rolled.value = listOf(waiting.copy(state = CastState.LANDED))
        val landed = viewModel.await { it.hookedSetIds.isEmpty() }
        assertEquals(CastResult.FISH, landed.rows()[0].landed)
        assertEquals(35, landed.xp)
    }

    private suspend fun settle() = writes.addAndAwait {}

    /** A view model on one exercise whose three sets have their values. */
    private suspend fun readyToTick(restSec: Int = 90): Pair<WorkoutViewModel, List<Long>> {
        val bench = exercise("Bench")
        exercises.setRestSec(bench, restSec)
        val viewModel = startedWith(bench)
        val sets = viewModel.awaitWorkout().rows().map { it.id }
        for (id in sets) viewModel.edit(id, 45.0, 10, null)
        settle()
        return viewModel to sets
    }

    @Test
    fun aTickStartsTheRestFromTheTimeOfTheTap() = runTest {
        val (viewModel, sets) = readyToTick()
        val gate = CompletableDeferred<Unit>()
        writes.add { gate.await() }
        viewModel.tick(sets.first())
        now = NOW + 5_000
        gate.complete(Unit)
        settle()
        val rest = viewModel.rest.value
        assertEquals(NOW + 90_000 to 90, rest?.endsAtMs to rest?.totalSec)
        assertEquals(viewModel.awaitWorkout().exercises.single().workoutExerciseId, rest?.workoutExerciseId)
        assertEquals(NOW + 90_000, alarms.atMs)
    }

    @Test
    fun onlyATickThatStartsARestSaysSo() = runTest {
        val (viewModel, sets) = readyToTick()
        var starts = 0
        val listening = launch(Dispatchers.Unconfined) { viewModel.restStarts.collect { starts++ } }
        viewModel.tick(sets[0])
        settle()
        assertEquals(1, starts)
        now = NOW + 30_000
        viewModel.tick(sets[0]) // done already
        viewModel.edit(sets[1], null, null, null)
        viewModel.tick(sets[1]) // refused
        settle()
        assertEquals(1, starts)
        assertEquals("the first rest goes on", NOW + 90_000, viewModel.rest.value?.endsAtMs)
        viewModel.tick(sets[2])
        settle()
        assertEquals(2, starts)
        assertEquals(NOW + 120_000, viewModel.rest.value?.endsAtMs)
        listening.cancel()
    }

    @Test
    fun anExerciseWithoutARestStartsNone() = runTest {
        val (viewModel, sets) = readyToTick(restSec = 0)
        var starts = 0
        val listening = launch(Dispatchers.Unconfined) { viewModel.restStarts.collect { starts++ } }
        viewModel.tick(sets.first())
        settle()
        assertNotNull(storedSet(sets.first())?.doneAtMs)
        assertEquals(0, starts)
        assertNoRest(viewModel)
        listening.cancel()
    }

    private fun assertNoRest(viewModel: WorkoutViewModel) {
        assertNull(viewModel.rest.value)
        assertNull(alarms.atMs)
        assertNull(notifier.countdown)
        assertFalse(notifier.over)
    }

    /** All asked for while the queue is held up, so that nothing but the order of asking counts. */
    private suspend fun allAtOnce(vararg asked: suspend () -> Unit) = withContext(Dispatchers.Default) {
        val gate = CompletableDeferred<Unit>()
        writes.add { gate.await() }
        val waiting = asked.map { async(start = CoroutineStart.UNDISPATCHED) { it() } }
        gate.complete(Unit)
        waiting.joinAll()
        settle()
    }

    @Test
    fun aFinishEndsTheRestWhateverIsAskedForAroundIt() = runTest {
        repeat(4) { case ->
            val (viewModel, sets) = readyToTick()
            val tick: suspend () -> Unit = { viewModel.tick(sets[0]) }
            val lateTick: suspend () -> Unit = { viewModel.tick(sets[1]) }
            val finish: suspend () -> Unit = { viewModel.finish() }
            when (case) {
                0 -> allAtOnce(tick, finish)
                1 -> allAtOnce(tick, finish, lateTick)
                2 -> allAtOnce(tick, lateTick, finish, finish)
                3 -> {
                    allAtOnce(tick)
                    now = NOW + 90_000
                    restTimer.onAlarm()
                    assertTrue(notifier.over)
                    allAtOnce(finish)
                }
            }
            assertNull("case $case", workouts.observeInProgress().first())
            assertNoRest(viewModel)
            now = NOW
        }
    }

    @Test
    fun aDiscardEndsTheRestOnlyWithTheWorkout() = runTest {
        val (viewModel, sets) = readyToTick()
        allAtOnce({ viewModel.tick(sets[0]) }, { viewModel.discard() })
        assertEquals("kept, with its rest", NOW + 90_000, viewModel.rest.value?.endsAtMs)
        allAtOnce({ viewModel.untick(sets[0]) }, { viewModel.discard() }, { viewModel.tick(sets[1]) })
        assertNull(workouts.observeInProgress().first())
        assertNoRest(viewModel)
    }

    @Test
    fun untickingTheSetThatStartedTheRestEndsIt() = runTest {
        val (viewModel, sets) = readyToTick()
        allAtOnce({ viewModel.tick(sets[0]) })
        assertNotNull(viewModel.rest.value)
        allAtOnce({ viewModel.untick(sets[0]) })
        assertNoRest(viewModel)
        assertNull(db.metaDao().get("rest"))
    }

    @Test
    fun untickingAnotherSetLeavesTheRest() = runTest {
        val (viewModel, sets) = readyToTick()
        allAtOnce({ viewModel.tick(sets[0]) }, { viewModel.tick(sets[1]) })
        val rest = viewModel.rest.value
        assertEquals(sets[1], rest?.setId)
        allAtOnce({ viewModel.untick(sets[0]) }, { viewModel.untick(sets[2]) })
        assertEquals(rest, viewModel.rest.value)
        assertEquals(NOW + 90_000, alarms.atMs)
        assertNotNull(notifier.countdown)
    }

    @Test
    fun untickingRightAfterTheTickLeavesNoRest() = runTest {
        val (viewModel, sets) = readyToTick()
        allAtOnce({ viewModel.tick(sets[0]) }, { viewModel.untick(sets[0]) })
        assertNull(storedSet(sets[0])?.doneAtMs)
        assertNoRest(viewModel)
        val tickLater: suspend () -> Unit = {
            now = NOW + 5_000
            viewModel.tick(sets[0])
        }
        allAtOnce({ viewModel.tick(sets[0]) }, { viewModel.untick(sets[0]) }, tickLater)
        assertEquals("the second rest", NOW + 95_000, viewModel.rest.value?.endsAtMs)
    }

    @Test
    fun removingTheSetThatStartedTheRestEndsIt() = runTest {
        val (viewModel, sets) = readyToTick()
        allAtOnce({ viewModel.tick(sets[0]) })
        assertEquals(Removal.AskAboutLoggedSet, viewModel.removeSet(sets[0]))
        assertNotNull("only asked", viewModel.rest.value)
        assertEquals(Removal.Removed, viewModel.removeSet(sets[0], Confirmed.LoggedSet))
        assertNoRest(viewModel)
        assertNull(db.metaDao().get("rest"))
    }

    @Test
    fun removingItsExerciseEndsTheRest() = runTest {
        val (viewModel, sets) = readyToTick()
        for (id in sets.drop(1)) viewModel.removeSet(id)
        allAtOnce({ viewModel.tick(sets[0]) })
        assertNotNull(viewModel.rest.value)
        assertEquals(Removal.Removed, viewModel.removeSet(sets[0], Confirmed.Exercise(1)))
        assertNoRest(viewModel)
        assertNull(db.metaDao().get("rest"))
    }

    @Test
    fun removingAnotherSetLeavesTheRest() = runTest {
        val (viewModel, sets) = readyToTick()
        allAtOnce({ viewModel.tick(sets[0]) }, { viewModel.tick(sets[1]) })
        val rest = viewModel.rest.value
        assertEquals(sets[1], rest?.setId)
        assertEquals(Removal.Removed, viewModel.removeSet(sets[0], Confirmed.LoggedSet))
        assertEquals(Removal.Removed, viewModel.removeSet(sets[2]))
        assertEquals(rest, viewModel.rest.value)
        assertEquals(NOW + 90_000, alarms.atMs)
        assertNotNull(notifier.countdown)
    }

    @Test
    fun removingRightAfterTheTickLeavesNoRest() = runTest {
        val (viewModel, sets) = readyToTick()
        allAtOnce({ viewModel.tick(sets[0]) }, { viewModel.removeSet(sets[0], Confirmed.LoggedSet) })
        assertNull(storedSet(sets[0]))
        assertNoRest(viewModel)
    }

    @Test
    fun skippingAndTickingHappenInTheOrderOfTheTaps() = runTest {
        val (viewModel, sets) = readyToTick()
        allAtOnce({ viewModel.tick(sets[0]) }, { viewModel.skipRest() })
        assertNoRest(viewModel)
        allAtOnce({ viewModel.tick(sets[1]) }, { viewModel.skipRest() }, { viewModel.tick(sets[2]) })
        assertEquals(NOW + 90_000, viewModel.rest.value?.endsAtMs)
    }

    @Test
    fun discardLeavesNoWorkout() = runTest {
        val viewModel = startedWith(exercise("Bench"))
        val id = viewModel.awaitWorkout().workoutId
        viewModel.discard()
        viewModel.state.await { it == null }
        assertNull(workouts.get(id))
    }

    @Test
    fun discardKeepsAWorkoutWithATickedSet() = runTest {
        val bench = exercise("Bench")
        val viewModel = startedWith(bench)
        val set = viewModel.awaitWorkout().rows().first()
        viewModel.edit(set.id, 45.0, 10, null)
        viewModel.tick(set.id)
        viewModel.discard()
        writes.addAndAwait {}
        assertEquals(NOW, storedSet(set.id)?.doneAtMs)
    }

    @Test
    fun factoryUsesTheGivenContainerAndClock() = runTest {
        targetContext().deleteDatabase(TEST_DB)
        val container = testContainer(TEST_DB)
        val store = ViewModelStore()
        var job: Job? = null
        try {
            val viewModel = ViewModelProvider(store, WorkoutViewModel.factory(container) { NOW + 3 })[WorkoutViewModel::class.java]
            job = viewModel.viewModelScope.coroutineContext.job
            assertNull(container.workouts.observeInProgress().first())
            viewModel.start(null, "Today")
            assertEquals(NOW + 3, viewModel.awaitWorkout().startedAtMs)
            assertNotNull(container.workouts.observeInProgress().first())
        } finally {
            store.clear()
            job?.join()
            container.applicationScope.coroutineContext.job.cancelAndJoin()
            container.database.close()
            targetContext().deleteDatabase(TEST_DB)
        }
    }

    private fun viewModel(store: ViewModelStore = ViewModelStore()): WorkoutViewModel {
        stores += store
        val factory = viewModelFactory {
            initializer { WorkoutViewModel(workouts, exercises, writes, restTimer, casts) { now } }
        }
        return ViewModelProvider(store, factory)[WorkoutViewModel::class.java]
            .also { viewModelJobs += it.viewModelScope.coroutineContext.job }
    }

    /** A view model on a workout in progress with one exercise. */
    private suspend fun startedWith(exerciseId: String): WorkoutViewModel {
        workouts.addExercise(workouts.start(null, "Today", NOW), exerciseId, NOW)
        return viewModel()
    }

    private suspend fun exercise(name: String, kind: SetKind = SetKind.WEIGHT_REPS) =
        exercises.createCustom(name, MuscleGroup.CHEST, kind)

    private suspend fun storedSet(setId: Long) =
        workouts.observeInProgress().first()!!.exercises.flatMap { it.sets }.find { it.id == setId }

    private fun kg(weightKg: Double, reps: Int) = SetPerf(SetKind.WEIGHT_REPS, weightKg, reps)

    private fun WorkoutUiState.rows(): List<SetRow> = exercises.single().sets

    private suspend fun WorkoutViewModel.awaitWorkout(): WorkoutUiState = await { true }

    private suspend fun WorkoutViewModel.await(condition: (WorkoutUiState) -> Boolean): WorkoutUiState =
        state.await { it != null && condition(it) }!!

    /** On a real dispatcher, because [runTest] would skip the time of the timeout. */
    private suspend fun <T> Flow<T>.await(condition: (T) -> Boolean): T =
        withContext(Dispatchers.Default) { withTimeout(10_000) { first { condition(it) } } }

    private companion object {
        const val TEST_DB = "workout_view_model_test.db"
    }
}
