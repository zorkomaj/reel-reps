package com.example.reel_reps.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.reel_reps.AppContainer
import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.core.strong.StrongLayout
import com.example.reel_reps.data.db.AppDatabase
import com.example.reel_reps.data.db.ExerciseEntity
import com.example.reel_reps.data.db.SetEntryEntity
import com.example.reel_reps.data.db.WorkoutEntity
import com.example.reel_reps.data.db.WorkoutExerciseEntity
import com.example.reel_reps.data.db.WorkoutSource
import com.example.reel_reps.data.db.WorkoutStatus
import java.io.ByteArrayOutputStream
import java.time.ZoneOffset
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WorkoutExporterTest {
    private lateinit var db: AppDatabase
    private lateinit var workouts: WorkoutRepository
    private lateinit var exporter: WorkoutExporter

    @Before
    fun setUp() {
        db = inMemoryDatabase()
        workouts = WorkoutRepository(db)
        exporter = WorkoutExporter(workouts) { mapOf("Squat (Barbell)" to "squat") }
        runBlocking {
            db.exerciseDao().insertOrIgnore(
                listOf("squat", "bench").map {
                    ExerciseEntity(it, "Own $it", MuscleGroup.LEGS, "barbell", SetKind.WEIGHT_REPS)
                },
            )
        }
    }

    @After
    fun tearDown() = db.close()

    /** Day 1000 after 1970-01-01 is 1972-09-27. */
    @Test
    fun writesTheStrongFileInEitherLayout() = runTest {
        val id = workouts.start(null, "Legs", NOW)
        val squat = workouts.logExercise(id, "squat", NOW + 1, 100.0 to 5, 102.5 to 3)
        workouts.logExercise(id, "bench", NOW + 2, 60.0 to 8)
        workouts.setNote(squat, "deep; slow")
        workouts.setWorkoutNote(id, "windy")
        workouts.finish(id, NOW + 65 * 60_000)

        val (count, text) = export()
        assertEquals(1, count)
        assertEquals(
            """
            1972-09-27 00:00:00;"Legs";"Squat (Barbell)";1;100;kg;5;;;;0;"deep; slow";"windy";1h 5m
            1972-09-27 00:00:00;"Legs";"Squat (Barbell)";2;102.5;kg;3;;;;0;"deep; slow";"windy";1h 5m
            1972-09-27 00:00:00;"Legs";"Own bench";1;60;kg;8;;;;0;"";"windy";1h 5m
            """.trimIndent(),
            text.lines().drop(1).joinToString("\n").trimEnd(),
        )

        val comma = ByteArrayOutputStream()
        exporter.export(comma, null, true, StrongLayout.COMMA, ZoneOffset.UTC)
        assertTrue(comma.toString("UTF-8").startsWith("Date,Workout Name,Duration,"))
    }

    @Test
    fun onlyLoggedHereSkipsHevyImports() = runTest {
        finished("Imported", NOW, WorkoutSource.HEVY)
        finished("Logged", NOW + DAY_MS, WorkoutSource.APP)

        assertEquals(1 to listOf("Logged"), exportedTitles(onlyLoggedHere = true))
        assertEquals(2 to listOf("Imported", "Logged"), exportedTitles(onlyLoggedHere = false))
    }

    @Test
    fun fromDateFilters() = runTest {
        finished("Before", NOW - 1)
        finished("At", NOW)
        finished("After", NOW + 1)

        assertEquals(2 to listOf("At", "After"), exportedTitles(fromMs = NOW))
        assertEquals(3, exportedTitles(fromMs = null).first)
        val (count, text) = export(fromMs = NOW + 2)
        assertEquals(0, count)
        assertEquals("only the header", 1, text.trimEnd().lines().size)
    }

    @Test
    fun inProgressWorkoutIsNotExported() = runTest {
        finished("Done", NOW)
        workouts.logExercise(workouts.start(null, "Going on", NOW + 1), "squat", NOW + 1, 100.0 to 5)

        assertEquals(1 to listOf("Done"), exportedTitles())
    }

    @Test
    fun unTickedSetsAreNotExported() = runTest {
        val id = finished("Mixed", NOW)
        val (done, notDone) = 71 to 72
        addExercise(id, "squat", 1, SetEntryEntity(workoutExerciseId = 0, position = 0, weightKg = 1.0, reps = notDone))
        addExercise(
            id, "squat", 2,
            SetEntryEntity(workoutExerciseId = 0, position = 0, weightKg = 1.0, reps = notDone),
            SetEntryEntity(workoutExerciseId = 0, position = 1, weightKg = 1.0, reps = done, doneAtMs = NOW),
        )
        val nothingDone = db.workoutDao().insert(workout("Nothing done", NOW, WorkoutSource.APP))
        addExercise(nothingDone, "bench", 0, SetEntryEntity(workoutExerciseId = 0, position = 0, reps = notDone))

        val (count, text) = export()
        assertEquals(1, count)
        assertFalse(text, text.contains("Nothing done") || text.contains(";$notDone;"))
        // The set that is left is the first one of its exercise.
        assertTrue(text, text.contains("\"Squat (Barbell)\";1;1;kg;$done;"))
        assertEquals(2, text.trimEnd().lines().size - 1)
    }

    /** Through the app's own wiring: the shipped library and alias table, both ways. */
    @Test
    fun aHevyTitleComesBackUnderItsOwnName() = runTest {
        val container = AppContainer(targetContext(), "exporter-test.db")
        try {
            container.librarySeeder.seed()
            val csv = "title,start_time,end_time,description,exercise_title,exercise_notes,set_index,set_type," +
                "weight_kg,reps,distance_km,duration_seconds\n" +
                "Test Day,\"9 Nov 2026, 07:05\",\"9 Nov 2026, 08:00\",,Pull Up (Assisted),,0,normal,20,8,,"
            assertEquals(1, container.hevyImporter.import(csv, ZoneOffset.UTC, emptyMap()).setsAdded)
            assertEquals("rr_assisted_pull_up_machine", container.workouts.exercisesWithHistory().single())

            val out = ByteArrayOutputStream()
            container.workoutExporter.export(out, null, onlyLoggedHere = false, zone = ZoneOffset.UTC)
            assertTrue(out.toString("UTF-8").contains("\"Test Day\";\"Pull Up (Assisted)\";1;20;kg;8;"))
            val backup = ByteArrayOutputStream()
            container.backupManager.export(backup)
            assertEquals(1, container.backupManager.restore(backup.toByteArray().inputStream()).sets)
        } finally {
            container.applicationScope.cancel()
            container.database.close()
            targetContext().deleteDatabase("exporter-test.db")
        }
    }

    private suspend fun export(fromMs: Long? = null, onlyLoggedHere: Boolean = true): Pair<Int, String> {
        val out = ByteArrayOutputStream()
        val count = exporter.export(out, fromMs, onlyLoggedHere, zone = ZoneOffset.UTC)
        return count to out.toString("UTF-8")
    }

    private suspend fun exportedTitles(fromMs: Long? = null, onlyLoggedHere: Boolean = true): Pair<Int, List<String>> {
        val (count, text) = export(fromMs, onlyLoggedHere)
        return count to text.trimEnd().lines().drop(1).map { it.split(";")[1].trim('"') }
    }

    /** A finished workout with one done set. */
    private suspend fun finished(title: String, atMs: Long, source: WorkoutSource = WorkoutSource.APP): Long {
        val id = db.workoutDao().insert(workout(title, atMs, source))
        addExercise(id, "bench", 0, SetEntryEntity(workoutExerciseId = 0, position = 0, weightKg = 60.0, reps = 8, doneAtMs = atMs))
        return id
    }

    private fun workout(title: String, atMs: Long, source: WorkoutSource) = WorkoutEntity(
        title = title, startedAtMs = atMs, endedAtMs = atMs + 60_000, status = WorkoutStatus.FINISHED, source = source,
    )

    private suspend fun addExercise(workoutId: Long, exerciseId: String, position: Int, vararg sets: SetEntryEntity) {
        val id = db.workoutDao().insertExercise(
            WorkoutExerciseEntity(workoutId = workoutId, exerciseId = exerciseId, position = position),
        )
        db.workoutDao().insertSets(sets.map { it.copy(workoutExerciseId = id) })
    }
}
