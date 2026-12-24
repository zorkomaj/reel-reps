package com.example.reel_reps.data

import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.DatedSet
import com.example.reel_reps.core.logging.LoggedSet
import com.example.reel_reps.core.logging.Session
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.core.logging.SetPerf
import com.example.reel_reps.core.logging.SetType
import com.example.reel_reps.data.db.AppDatabase
import com.example.reel_reps.data.db.SetEntryEntity
import com.example.reel_reps.data.db.WorkoutExerciseEntity
import com.example.reel_reps.data.db.WorkoutStatus
import com.example.reel_reps.data.db.WorkoutSummary
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WorkoutRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var workouts: WorkoutRepository
    private lateinit var routines: RoutineRepository
    private lateinit var exercises: ExerciseRepository

    @Before
    fun setUp() {
        db = inMemoryDatabase()
        workouts = WorkoutRepository(db)
        routines = RoutineRepository(db)
        exercises = ExerciseRepository(db)
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun allGivesEveryWorkoutInTheOrderAddedWithItsPartsSorted() = runTest {
        val bench = exercise("Bench")
        val squat = exercise("Squat")
        val later = workouts.logSession(bench, NOW, 60.0 to 8)
        val earlier = workouts.logSession(bench, NOW - DAY_MS, 50.0 to 8)
        val current = workouts.start(null, "Today", NOW + 1)
        val benchEntry = workouts.logExercise(current, bench, NOW + 1, 60.0 to 8)
        val squatEntry = workouts.logExercise(current, squat, NOW + 1, 100.0 to 5)
        workouts.addSet(squatEntry, SetType.WARMUP, NOW + 1)
        db.workoutDao().setExercisePosition(benchEntry, 5)

        val all = workouts.all()

        assertEquals(listOf(later, earlier, current), all.map { it.workout.id })
        assertEquals(listOf(squatEntry, benchEntry), all.last().exercises.map { it.entry.id })
        assertEquals(listOf(SetType.WARMUP, SetType.NORMAL), all.last().exercises.first().sets.map { it.type })
    }

    @Test
    fun startFromRoutineCreatesSetsFromTargetSets() = runTest {
        val bench = exercise("Bench")
        val squat = exercise("Squat")
        workouts.logSession(bench, NOW - DAY_MS, 60.0 to 8, 60.0 to 7)
        val routineId = routines.create("Push")
        routines.setExercises(routineId, listOf(squat to 2, bench to 4))

        val id = workouts.start(routineId, "Push", NOW)

        val workout = workouts.observeInProgress().first()!!
        assertEquals(id, workout.workout.id)
        assertEquals("Push", workout.workout.title)
        assertEquals(NOW, workout.workout.startedAtMs)
        assertEquals(routineId, workout.workout.routineId)
        assertEquals(listOf(squat, bench), workout.exercises.map { it.exercise.id })
        assertEquals(listOf(0, 1), workout.exercises.map { it.entry.position })
        assertEquals(listOf(null, null), workout.exercises[0].sets.map { it.weightKg })
        // Sets 3 and 4 were never done, so they take the best last set.
        assertEquals(listOf(8, 7, 7, 7), workout.exercises[1].sets.map { it.reps })
        val sets = workout.exercises.flatMap { it.sets }
        assertTrue(sets.all { it.type == SetType.NORMAL && it.doneAtMs == null })
        assertEquals(listOf(0, 1, 0, 1, 2, 3), sets.map { it.position })
    }

    @Test
    fun secondStartWhileInProgressThrows() = runTest {
        val id = workouts.start(null, "First", NOW)
        try {
            workouts.start(null, "Second", NOW + 1)
            fail("a second workout was started")
        } catch (_: IllegalStateException) {
        }
        assertEquals(id, workouts.observeInProgress().first()!!.workout.id)

        workouts.discard(id)
        assertNull(workouts.observeInProgress().first())
        workouts.start(null, "Third", NOW + 2)
    }

    @Test
    fun prefillUsesBestOfLastThree() = runTest {
        val bench = exercise("Bench")
        workouts.logSession(bench, NOW - 4 * DAY_MS, 200.0 to 10, 200.0 to 10) // fourth last: ignored
        workouts.logSession(bench, NOW - 3 * DAY_MS, 80.0 to 5, 60.0 to 5)
        workouts.logSession(bench, NOW - 2 * DAY_MS, 70.0 to 5, 75.0 to 5)
        workouts.logSession(bench, NOW - 1 * DAY_MS, 65.0 to 5, 65.0 to 5)

        val id = workouts.start(null, "Today", NOW)
        val entryId = workouts.addExercise(id, bench, NOW)

        assertEquals(listOf(80.0 to 5, 75.0 to 5), values(id, entryId))
    }

    @Test
    fun noHistoryPrefillsThreeEmptySets() = runTest {
        val id = workouts.start(null, "Today", NOW)
        val entryId = workouts.addExercise(id, exercise("Bench"), NOW)

        val sets = workouts.setsOf(id, entryId)
        assertEquals(listOf(0, 1, 2), sets.map { it.position })
        assertTrue(sets.all { it.weightKg == null && it.reps == null && it.durationSec == null && it.doneAtMs == null })
    }

    @Test
    fun oldHistoryGivesTheSetCountButNoValues() = runTest {
        val bench = exercise("Bench")
        workouts.logSession(bench, NOW - 60 * DAY_MS, 80.0 to 5, 80.0 to 5)
        val id = workouts.start(null, "Today", NOW)
        val entryId = workouts.addExercise(id, bench, NOW)

        assertEquals(listOf<Pair<Double?, Int?>>(null to null, null to null), values(id, entryId))
    }

    @Test
    fun everyTickIsDurable() = runTest {
        val file = File(targetContext().cacheDir, "durable-test.db")
        SQLiteDatabase.deleteDatabase(file)
        try {
            val first = openFile(file)
            val workoutId: Long
            val setId: Long
            try {
                val bench = ExerciseRepository(first).createCustom("Bench", MuscleGroup.CHEST, SetKind.WEIGHT_REPS)
                val repository = WorkoutRepository(first)
                workoutId = repository.start(null, "Today", NOW)
                val entryId = repository.addExercise(workoutId, bench, NOW)
                setId = repository.setsOf(workoutId, entryId).first().id
                repository.updateSet(setId, 47.5, 8, null)
                repository.setDone(setId, NOW + 5)
            } finally {
                first.close()
            }

            val second = openFile(file)
            try {
                val reopened = WorkoutRepository(second).observeInProgress().first()!!
                assertEquals(workoutId, reopened.workout.id)
                val sets = reopened.exercises.single().sets
                assertEquals(listOf(NOW + 5, null, null), sets.map { it.doneAtMs })
                assertEquals(setId, sets.first().id)
                assertEquals(47.5, sets.first().weightKg!!, 0.0)
                assertEquals(8, sets.first().reps)
            } finally {
                second.close()
            }
        } finally {
            SQLiteDatabase.deleteDatabase(file)
        }
    }

    @Test
    fun untickClearsDoneAt() = runTest {
        val id = workouts.start(null, "Today", NOW)
        val entryId = workouts.addExercise(id, exercise("Bench"), NOW)
        val setId = workouts.setsOf(id, entryId).first().id
        workouts.updateSet(setId, 50.0, 6, null)

        workouts.setDone(setId, NOW + 1)
        assertEquals(NOW + 1, workouts.setsOf(id, entryId).first().doneAtMs)

        workouts.setDone(setId, null)
        assertNull(workouts.setsOf(id, entryId).first().doneAtMs)
        assertEquals(50.0 to 6, values(id, entryId).first())
    }

    @Test
    fun setDoneTellsWhetherTheSetExists() = runTest {
        val id = workouts.start(null, "Today", NOW)
        val entryId = workouts.addExercise(id, exercise("Bench"), NOW)
        val setId = workouts.setsOf(id, entryId).first().id

        assertTrue(workouts.setDone(setId, NOW + 1))
        workouts.removeSet(setId)
        assertFalse(workouts.setDone(setId, NOW + 2))
        assertTrue(workouts.setsOf(id, entryId).all { it.doneAtMs == null })
    }

    @Test
    fun updateSetTellsWhetherTheSetExists() = runTest {
        val id = workouts.start(null, "Today", NOW)
        val entryId = workouts.addExercise(id, exercise("Bench"), NOW)
        val setId = workouts.setsOf(id, entryId).first().id

        assertTrue(workouts.updateSet(setId, 50.0, 6, null))
        workouts.removeSet(setId)
        assertFalse(workouts.updateSet(setId, 55.0, 6, null))
        assertEquals(listOf<Pair<Double?, Int?>>(null to null, null to null), values(id, entryId))
    }

    @Test
    fun finishDropsUntickedSetsAndEmptyExercises() = runTest {
        val id = workouts.start(null, "Today", NOW)
        val empty = workouts.addExercise(id, exercise("Bench"), NOW)
        val kept = workouts.addExercise(id, exercise("Squat"), NOW)
        val sets = workouts.setsOf(id, kept)
        workouts.setDone(sets[0].id, NOW + 1)
        workouts.setDone(sets[2].id, NOW + 2)

        workouts.finish(id, NOW + 10)

        val workout = workouts.get(id)!!
        assertEquals(WorkoutStatus.FINISHED, workout.workout.status)
        assertEquals(NOW + 10, workout.workout.endedAtMs)
        assertTrue(workout.exercises.none { it.entry.id == empty })
        assertEquals(listOf(kept to 0), workout.exercises.map { it.entry.id to it.entry.position })
        assertEquals(
            listOf(sets[0].id to 0, sets[2].id to 1),
            workout.exercises.single().sets.map { it.id to it.position },
        )
        assertNull(workouts.observeInProgress().first())
    }

    @Test
    fun finishReturnsDoneCount() = runTest {
        val id = workouts.start(null, "Today", NOW)
        workouts.logExercise(id, exercise("Bench"), NOW, 60.0 to 5, 60.0 to 5)
        workouts.logExercise(id, exercise("Squat"), NOW, 90.0 to 5)
        workouts.addExercise(id, exercise("Curl"), NOW)

        assertEquals(3, workouts.finish(id, NOW + 1))
        // A second tap on Finish must not move the end time.
        assertEquals(3, workouts.finish(id, NOW + 99))
        assertEquals(NOW + 1, workouts.get(id)!!.workout.endedAtMs)
    }

    @Test
    fun finishWithNothingTickedChangesNothing() = runTest {
        val id = workouts.start(null, "Today", NOW)
        workouts.addExercise(id, exercise("Bench"), NOW)
        val before = workouts.get(id)

        assertEquals(0, workouts.finish(id, NOW + 1))

        assertEquals(before, workouts.get(id))
        assertEquals(WorkoutStatus.IN_PROGRESS, before!!.workout.status)
        assertEquals(3, before.exercises.single().sets.size)
    }

    @Test
    fun discardRemovesEverything() = runTest {
        val id = workouts.start(null, "Today", NOW)
        workouts.logExercise(id, exercise("Bench"), NOW, 60.0 to 5)
        assertEquals(listOf(1, 1, 1), rowCounts())

        workouts.discard(id)

        assertEquals(listOf(0, 0, 0), rowCounts())
        assertNull(workouts.observeInProgress().first())
    }

    @Test
    fun discardLeavesAFinishedWorkoutAlone() = runTest {
        val id = workouts.logSession(exercise("Bench"), NOW, 60.0 to 5)
        workouts.discard(id)
        assertNotNull(workouts.get(id))
    }

    @Test
    fun deleteCascades() = runTest {
        val bench = exercise("Bench")
        val gone = workouts.logSession(bench, NOW - DAY_MS, 60.0 to 5, 60.0 to 5)
        val kept = workouts.logSession(bench, NOW, 65.0 to 5)

        workouts.delete(gone)

        assertNull(workouts.get(gone))
        assertEquals(listOf(1, 1, 1), rowCounts())
        assertEquals(listOf(kept), workouts.history(bench, null).map { it.workoutId })
        assertNotNull(exercises.get(bench))
    }

    @Test
    fun childRowWithMissingParentIsRejected() = runTest {
        val bench = exercise("Bench")
        val id = workouts.start(null, "Today", NOW)

        assertRejected { db.workoutDao().insertSets(listOf(SetEntryEntity(workoutExerciseId = 999, position = 0))) }
        assertRejected {
            db.workoutDao().insertExercise(WorkoutExerciseEntity(workoutId = 999, exerciseId = bench, position = 0))
        }
        assertRejected {
            db.workoutDao().insertExercise(WorkoutExerciseEntity(workoutId = id, exerciseId = "missing", position = 0))
        }
        assertEquals(listOf(1, 0, 0), rowCounts())
    }

    @Test
    fun historyExcludesInProgressAndUnticked() = runTest {
        val bench = exercise("Bench")
        val older = workouts.logSession(bench, NOW - 2 * DAY_MS, 60.0 to 5)
        // The same exercise twice in one workout, with an un-ticked set that finishing drops.
        val newer = workouts.start(null, "Twice", NOW - DAY_MS)
        val firstEntry = workouts.logExercise(newer, bench, NOW - DAY_MS + 1, 70.0 to 5)
        workouts.logExercise(newer, bench, NOW - DAY_MS + 2, 65.0 to 8)
        workouts.addSet(firstEntry, SetType.NORMAL, NOW - DAY_MS)
        workouts.finish(newer, NOW - DAY_MS + 3)
        // A finished workout can be edited, which leaves it with an un-ticked set.
        workouts.addSet(firstEntry, SetType.NORMAL, NOW - DAY_MS)
        val current = workouts.start(null, "Today", NOW)
        workouts.logExercise(current, bench, NOW, 100.0 to 5)

        val newerSession = Session(newer, NOW - DAY_MS + 3, listOf(normal(70.0, 5), normal(65.0, 8)))
        val olderSession = Session(older, NOW - 2 * DAY_MS, listOf(normal(60.0, 5)))
        assertEquals(listOf(newerSession, olderSession), workouts.history(bench, null))
        assertEquals(listOf(olderSession), workouts.history(bench, newer))
        assertEquals(
            setOf(
                DatedSet(older, NOW - 2 * DAY_MS - 500, SetType.NORMAL, normal(60.0, 5).perf),
                DatedSet(newer, NOW - DAY_MS + 1, SetType.NORMAL, normal(70.0, 5).perf),
                DatedSet(newer, NOW - DAY_MS + 2, SetType.NORMAL, normal(65.0, 8).perf),
            ),
            workouts.datedSets(bench).toSet(),
        )
        assertEquals(3, workouts.datedSets(bench).size)
    }

    @Test
    fun exercisesWithHistoryNeedsAFinishedWorkout() = runTest {
        val bench = exercise("Bench")
        val squat = exercise("Squat")
        workouts.logSession(bench, NOW - DAY_MS, 60.0 to 5)
        workouts.logSession(bench, NOW - 1, 60.0 to 5)
        workouts.logExercise(workouts.start(null, "Today", NOW), squat, NOW, 90.0 to 5)

        assertEquals(listOf(bench), workouts.exercisesWithHistory())
    }

    @Test
    fun swapKeepsPositionAndPrefillsFromNewExercise() = runTest {
        val bench = exercise("Bench")
        val squat = exercise("Squat")
        val press = exercise("Press")
        workouts.logSession(press, NOW - DAY_MS, 40.0 to 10, 40.0 to 9)
        val id = workouts.start(null, "Today", NOW)
        val first = workouts.addExercise(id, bench, NOW)
        workouts.addExercise(id, squat, NOW)

        workouts.swapExercise(first, press, NOW)

        val entries = workouts.get(id)!!.exercises
        assertEquals(listOf(press to 0, squat to 1), entries.map { it.exercise.id to it.entry.position })
        assertEquals(listOf<Pair<Double?, Int?>>(40.0 to 10, 40.0 to 9), entries[0].sets.map { it.weightKg to it.reps })
    }

    @Test
    fun swapAfterATickKeepsTheTickedSets() = runTest {
        val bench = exercise("Bench")
        val squat = exercise("Squat")
        val press = exercise("Press")
        workouts.logSession(press, NOW - DAY_MS, 40.0 to 10, 40.0 to 9)
        val id = workouts.start(null, "Today", NOW)
        val first = workouts.addExercise(id, bench, NOW)
        workouts.addExercise(id, squat, NOW)
        val ticked = workouts.setsOf(id, first)[1]
        workouts.updateSet(ticked.id, 60.0, 5, null)
        workouts.setDone(ticked.id, NOW + 1)

        workouts.swapExercise(first, press, NOW + 2)

        val entries = workouts.get(id)!!.exercises
        assertEquals(
            listOf(bench to 0, press to 1, squat to 2),
            entries.map { it.exercise.id to it.entry.position },
        )
        assertEquals(first, entries[0].entry.id)
        val kept = entries[0].sets.single()
        assertEquals(ticked.id, kept.id)
        assertEquals(NOW + 1, kept.doneAtMs)
        assertEquals(60.0 to 5, kept.weightKg to kept.reps)
        assertEquals(listOf<Pair<Double?, Int?>>(40.0 to 10, 40.0 to 9), entries[1].sets.map { it.weightKg to it.reps })
        assertTrue(entries[1].sets.all { it.doneAtMs == null })
    }

    @Test
    fun addedSetCopiesTheSetAbove() = runTest {
        val id = workouts.start(null, "Today", NOW)
        val entryId = workouts.logExercise(id, exercise("Bench"), NOW, 60.0 to 5, 62.5 to 4)

        val added = workouts.addSet(entryId, SetType.NORMAL, NOW)

        val last = workouts.setsOf(id, entryId).last()
        assertEquals(added, last.id)
        assertEquals(2, last.position)
        assertEquals(62.5 to 4, last.weightKg to last.reps)
        assertNull(last.doneAtMs)
    }

    @Test
    fun firstSetAddedToAnEmptyExerciseTakesTheReference() = runTest {
        val bench = exercise("Bench")
        workouts.logSession(bench, NOW - DAY_MS, 60.0 to 5, 50.0 to 9)
        val id = workouts.start(null, "Today", NOW)
        val entryId = workouts.addExercise(id, bench, NOW)
        workouts.setsOf(id, entryId).forEach { workouts.removeSet(it.id) }

        workouts.addSet(entryId, SetType.NORMAL, NOW)

        assertEquals(listOf<Pair<Double?, Int?>>(60.0 to 5), values(id, entryId))
    }

    @Test
    fun normalSetAddedAfterOnlyWarmupsDoesNotCopyTheWarmup() = runTest {
        val bench = exercise("Bench")
        val squat = exercise("Squat")
        workouts.logSession(bench, NOW - DAY_MS, 60.0 to 5, 50.0 to 9)
        val id = workouts.start(null, "Today", NOW)
        val withHistory = workouts.logExercise(id, bench, NOW)
        val withoutHistory = workouts.logExercise(id, squat, NOW)
        for (entryId in listOf(withHistory, withoutHistory)) {
            workouts.updateSet(workouts.addSet(entryId, SetType.WARMUP, NOW), 20.0, 10, null)
            workouts.addSet(entryId, SetType.NORMAL, NOW)
        }

        assertEquals(listOf<Pair<Double?, Int?>>(20.0 to 10, 60.0 to 5), values(id, withHistory))
        assertEquals(listOf(20.0 to 10, null to null), values(id, withoutHistory))
    }

    @Test
    fun warmupsGoBeforeTheFirstNormalSet() = runTest {
        val bench = exercise("Bench")
        val earlier = workouts.start(null, "Earlier", NOW - DAY_MS)
        val earlierEntry = workouts.logExercise(earlier, bench, NOW - DAY_MS, 60.0 to 5)
        val warmup = workouts.addSet(earlierEntry, SetType.WARMUP, NOW - DAY_MS)
        assertEquals(null to null, values(earlier, earlierEntry).first())
        workouts.updateSet(warmup, 20.0, 12, null)
        workouts.setDone(warmup, NOW - DAY_MS)
        workouts.finish(earlier, NOW - DAY_MS + 1)

        val id = workouts.start(null, "Today", NOW)
        val entryId = workouts.addExercise(id, bench, NOW)
        val normal = workouts.setsOf(id, entryId).single() // the earlier warm-up is not counted
        val first = workouts.addSet(entryId, SetType.WARMUP, NOW)
        val second = workouts.addSet(entryId, SetType.WARMUP, NOW)

        val sets = workouts.setsOf(id, entryId)
        assertEquals(listOf(first to 0, second to 1, normal.id to 2), sets.map { it.id to it.position })
        assertEquals(listOf(SetType.WARMUP, SetType.WARMUP, SetType.NORMAL), sets.map { it.type })
        assertEquals(listOf<Pair<Double?, Int?>>(20.0 to 12, 20.0 to 12, 60.0 to 5), values(id, entryId))
    }

    @Test
    fun setTypeKeepsPositions() = runTest {
        val id = workouts.start(null, "Today", NOW)
        val entryId = workouts.addExercise(id, exercise("Bench"), NOW)
        val before = workouts.setsOf(id, entryId)

        workouts.setType(before[1].id, SetType.WARMUP)

        assertEquals(
            listOf(before[0], before[1].copy(type = SetType.WARMUP), before[2]),
            workouts.setsOf(id, entryId),
        )
    }

    @Test
    fun removeExerciseAndNotes() = runTest {
        val id = workouts.start(null, "Today", NOW)
        val first = workouts.addExercise(id, exercise("Bench"), NOW)
        val second = workouts.addExercise(id, exercise("Squat"), NOW)

        workouts.removeExercise(first)
        workouts.setNote(second, "slow")
        workouts.setWorkoutNote(id, "tired")

        val workout = workouts.get(id)!!
        assertEquals("tired", workout.workout.note)
        assertEquals(listOf(second to "slow"), workout.exercises.map { it.entry.id to it.entry.note })
        assertEquals(3, workout.exercises.single().sets.size)
    }

    @Test
    fun summariesAreNewestFirstAndCountOnlyLiftedVolume() = runTest {
        val bench = exercise("Bench")
        val dips = exercise("Dips", SetKind.BODYWEIGHT_REPS)
        val pullUps = exercise("Pull-ups", SetKind.ASSISTED)
        val older = workouts.logSession(bench, NOW - DAY_MS, 50.0 to 10)
        val newer = workouts.start(null, "Mixed", NOW)
        workouts.logExercise(newer, bench, NOW, 60.0 to 5, 62.5 to 4)
        workouts.logExercise(newer, dips, NOW, 10.0 to 8)
        workouts.logExercise(newer, pullUps, NOW, 20.0 to 6)
        assertEquals(listOf(older), workouts.observeFinished().first().map { it.id })
        workouts.finish(newer, NOW + 7)

        assertEquals(
            listOf(
                WorkoutSummary(newer, "Mixed", NOW, NOW + 7, 550.0, 4, 3, "APP"),
                WorkoutSummary(older, "Session", NOW - DAY_MS - 1_000, NOW - DAY_MS, 500.0, 1, 1, "APP"),
            ),
            workouts.observeFinished().first(),
        )
    }

    @Test
    fun summaryIgnoresWarmups() = runTest {
        val id = workouts.start(null, "Today", NOW)
        val entryId = workouts.logExercise(id, exercise("Bench"), NOW, 60.0 to 5, 62.5 to 4)
        val warmup = workouts.addSet(entryId, SetType.WARMUP, NOW)
        workouts.updateSet(warmup, 20.0, 10, null)
        workouts.setDone(warmup, NOW)

        assertEquals(3, workouts.finish(id, NOW + 1))

        val summary = workouts.observeFinished().first().single()
        assertEquals(2, summary.doneSets)
        assertEquals(550.0, summary.volumeKg, 0.0)
        assertEquals(1, summary.exerciseCount)
    }

    @Test
    fun aWorkoutWithOnlyATickedWarmupCanBeFinished() = runTest {
        val id = workouts.start(null, "Today", NOW)
        val entryId = workouts.addExercise(id, exercise("Bench"), NOW)
        val warmup = workouts.addSet(entryId, SetType.WARMUP, NOW)
        workouts.updateSet(warmup, 20.0, 10, null)
        workouts.setDone(warmup, NOW)

        assertEquals(1, workouts.finish(id, NOW + 1))

        assertEquals(WorkoutStatus.FINISHED, workouts.get(id)!!.workout.status)
        assertEquals(listOf(warmup), workouts.setsOf(id, entryId).map { it.id })
        val summary = workouts.observeFinished().first().single()
        assertEquals(0, summary.doneSets)
        assertEquals(0.0, summary.volumeKg, 0.0)
        assertEquals(1, summary.exerciseCount)
    }

    private suspend fun exercise(name: String, kind: SetKind = SetKind.WEIGHT_REPS) =
        exercises.createCustom(name, MuscleGroup.CHEST, kind)

    private suspend fun values(workoutId: Long, entryId: Long): List<Pair<Double?, Int?>> =
        workouts.setsOf(workoutId, entryId).map { it.weightKg to it.reps }

    private fun normal(kg: Double, reps: Int) =
        LoggedSet(SetType.NORMAL, SetPerf(SetKind.WEIGHT_REPS, kg, reps))

    /** Rows of workout, workout_exercise and set_entry, orphans included. */
    private fun rowCounts(): List<Int> = listOf("workout", "workout_exercise", "set_entry").map { table ->
        db.openHelper.readableDatabase.query("SELECT COUNT(*) FROM $table").use {
            it.moveToFirst()
            it.getInt(0)
        }
    }

    private suspend fun assertRejected(insert: suspend () -> Unit) {
        try {
            insert()
        } catch (_: SQLiteConstraintException) {
            return
        }
        fail("a row with a missing parent was accepted")
    }

    private fun openFile(file: File): AppDatabase =
        Room.databaseBuilder(targetContext(), AppDatabase::class.java, file.absolutePath).build()
}
