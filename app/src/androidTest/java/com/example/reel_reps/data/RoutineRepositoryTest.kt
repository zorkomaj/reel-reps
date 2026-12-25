package com.example.reel_reps.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.core.logging.SetType
import com.example.reel_reps.data.db.AppDatabase
import com.example.reel_reps.data.db.RoutineWithExercises
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoutineRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var routines: RoutineRepository
    private lateinit var workouts: WorkoutRepository
    private lateinit var exercises: ExerciseRepository

    @Before
    fun setUp() {
        db = inMemoryDatabase()
        routines = RoutineRepository(db)
        workouts = WorkoutRepository(db)
        exercises = ExerciseRepository(db)
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun createEditReorderDuplicateDelete() = runTest {
        val bench = exercises.createCustom("Bench", MuscleGroup.CHEST, SetKind.WEIGHT_REPS)
        val squat = exercises.createCustom("Squat", MuscleGroup.LEGS, SetKind.WEIGHT_REPS)
        val push = routines.create("Push")
        val legs = routines.create("Leg day")
        assertEquals(listOf("Push", "Leg day"), names())

        routines.rename(legs, "Legs")
        routines.setExercises(push, listOf(bench to 4, squat to 2))
        assertEquals(listOf(bench to 4, squat to 2), content(push))
        routines.setExercises(push, listOf(squat to 5, bench to 3))
        assertEquals(listOf(squat to 5, bench to 3), content(push))

        routines.reorder(listOf(legs, push))
        assertEquals(listOf("Legs", "Push"), names())

        val copy = routines.duplicate(push)
        assertEquals(listOf(legs, push, copy), all().map { it.routine.id })
        assertEquals(listOf(squat to 5, bench to 3), content(copy))

        val workoutId = workouts.start(push, "Push", NOW)
        routines.delete(push)
        assertEquals(listOf(legs, copy), all().map { it.routine.id })
        assertEquals(listOf(squat to 5, bench to 3), content(copy))
        assertEquals(2, workouts.get(workoutId)!!.exercises.size)
        assertNull(workouts.get(workoutId)!!.workout.routineId)
    }

    @Test
    fun createFromWorkoutCopiesExercisesAndSetCounts() = runTest {
        val bench = exercises.createCustom("Bench", MuscleGroup.CHEST, SetKind.WEIGHT_REPS)
        val squat = exercises.createCustom("Squat", MuscleGroup.LEGS, SetKind.WEIGHT_REPS)
        val workoutId = workouts.start(null, "Free", NOW)
        workouts.logExercise(workoutId, squat, NOW, 100.0 to 5, 100.0 to 5)
        val benchEntry = workouts.logExercise(workoutId, bench, NOW, 60.0 to 8, 60.0 to 8, 60.0 to 7, 60.0 to 6)
        workouts.setDone(workouts.addSet(benchEntry, SetType.WARMUP, NOW), NOW)
        workouts.finish(workoutId, NOW + 1)

        val routineId = routines.createFromWorkout(workoutId, "Saved")

        assertEquals("Saved", all().single().routine.name)
        assertEquals(listOf(squat to 2, bench to 4), content(routineId))
    }

    @Test
    fun aCopysNameStaysWithinTheLimit() = runTest {
        routines.duplicate(routines.create("Push day at the gym"))
        assertEquals("Push day at t (copy)", names().last())
        assertEquals(RoutineRepository.MAX_NAME_LENGTH, names().last().length)
        routines.duplicate(routines.create("Legs"))
        assertEquals("Legs (copy)", names().last())
    }

    private suspend fun all(): List<RoutineWithExercises> = routines.observeAll().first()

    private suspend fun names() = all().map { it.routine.name }

    private suspend fun content(id: Long) =
        all().single { it.routine.id == id }.exercises.map { it.exercise.id to it.entry.targetSets }
}
