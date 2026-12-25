package com.example.reel_reps.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.data.db.AppDatabase
import com.example.reel_reps.data.db.ExerciseEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExerciseRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var exercises: ExerciseRepository

    @Before
    fun setUp() {
        db = inMemoryDatabase()
        exercises = ExerciseRepository(db)
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun observeFiltersByNameAndGroupAndHidesArchived() = runTest {
        exercises.createCustom("incline Press", MuscleGroup.CHEST, SetKind.WEIGHT_REPS)
        exercises.createCustom("Bench Press", MuscleGroup.CHEST, SetKind.WEIGHT_REPS)
        exercises.createCustom("Leg Press", MuscleGroup.LEGS, SetKind.WEIGHT_REPS)
        exercises.createCustom("100% Curl", MuscleGroup.ARMS, SetKind.WEIGHT_REPS)
        db.exerciseDao().insertOrIgnore(
            listOf(ExerciseEntity("old", "Old Press", MuscleGroup.CHEST, null, SetKind.WEIGHT_REPS, archived = true)),
        )

        assertEquals(listOf("Bench Press", "incline Press", "Leg Press"), names("PRESS", null))
        assertEquals(listOf("Bench Press", "incline Press"), names("press", MuscleGroup.CHEST))
        assertEquals(listOf("100% Curl"), names("%", null))
        assertEquals(4, names("", null).size)
    }

    @Test
    fun customExerciseHasDefaults() = runTest {
        val id = exercises.createCustom("Rope Climb", MuscleGroup.BACK, SetKind.BODYWEIGHT_REPS)

        assertTrue(id, id.startsWith("custom_"))
        assertEquals(
            ExerciseEntity(
                id = id,
                name = "Rope Climb",
                grp = MuscleGroup.BACK,
                equipment = null,
                kind = SetKind.BODYWEIGHT_REPS,
                instructions = emptyList(),
                isCustom = true,
                settingsNote = "",
                restSec = 180,
                archived = false,
            ),
            exercises.get(id),
        )
    }

    @Test
    fun lastUsedComesFirstThenTheRestByName() = runTest {
        val curl = exercises.createCustom("curl", MuscleGroup.ARMS, SetKind.WEIGHT_REPS)
        val squat = exercises.createCustom("Squat", MuscleGroup.LEGS, SetKind.WEIGHT_REPS)
        for (name in listOf("Dip", "bench", "Crunch")) exercises.createCustom(name, MuscleGroup.CORE, SetKind.TIMED)
        db.exerciseDao().insertOrIgnore(
            listOf(ExerciseEntity("old", "Old Press", MuscleGroup.CHEST, null, SetKind.WEIGHT_REPS, archived = true)),
        )
        val workouts = WorkoutRepository(db)
        workouts.logSession(curl, NOW - 3 * DAY_MS, 10.0 to 10)
        workouts.logSession(squat, NOW - 2 * DAY_MS, 80.0 to 10)
        workouts.logSession(curl, NOW - DAY_MS, 10.0 to 10)

        val listed = exercises.observeByLastUse().first()
        assertEquals(listOf("curl", "Squat", "bench", "Crunch", "Dip"), listed.map { it.name })
        assertEquals(listOf(true, true, false, false, false), listed.map { it.lastDoneAtMs != null })
    }

    @Test
    fun settingsAreSavedTogetherOrNotAtAll() = runTest {
        val id = exercises.createCustom("Bench", MuscleGroup.CHEST, SetKind.WEIGHT_REPS)
        exercises.setSettings(id, 90, "Seat 4")
        assertEquals(90 to "Seat 4", exercises.get(id)!!.let { it.restSec to it.settingsNote })
        db.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER fail BEFORE UPDATE OF settingsNote ON exercise BEGIN SELECT RAISE(ABORT, 'no'); END",
        )
        assertTrue(runCatching { exercises.setSettings(id, 60, "Seat 5") }.isFailure)
        assertEquals(90 to "Seat 4", exercises.get(id)!!.let { it.restSec to it.settingsNote })
    }

    private suspend fun names(query: String, group: MuscleGroup?) =
        exercises.observe(query, group).first().map { it.name }
}
