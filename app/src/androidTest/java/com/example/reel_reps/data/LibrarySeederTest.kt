package com.example.reel_reps.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.data.db.AppDatabase
import com.example.reel_reps.data.db.ExerciseEntity
import java.io.IOException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LibrarySeederTest {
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
    fun seedsAtLeast600() = runTest {
        realSeeder().seed()

        val all = allExercises()
        assertTrue("only ${all.size}", all.size >= 600)
        assertTrue(all.none { it.isCustom || it.archived })
        assertTrue(all.all { it.restSec == 180 && it.settingsNote.isEmpty() })
        assertTrue(all.any { it.instructions.size > 1 })
    }

    @Test
    fun seedingTwiceDoesNotDuplicate() = runTest {
        realSeeder().seed()
        val first = allExercises()
        realSeeder().seed()
        assertEquals(first, allExercises())

        seeder(entry("squat", "Squat")).seed()
        seeder(entry("squat", "Squat, renamed")).seed()
        assertEquals(1, allExercises().count { it.id == "squat" })
        assertEquals(first.size + 1, allExercises().size)
    }

    @Test
    fun reseedKeepsSettingsNoteAndRestSec() = runTest {
        seeder(entry("squat", "Squat")).seed()
        exercises.setSettingsNote("squat", "rack pin 7")
        exercises.setRestSec("squat", 240)

        seeder(entry("squat", "Back Squat", "CORE", "machine", "TIMED", "Stand", "Say \"up\"")).seed()

        assertEquals(
            ExerciseEntity(
                id = "squat",
                name = "Back Squat",
                grp = MuscleGroup.CORE,
                equipment = "machine",
                kind = SetKind.TIMED,
                instructions = listOf("Stand", "Say \"up\""),
                isCustom = false,
                settingsNote = "rack pin 7",
                restSec = 240,
                archived = false,
            ),
            exercises.get("squat"),
        )
    }

    @Test
    fun customExercisesSurviveReseed() = runTest {
        seeder(entry("squat", "Squat")).seed()
        val id = exercises.createCustom("Rope Climb", MuscleGroup.BACK, SetKind.BODYWEIGHT_REPS)
        val custom = exercises.get(id)

        // The second asset lacks "squat" and, against all odds, carries the custom exercise's id.
        seeder(entry("lunge", "Lunge"), entry(id, "Overwritten")).seed()

        assertEquals(custom, exercises.get(id))
        assertEquals(setOf("squat", "lunge", id), allExercises().map { it.id }.toSet())
    }

    @Test
    fun aFailedSeedChangesNothingAndTheNextOneWorks() = runTest {
        seeder(entry("squat", "Squat")).seed()
        val before = allExercises()

        assertSeedFails(LibrarySeeder(db) { throw IOException("unreadable") })
        assertEquals(before, allExercises())

        // Fails inside the transaction, after the new rows were written and before the stamp was.
        db.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER fail_stamp BEFORE INSERT ON meta BEGIN SELECT RAISE(ABORT, 'disk full'); END",
        )
        val next = seeder(entry("squat", "Back Squat"), entry("lunge", "Lunge"))
        assertSeedFails(next)
        assertEquals(before, allExercises())

        db.openHelper.writableDatabase.execSQL("DROP TRIGGER fail_stamp")
        next.seed()
        assertEquals(listOf("Back Squat", "Lunge"), allExercises().map { it.name })
    }

    private suspend fun allExercises() = exercises.observe("", null).first()

    private suspend fun assertSeedFails(seeder: LibrarySeeder) {
        try {
            seeder.seed()
        } catch (_: Exception) {
            return
        }
        fail("the failure was hidden from the caller")
    }

    private fun realSeeder() =
        LibrarySeeder(db) { targetContext().assets.open("exercises.json").use { it.readBytes() } }

    private fun seeder(vararg entries: String) =
        LibrarySeeder(db) { entries.joinToString(",", "[", "]").toByteArray() }

    private fun entry(
        id: String,
        name: String,
        group: String = "LEGS",
        equipment: String = "barbell",
        kind: String = "WEIGHT_REPS",
        vararg instructions: String,
    ): String {
        val steps = instructions.joinToString(",") { "\"" + it.replace("\"", "\\\"") + "\"" }
        return """{"id":"$id","name":"$name","group":"$group","equipment":"$equipment","kind":"$kind","instructions":[$steps]}"""
    }
}
