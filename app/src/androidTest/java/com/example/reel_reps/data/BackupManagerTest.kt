package com.example.reel_reps.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.reel_reps.core.backup.Backup
import com.example.reel_reps.core.backup.BackupExercise
import com.example.reel_reps.core.backup.BackupExerciseSettings
import com.example.reel_reps.core.backup.BackupFormatException
import com.example.reel_reps.core.backup.BackupJson
import com.example.reel_reps.core.backup.BackupMeasurement
import com.example.reel_reps.core.backup.BackupRoutine
import com.example.reel_reps.core.backup.BackupRoutineExercise
import com.example.reel_reps.core.backup.BackupWorkout
import com.example.reel_reps.core.backup.BackupWorkoutExercise
import com.example.reel_reps.core.backup.BackupWorkoutStatus
import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.core.logging.SetType
import com.example.reel_reps.data.db.AppDatabase
import com.example.reel_reps.data.db.ExerciseEntity
import com.example.reel_reps.data.db.MeasurementEntity
import com.example.reel_reps.data.db.MetaEntity
import com.example.reel_reps.data.db.RoutineWithExercises
import com.example.reel_reps.data.db.SetEntryEntity
import com.example.reel_reps.data.db.WorkoutEntity
import com.example.reel_reps.data.db.WorkoutExerciseEntity
import com.example.reel_reps.data.db.WorkoutSource
import com.example.reel_reps.data.db.WorkoutStatus
import com.example.reel_reps.data.db.WorkoutWithExercises
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BackupManagerTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val opened = mutableListOf<AppDatabase>()
    private lateinit var app: App

    /** One installation of the app, with a small bundled library. */
    private inner class App {
        val db = inMemoryDatabase().also { opened += it }
        val writes = WriteQueue(scope)
        val exercises = ExerciseRepository(db)
        val routines = RoutineRepository(db)
        val workouts = WorkoutRepository(db)
        val measurements = MeasurementRepository(db)
        val backups = BackupManager(db, writes) { NOW }

        suspend fun seeded() = apply {
            db.exerciseDao().insertOrIgnore(
                listOf("squat", "bench", "plank").map {
                    ExerciseEntity(it, "Bundled $it", MuscleGroup.LEGS, "barbell", SetKind.WEIGHT_REPS, listOf("Stand"))
                },
            )
            db.metaDao().put(MetaEntity("library_version", "installed"))
        }

        suspend fun export(): String = ByteArrayOutputStream().also { backups.export(it) }.toString("UTF-8")

        suspend fun restore(text: String): RestoreResult = backups.restore(ByteArrayInputStream(text.toByteArray()))

        suspend fun inspect(text: String): BackupSummary = backups.inspect(ByteArrayInputStream(text.toByteArray()))
    }

    @Before
    fun setUp() {
        app = App()
    }

    @After
    fun tearDown() {
        scope.cancel()
        opened.forEach { it.close() }
    }

    @Test
    fun exportThenRestoreIntoAnEmptyDatabaseGivesTheSameData() = runTest {
        app.seeded()
        app.fill()
        val text = app.export()
        val other = App().seeded()

        val result = other.restore(text)

        assertEquals(RestoreResult(customExercises = 2, routines = 2, workouts = 3, sets = 5, measurements = 2), result)
        assertEquals(app.contents(), other.contents())
        assertEquals(listOf("Pull", "Push"), other.contents().routines.map { it.routine.name })
        // The number of the routine Pull, which is first in the list.
        assertEquals(0L, other.contents().workouts.last().workout.routineId)
    }

    @Test
    fun anEmptyBackupRestoresToAnEmptyApp() = runTest {
        app.seeded()
        val empty = app.contents()
        val text = app.export()
        app.fill()

        assertEquals(BackupSummary(NOW, 0, 0, 0, 0, 0, hasWorkoutInProgress = false), app.inspect(text))
        assertEquals(RestoreResult(0, 0, 0, 0, 0), app.restore(text))
        assertEquals(empty, app.contents())
    }

    @Test
    fun inspectTellsWhatIsInTheFileAndWritesNothing() = runTest {
        app.seeded()
        app.fill()
        val text = app.export()
        val other = App().seeded()
        val before = other.contents()

        assertEquals(
            BackupSummary(
                createdAtMs = NOW, customExercises = 2, routines = 2, workouts = 3, sets = 5, measurements = 2,
                hasWorkoutInProgress = true,
            ),
            other.inspect(text),
        )
        assertEquals(before, other.contents())
    }

    @Test
    fun theFileKeepsOrderAndNotPositions() = runTest {
        app.seeded()
        val workoutId = app.db.workoutDao().insert(WorkoutEntity(title = "Gaps", startedAtMs = NOW))
        // Rows are stored in another order than their positions say, and the positions have gaps.
        listOf("bench" to 7, "squat" to 2).forEach { (exercise, position) ->
            val id = app.db.workoutDao().insertExercise(
                WorkoutExerciseEntity(workoutId = workoutId, exerciseId = exercise, position = position),
            )
            app.db.workoutDao().insertSets(
                listOf(SetEntryEntity(workoutExerciseId = id, position = 9, reps = 2), SetEntryEntity(workoutExerciseId = id, position = 4, reps = 1)),
            )
        }

        app.restore(app.export())

        val exercises = app.workouts.all().single().exercises
        assertEquals(listOf("squat" to 0, "bench" to 1), exercises.map { it.entry.exerciseId to it.entry.position })
        exercises.forEach { exercise ->
            assertEquals(listOf(1 to 0, 2 to 1), exercise.sets.map { it.reps to it.position })
        }
    }

    @Test
    fun restoreReplacesExistingData() = runTest {
        app.seeded()
        app.exercises.setSettingsNote("squat", "from the backup")
        app.workouts.logSession("squat", NOW, 100.0 to 5)
        val text = app.export()
        val before = app.contents()

        app.fill()
        app.exercises.setSettingsNote("squat", "newer")
        app.restore(text)

        assertEquals(before, app.contents())
        assertEquals(1, app.workouts.all().size)
        assertNull(app.workouts.observeInProgress().first())
        assertEquals(emptyList<Any>(), app.routines.observeAll().first())
        assertEquals(emptyList<Any>(), app.measurements.observe("weight_kg").first())
        // The bundled library stays, and settings that are not in the file go back to their defaults.
        assertEquals(listOf("bench", "plank", "squat"), app.exercises.observe("", null).first().map { it.id })
        assertEquals("from the backup", app.exercises.get("squat")!!.settingsNote)
        assertEquals("" to 180, app.exercises.get("bench")!!.let { it.settingsNote to it.restSec })
    }

    @Test
    fun aRefusedFileLeavesTheDatabaseUntouched() = runTest {
        app.seeded()
        app.fill()
        val before = app.export()
        val ids = app.workouts.all().map { it.workout.id }

        val finished = BackupWorkout(title = "W", endedAtMs = 1, status = BackupWorkoutStatus.FINISHED)
        val refused = mapOf(
            "cut short" to before.take(before.length / 2),
            "format 2" to """{"format": 2}""",
            "squat" to json(Backup(exercises = listOf(custom("squat")))),
            "twice" to json(Backup(exercises = listOf(custom("twice"), custom("twice")))),
            "routines" to json(Backup(routines = listOf(BackupRoutine(1), BackupRoutine(1)))),
            "routine 5" to json(Backup(workouts = listOf(finished.copy(routineId = 5)))),
            "no end time" to json(Backup(workouts = listOf(finished.copy(endedAtMs = null)))),
            "in progress" to json(Backup(workouts = listOf(BackupWorkout(), BackupWorkout()))),
            "import" to json(Backup(workouts = listOf(finished.copy(importKey = "k"), finished.copy(importKey = "k")))),
            "measurements" to json(Backup(measurements = List(2) { BackupMeasurement(NOW, "waist_cm", 80.0 + it) })),
            "workouts" to """{"format": 1}""",
            "lacks routines" to JsonObject(Json.parseToJsonElement(before).jsonObject - "routines").toString(),
        )
        for ((reason, text) in refused) {
            val message = app.refusalOf(text)
            assertTrue("$reason: $message", message.contains(reason))
        }
        assertEquals(before, app.export())
        assertEquals(ids, app.workouts.all().map { it.workout.id })
    }

    @Test
    fun aFileThatIsNotUtf8IsRefused() = runTest {
        app.seeded()
        app.fill()
        val before = app.contents()

        // The same text, but with its letters written the way of ISO 8859-1.
        val bytes = json(Backup(routines = listOf(BackupRoutine(1, "Brez te\u00e7ave")))).toByteArray(Charsets.ISO_8859_1)

        val message = app.refusalOf(bytes)
        assertTrue(message, message.contains("not text"))
        assertEquals(before, app.contents())
    }

    @Test
    fun anExerciseThatIsNowhereRefusesTheFileByName() = runTest {
        app.seeded()
        app.fill()
        val before = app.export()

        val inRoutine = BackupRoutine(1, "Pull", listOf(BackupRoutineExercise("ghost_a")))
        val inWorkout = BackupWorkout(exercises = listOf(BackupWorkoutExercise("ghost_b")))
        assertTrue("ghost_a" in app.refusalOf(json(Backup(routines = listOf(inRoutine)))))
        assertTrue("ghost_b" in app.refusalOf(json(Backup(workouts = listOf(inWorkout)))))
        assertTrue(
            "ghost_c" in app.refusalOf(json(Backup(exerciseSettings = listOf(BackupExerciseSettings("ghost_c", "note"))))),
        )
        // A custom exercise of this installation does not count: the restore would remove it.
        val own = app.exercises.observe("", null).first().single { it.isCustom }.id
        assertTrue(
            own in app.refusalOf(json(Backup(routines = listOf(BackupRoutine(1, "", listOf(BackupRoutineExercise(own))))))),
        )
        assertEquals(before, app.export())
    }

    @Test
    fun aFailureWhileWritingChangesNothing() = runTest {
        app.seeded()
        app.fill()
        val before = app.export()
        app.db.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER fail_last BEFORE INSERT ON measurement BEGIN SELECT RAISE(ABORT, 'disk full'); END",
        )

        var failed = false
        try {
            app.restore(before)
        } catch (_: Exception) {
            failed = true
        }

        assertTrue(failed)
        assertEquals(before, app.export())
    }

    @Test
    fun bundledLibraryIsNotInTheFile() = runTest {
        app.seeded()
        val custom = app.fill()

        val text = app.export()

        val backup = BackupJson.decode(text)
        assertEquals(setOf(custom, "custom_full"), backup.exercises.map { it.id }.toSet())
        assertEquals(NOW, backup.createdAtMs)
        assertFalse(text.contains("Bundled"))
    }

    @Test
    fun perExerciseSettingsSurvive() = runTest {
        app.seeded()
        val custom = app.exercises.createCustom("Rope Climb", MuscleGroup.BACK, SetKind.BODYWEIGHT_REPS)
        app.exercises.setSettingsNote("squat", "rack pin 7")
        app.exercises.setRestSec("bench", 0)
        app.exercises.setSettingsNote(custom, "blue rope")
        app.exercises.setRestSec(custom, 240)
        val text = app.export()
        assertEquals(setOf("squat", "bench", custom), BackupJson.decode(text).exerciseSettings.map { it.exerciseId }.toSet())

        val other = App().seeded()
        other.restore(text)

        for (id in listOf("squat", "bench", "plank", custom)) {
            assertEquals(app.exercises.get(id), other.exercises.get(id))
        }
    }

    @Test
    fun metaIsWrittenButNotRestored() = runTest {
        app.seeded()
        app.db.metaDao().put(MetaEntity("rest_timer", "17"))
        val text = app.export()
        assertEquals(mapOf("library_version" to "installed", "rest_timer" to "17"), BackupJson.decode(text).meta)

        val other = App().seeded()
        other.db.metaDao().put(MetaEntity("library_version", "newer"))
        other.restore(text)

        assertEquals("newer", other.db.metaDao().get("library_version"))
        assertNull(other.db.metaDao().get("rest_timer"))
    }

    @Test
    fun aTickAskedForBeforeTheExportIsInTheFile() = runTest {
        app.seeded()
        val setId = app.startWithOneSet()
        val gate = CompletableDeferred<Unit>()
        app.writes.add { gate.await() }
        app.writes.add { app.workouts.setDone(setId, NOW + 5) }

        val export = scope.async { app.export() }
        withContext(Dispatchers.Default) { delay(500) }
        gate.complete(Unit)

        val sets = BackupJson.decode(export.await()).workouts.single().exercises.single().sets
        assertEquals(listOf(NOW + 5), sets.map { it.doneAtMs })
    }

    @Test
    fun aRestoreWaitsItsTurnAndALateTickCannotReachARestoredSet() = runTest {
        app.seeded()
        val setId = app.startWithOneSet()
        val text = app.export()
        val gate = CompletableDeferred<Unit>()
        app.writes.add { gate.await() }

        val restore = scope.async { app.restore(text) }
        withContext(Dispatchers.Default) { delay(500) }
        assertEquals(setId, app.onlySet().id)
        gate.complete(Unit)
        restore.await()

        // The database never gives a row id twice, so the old id finds nothing.
        val restored = app.onlySet()
        assertNotEquals(setId, restored.id)
        assertFalse(app.workouts.setDone(setId, NOW + 5))
        assertNull(app.onlySet().doneAtMs)
        assertEquals(restored, app.onlySet())
    }

    /**
     * Fills every table, and returns the id of a custom exercise. Every field of every table differs
     * from its default somewhere, so that one missing from the file shows.
     */
    private suspend fun App.fill(): String {
        val custom = exercises.createCustom("Rope Climb 🎣", MuscleGroup.BACK, SetKind.BODYWEIGHT_REPS)
        exercises.setRestSec("bench", 90)
        db.exerciseDao().insertOrIgnore(
            listOf(
                ExerciseEntity(
                    id = "custom_full", name = "Dock \"Pull\" \\ \u010d\u0161\u017e", grp = MuscleGroup.CORE, equipment = "rope",
                    kind = SetKind.TIMED, instructions = listOf("Hold \"on\".", "Pull\nhard."), isCustom = true,
                    settingsNote = "Pin 4\nblue", restSec = 240, archived = true,
                ),
            ),
        )
        val push = routines.create("Push")
        val pull = routines.create("Pull")
        routines.setExercises(pull, listOf(custom to 1, "squat" to 4))
        routines.setExercises(push, listOf("bench" to 3))
        routines.reorder(listOf(pull, push))

        val hevy = db.workoutDao().insert(
            WorkoutEntity(
                title = "Old", startedAtMs = 1, endedAtMs = 9, note = "windy, \"gusts\"\r\n\u017eleb", status = WorkoutStatus.FINISHED,
                source = WorkoutSource.HEVY, importKey = "hevy:Old|1",
            ),
        )
        val plank = db.workoutDao().insertExercise(
            WorkoutExerciseEntity(workoutId = hevy, exerciseId = "plank", position = 0, note = "slow"),
        )
        db.workoutDao().insertSets(
            listOf(SetEntryEntity(workoutExerciseId = plank, position = 0, type = SetType.WARMUP, durationSec = 45, doneAtMs = 9)),
        )
        workouts.logSession("bench", NOW - DAY_MS, 60.0 to 8, 62.5 to 6)
        val current = workouts.start(null, "Today", NOW)
        db.openHelper.writableDatabase.execSQL("UPDATE workout SET routineId = $pull WHERE id = $current")
        val entry = workouts.logExercise(current, custom, NOW, 5.0 to 10)
        workouts.addSet(entry, SetType.NORMAL, NOW)

        measurements.upsert(NOW, "weight_kg", 80.5)
        measurements.upsert(NOW, "waist_cm", 85.0)
        return custom
    }

    /** Starts a workout with one set that is not done, and returns the set's id. */
    private suspend fun App.startWithOneSet(): Long {
        val entry = workouts.logExercise(workouts.start(null, "Today", NOW), "squat", NOW, 100.0 to 5)
        return onlySet().also { check(it.workoutExerciseId == entry) }.id.also { workouts.setDone(it, null) }
    }

    private suspend fun App.onlySet() = workouts.all().single().exercises.single().sets.single()

    private suspend fun App.refusalOf(text: String): String = refusalOf(text.toByteArray())

    /** What restoring the file is refused with. Looking into it has to be refused with the same. */
    private suspend fun App.refusalOf(file: ByteArray): String {
        val messages = listOf<suspend () -> Unit>(
            { backups.inspect(file.inputStream()) },
            { backups.restore(file.inputStream()) },
        ).map { read ->
            try {
                read()
                throw AssertionError("the file was not refused: ${file.decodeToString()}")
            } catch (e: BackupFormatException) {
                e.message!!
            }
        }
        assertEquals(messages[1], messages[0])
        return messages[1]
    }

    /** All that the owner has entered, in the order the app shows it. */
    private data class Contents(
        val exercises: List<ExerciseEntity>,
        val routines: List<RoutineWithExercises>,
        val workouts: List<WorkoutWithExercises>,
        val measurements: List<MeasurementEntity>,
    )

    /** The whole rows. Only generated ids are changed: a routine has its number in the list, the rest none. */
    private suspend fun App.contents(): Contents {
        val routines = routines.observeAll().first()
        val numbers = routines.withIndex().associate { (index, item) -> item.routine.id to index.toLong() }
        return Contents(
            exercises = db.exerciseDao().all(),
            routines = routines.map { item ->
                item.copy(
                    routine = item.routine.copy(id = numbers.getValue(item.routine.id)),
                    exercises = item.exercises.map { it.copy(entry = it.entry.copy(id = 0, routineId = 0)) },
                )
            },
            workouts = workouts.all().map { item ->
                item.copy(
                    workout = item.workout.copy(id = 0, routineId = item.workout.routineId?.let(numbers::getValue)),
                    exercises = item.exercises.map { exercise ->
                        exercise.copy(
                            entry = exercise.entry.copy(id = 0, workoutId = 0),
                            sets = exercise.sets.map { it.copy(id = 0, workoutExerciseId = 0) },
                        )
                    },
                )
            },
            measurements = db.measurementDao().all().map { it.copy(id = 0) },
        )
    }

    private fun json(backup: Backup) = BackupJson.encode(backup)

    private fun custom(id: String) = BackupExercise(id, "Custom", MuscleGroup.CORE)
}
