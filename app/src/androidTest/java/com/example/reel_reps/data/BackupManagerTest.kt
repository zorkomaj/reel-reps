package com.example.reel_reps.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.reel_reps.core.backup.Backup
import com.example.reel_reps.core.backup.BackupCast
import com.example.reel_reps.core.backup.BackupExercise
import com.example.reel_reps.core.backup.BackupExerciseSettings
import com.example.reel_reps.core.backup.BackupFish
import com.example.reel_reps.core.backup.BackupFormatException
import com.example.reel_reps.core.backup.BackupJson
import com.example.reel_reps.core.backup.BackupMeasurement
import com.example.reel_reps.core.backup.BackupRoutine
import com.example.reel_reps.core.backup.BackupRoutineExercise
import com.example.reel_reps.core.backup.BackupSet
import com.example.reel_reps.core.backup.BackupStepDay
import com.example.reel_reps.core.backup.BackupTankPlace
import com.example.reel_reps.core.backup.BackupWorkout
import com.example.reel_reps.core.backup.BackupWorkoutExercise
import com.example.reel_reps.core.backup.BackupWorkoutStatus
import com.example.reel_reps.core.game.CastResult
import com.example.reel_reps.core.game.CastSource
import com.example.reel_reps.core.game.CastState
import com.example.reel_reps.core.game.Water
import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.Outcome
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.core.logging.SetType
import com.example.reel_reps.data.db.AppDatabase
import com.example.reel_reps.data.db.ExerciseEntity
import com.example.reel_reps.data.db.FishCatchEntity
import com.example.reel_reps.data.db.GameCastEntity
import com.example.reel_reps.data.db.GameMeta
import com.example.reel_reps.data.db.MeasurementEntity
import com.example.reel_reps.data.db.MetaEntity
import com.example.reel_reps.data.db.RoutineWithExercises
import com.example.reel_reps.data.db.SetEntryEntity
import com.example.reel_reps.data.db.StepDayEntity
import com.example.reel_reps.data.db.TankPlaceEntity
import com.example.reel_reps.data.db.WorkoutEntity
import com.example.reel_reps.data.db.WorkoutExerciseEntity
import com.example.reel_reps.data.db.WorkoutSource
import com.example.reel_reps.data.db.WorkoutStatus
import com.example.reel_reps.data.db.WorkoutWithExercises
import com.example.reel_reps.data.game.GameWriter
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
import kotlinx.serialization.json.JsonPrimitive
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

        assertEquals(
            RestoreResult(customExercises = 2, routines = 2, workouts = 3, sets = 5, measurements = 2, fish = 3, hasGame = true),
            result,
        )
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

        assertEquals(
            BackupSummary(NOW, 0, 0, 0, 0, 0, hasWorkoutInProgress = false, fish = 0, hasGame = true),
            app.inspect(text),
        )
        assertEquals(RestoreResult(0, 0, 0, 0, 0, fish = 0, hasGame = true), app.restore(text))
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
                hasWorkoutInProgress = true, fish = 3, hasGame = true,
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
        val oneSet = BackupWorkout(exercises = listOf(BackupWorkoutExercise("squat", sets = listOf(BackupSet()))))
        val fish = BackupFish(
            order = 1, speciesId = "a", water = Water.LAKE, source = CastSource.SET, lengthMm = 1, shiny = false,
            trophy = false, fullRest = false, atMs = 1, epochDay = 1,
        )
        val refused = mapOf(
            "cut short" to before.take(before.length / 2),
            "format 3" to """{"format": 3}""",
            "squat" to json(Backup(exercises = listOf(custom("squat")))),
            "twice" to json(Backup(exercises = listOf(custom("twice"), custom("twice")))),
            "routines" to json(Backup(routines = listOf(BackupRoutine(1), BackupRoutine(1)))),
            "routine 5" to json(Backup(workouts = listOf(finished.copy(routineId = 5)))),
            "no end time" to json(Backup(workouts = listOf(finished.copy(endedAtMs = null)))),
            "in progress" to json(Backup(workouts = listOf(BackupWorkout(), BackupWorkout()))),
            "import" to json(Backup(workouts = listOf(finished.copy(importKey = "k"), finished.copy(importKey = "k")))),
            "measurements" to json(Backup(measurements = List(2) { BackupMeasurement(NOW, "waist_cm", 80.0 + it) })),
            "workouts" to """{"format": 1}""",
            "lacks casts, stepDays, tank" to JsonObject(
                Json.parseToJsonElement(before).jsonObject - setOf("casts", "stepDays", "tank"),
            ).toString(),
            "number 4" to json(Backup(casts = listOf(cast(4), cast(4)))),
            "the same set" to json(
                Backup(workouts = listOf(oneSet), casts = listOf(cast(1, 0, 0, 0), cast(2, 0, 0, 0))),
            ),
            "steps of a day" to json(Backup(stepDays = List(2) { BackupStepDay(5, it, true, 0, 0, 0) })),
            "aquarium has no fish" to json(Backup(casts = listOf(cast(1)), tank = listOf(BackupTankPlace(0, 1)))),
            "same place in the aquarium" to json(
                Backup(casts = listOf(cast(1, fish = fish), cast(2, fish = fish)), tank = List(2) { BackupTankPlace(3, it + 1L) }),
            ),
            "aquarium twice" to json(
                Backup(casts = listOf(cast(1, fish = fish)), tank = List(2) { BackupTankPlace(it, 1) }),
            ),
            "lacks routines" to JsonObject(Json.parseToJsonElement(before).jsonObject - "routines").toString(),
        )
        for ((reason, text) in refused) {
            val message = app.refusalOf(text)
            assertTrue("$reason: $message", message.contains(reason))
        }
        assertEquals(before, app.export())
        assertEquals(ids, app.workouts.all().map { it.workout.id })
    }

    /** Every way in which the place of a cast can be wrong. The last ones are right. */
    @Test
    fun aCastOfASetThatIsNotInTheFileIsRefused() = runTest {
        app.seeded()
        app.fill()
        val before = app.contents()
        val workout = BackupWorkout(exercises = listOf(BackupWorkoutExercise("squat", sets = listOf(BackupSet()))))
        fun file(cast: BackupCast) = json(Backup(workouts = listOf(workout), casts = listOf(cast)))

        val wrong = listOf(
            cast(1, 1), cast(1, -1), cast(1, 0, 1, 0), cast(1, 0, 0, 1), cast(1, 0, 0, -1),
            cast(1, 0, 0, null), cast(1, 0, null, 0), cast(1, null, 0, 0),
        )
        for (cast in wrong) {
            val message = app.refusalOf(file(cast))
            assertTrue("$cast: $message", "a cast belongs to a set or workout that is not in it" in message)
        }
        assertEquals(before, app.contents())
        for (cast in listOf(cast(1), cast(1, 0), cast(1, 0, 0, 0))) app.restore(file(cast))
        assertEquals(app.onlySet().id, app.db.gameBackupDao().casts().single().setId)
    }

    /**
     * A table that is added later fails here until it is in [fill], and with it in [contents], and so
     * in the round trip above.
     */
    @Test
    fun noTableIsForgotten() = runTest {
        app.seeded()
        app.fill()
        val internal = setOf("android_metadata", "room_master_table", "sqlite_sequence")
        val db = app.db.openHelper.writableDatabase
        val tables = db.query("SELECT name FROM sqlite_master WHERE type = 'table'").use { cursor ->
            buildSet { while (cursor.moveToNext()) add(cursor.getString(0)) }
        } - internal
        assertEquals(
            setOf(
                "exercise", "routine", "routine_exercise", "workout", "workout_exercise", "set_entry", "measurement", "meta",
                "game_cast", "fish_catch", "step_day", "tank_place",
            ),
            tables,
        )
        for (table in tables) {
            db.query("SELECT COUNT(*) FROM $table").use {
                it.moveToFirst()
                assertTrue("$table is empty", it.getInt(0) > 0)
            }
        }
    }

    /** Nothing is lost by going back and forth: the second file is the first one. */
    @Test
    fun aRestoredAppWritesTheSameFile() = runTest {
        app.seeded()
        app.fill()
        val text = app.export()
        val other = App().seeded()
        other.fill() // has a game of its own, which goes

        other.restore(text)

        // The routines have other ids, and nothing else may differ.
        fun String.withoutRoutineIds() = BackupJson.decode(this).let { backup ->
            backup.copy(
                routines = backup.routines.map { it.copy(id = 0) },
                workouts = backup.workouts.map { it.copy(routineId = it.routineId?.let { 0 }) },
            )
        }
        assertEquals(text.withoutRoutineIds(), other.export().withoutRoutineIds())
    }

    @Test
    fun theNextCastRollsTheSameDiceAfterARestore() = runTest {
        app.seeded()
        app.fill()
        val text = app.export()
        val other = App().seeded()
        other.db.metaDao().put(MetaEntity(GameMeta.SEED, "5"))
        other.restore(text)
        assertEquals(SEED, other.db.metaDao().get(GameMeta.SEED))
        assertEquals("990", other.db.metaDao().get(GameMeta.STEPS_SINCE))
        assertEquals(app.db.gameDao().nextSerial(), other.db.gameDao().nextSerial())
    }

    @Test
    fun aSeedThatIsNoNumberIsLeftOut() = runTest {
        app.seeded()
        app.fill()
        app.restore(json(Backup(meta = mapOf(GameMeta.SEED to "dice", GameMeta.STEPS_SINCE to "17"))))
        assertNull(app.db.metaDao().get(GameMeta.SEED))
        assertEquals("17", app.db.metaDao().get(GameMeta.STEPS_SINCE))
    }

    /** From before the game. Its casts, fish, steps and aquarium stay, but its sets are gone. */
    @Test
    fun aFileOfFormat1KeepsTheGame() = runTest {
        app.seeded()
        app.fill()
        val dao = app.db.gameBackupDao()
        val casts = dao.casts()
        val kept = listOf(dao.catches(), dao.stepDays(), dao.tank())
        assertTrue(casts.any { it.state == CastState.WAITING })

        val other = App().seeded()
        other.workouts.logSession("squat", NOW, 100.0 to 5)
        val whole = Json.parseToJsonElement(other.export()).jsonObject
        val text = JsonObject(
            whole - setOf("casts", "stepDays", "tank") +
                mapOf("format" to JsonPrimitive(1), "meta" to JsonObject(mapOf(GameMeta.SEED to JsonPrimitive("5")))),
        ).toString()

        assertEquals(
            BackupSummary(NOW, 0, 0, 1, 1, 0, hasWorkoutInProgress = false, fish = 0, hasGame = false),
            app.inspect(text),
        )
        assertEquals(casts, dao.casts())
        assertEquals(RestoreResult(0, 0, 1, 1, 0, fish = 3, hasGame = false), app.restore(text))

        assertEquals(
            casts.map {
                it.copy(
                    setId = null, workoutId = null,
                    state = if (it.state == CastState.WAITING) CastState.WITHDRAWN else it.state,
                )
            },
            dao.casts(),
        )
        assertEquals(kept, listOf(dao.catches(), dao.stepDays(), dao.tank()))
        assertEquals(SEED, app.db.metaDao().get(GameMeta.SEED))
        assertEquals("990", app.db.metaDao().get(GameMeta.STEPS_SINCE))
        assertEquals(other.contents().workouts, app.contents().workouts)
    }

    /** Its ticked sets have had their casts, or are from before the game. Only what is ticked from now on is cast. */
    @Test
    fun aWorkoutInProgressFromAFileOfFormat1IsNotCastAgain() = runTest {
        app.seeded()
        val writer = app.db.writer({ NOW })
        writer.rollMissing()
        val entry = app.workouts.logExercise(app.workouts.start(null, "Today", NOW), "squat", NOW)
        repeat(2) { app.tick(writer, app.addSet(entry)) }
        app.addSet(entry)
        app.workouts.setDone(app.workouts.addSet(entry, SetType.WARMUP, NOW), NOW)
        writer.landWaiting(fullRest = false)
        val text = asFormat1(app.export())
        val game = app.gameTotals()
        assertEquals(listOf(2, 2), game.take(2))

        repeat(2) {
            assertFalse(app.restore(text).hasGame)
            val afterRestart = app.db.writer({ NOW })
            afterRestart.rollMissing()
            val (warmup, first) = app.onlyExercise().sets
            app.workouts.setDone(first.id, null)
            afterRestart.reconcile()
            app.tick(afterRestart, first.id)
            app.workouts.setType(warmup.id, SetType.NORMAL)
            afterRestart.reconcile()
            afterRestart.landWaiting(fullRest = false)
            assertEquals(game, app.gameTotals())
        }

        val open = app.onlyExercise().sets.single { it.doneAtMs == null }
        app.tick(writer, open.id)
        assertEquals(open.id, app.db.gameDao().casts().last().setId)
        assertEquals(3, app.db.gameDao().casts().size)
    }

    @Test
    fun aRestoredGameHasItsOwnCastsAndNoneForOldTicks() = runTest {
        app.seeded()
        val entry = app.workouts.logExercise(app.workouts.start(null, "Today", NOW), "squat", NOW, 100.0 to 5)
        val writer = app.db.writer({ NOW })
        writer.rollMissing()
        app.tick(writer, app.addSet(entry))
        app.addSet(entry)
        val text = app.export()
        assertNotEquals("", app.db.metaDao().get(GameMeta.OLD_TICKS))
        assertFalse("ids mean nothing in a file", GameMeta.OLD_TICKS in BackupJson.decode(text).meta)

        // The old ids can be those of other sets there.
        val other = App().seeded()
        val others = other.db.writer({ NOW })
        others.rollMissing()
        other.workouts.logSession("bench", NOW - DAY_MS, 60.0 to 8, 60.0 to 8)
        repeat(2) {
            assertTrue(other.restore(text).hasGame)
            others.rollMissing()
            val (_, cast, open) = other.onlyExercise().sets
            assertEquals(listOf(cast.id), other.db.gameDao().casts().map { it.setId })
            other.tick(others, open.id)
            assertEquals(listOf(cast.id, open.id), other.db.gameDao().casts().map { it.setId })
        }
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
        val contents = app.contents()
        val casts = app.db.gameBackupDao().casts()
        // The aquarium is written last, long after the old workouts and casts are gone.
        for (table in listOf("measurement", "tank_place")) {
            app.db.openHelper.writableDatabase.execSQL(
                "CREATE TRIGGER fail_last BEFORE INSERT ON $table BEGIN SELECT RAISE(ABORT, 'disk full'); END",
            )

            var failed = false
            try {
                app.restore(before)
            } catch (_: Exception) {
                failed = true
            }

            assertTrue(table, failed)
            assertEquals(before, app.export())
            assertEquals(contents, app.contents())
            assertEquals("ids and all", casts, app.db.gameBackupDao().casts())
            app.db.openHelper.writableDatabase.execSQL("DROP TRIGGER fail_last")
        }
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
        fillGame()
        return custom
    }

    /**
     * Casts in every state, of every result, and with every kind of link: to a set, to a workout whose
     * set was removed, and to nothing. Needs the workouts of [fill].
     */
    private suspend fun App.fillGame() {
        // Not a session that a test has logged before.
        val finished = workouts.all().last { it.workout.title == "Session" }
        val current = workouts.all().first { it.workout.title == "Today" }
        val (first, second) = finished.exercises.single().sets
        val (ticked, open) = current.exercises.single().sets
        val dao = db.gameBackupDao()
        val nothing = GameCastEntity(
            serial = 1, source = CastSource.SET, water = Water.COAST, setId = first.id, workoutId = finished.workout.id,
            exerciseId = "bench", epochDay = 999, atMs = NOW - DAY_MS, outcome = Outcome.BELOW, xp = 2, state = CastState.LANDED,
            result = CastResult.FISH, baited = false, landedWater = Water.COAST, speciesId = "fish_a", sizeRoll = 0.1 + 0.2,
            shiny = false,
        )
        val rolledNothing = nothing.copy(landedWater = null, speciesId = null, sizeRoll = null)
        val casts = listOf(
            nothing,
            rolledNothing.copy(serial = 2, setId = second.id, outcome = Outcome.MATCHED, xp = 3, result = CastResult.NO_BITE),
            // Its set was removed.
            rolledNothing.copy(serial = 3, setId = null, result = CastResult.NOT_CAST),
            // Its workout was deleted, and the exercise is not in the library any more.
            nothing.copy(
                serial = 4, water = Water.LAKE, setId = null, workoutId = null, exerciseId = "gone", outcome = Outcome.RECORD,
                xp = 6, baited = true, landedWater = Water.HIDDEN, speciesId = "fish_b", sizeRoll = 0.97, shiny = true,
            ),
            // Un-ticked before it landed. The number before it is missing.
            nothing.copy(
                serial = 6, water = Water.LAKE, setId = open.id, workoutId = current.workout.id, exerciseId = null,
                epochDay = 1_000, atMs = NOW, outcome = Outcome.BEAT, xp = 4, state = CastState.WITHDRAWN,
            ),
            nothing.copy(
                serial = 7, water = Water.LAKE, setId = ticked.id, workoutId = current.workout.id, epochDay = 1_000,
                atMs = NOW + 1, state = CastState.WAITING, speciesId = "fish_c",
            ),
            nothing.copy(
                serial = 8, source = CastSource.STEPS, water = Water.OPEN_SEA, setId = null, workoutId = null, exerciseId = null,
                xp = 0, landedWater = Water.OPEN_SEA, speciesId = "fish_a", sizeRoll = 0.0,
            ),
            rolledNothing.copy(
                serial = 9, source = CastSource.STEPS, water = Water.OPEN_SEA, setId = null, workoutId = null, exerciseId = null,
                xp = 0, result = CastResult.FISHED_OUT,
            ),
        )
        val ids = casts.map { it.serial }.zip(dao.insertCasts(casts)).toMap()
        val fish = FishCatchEntity(
            castId = ids.getValue(1), speciesId = "fish_a", water = Water.COAST, source = CastSource.SET, exerciseId = "bench",
            lengthMm = 310, shiny = false, trophy = false, fullRest = false, atMs = NOW - DAY_MS + 90_000, epochDay = 999,
            bestBeforeMm = null, seen = true,
        )
        // The cast from steps landed before one with a lower number, and one landed after midnight.
        val catches = dao.insertCatches(
            listOf(
                fish,
                fish.copy(
                    castId = ids.getValue(8), water = Water.OPEN_SEA, source = CastSource.STEPS, exerciseId = null,
                    lengthMm = 290, bestBeforeMm = 310, seen = false,
                ),
                fish.copy(
                    castId = ids.getValue(4), speciesId = "fish_b", water = Water.HIDDEN, exerciseId = "gone", lengthMm = 1_204,
                    shiny = true, trophy = true, fullRest = true, atMs = NOW + 5, epochDay = 1_000,
                ),
            ),
        )
        dao.insertStepDays(
            listOf(
                StepDayEntity(epochDay = 990, steps = 12_345, counts = false, castsMade = 0, baitEarned = 0, xp = 0),
                StepDayEntity(epochDay = 999, steps = 9_000, counts = true, castsMade = 2, baitEarned = 1, xp = 18),
            ),
        )
        dao.insertTank(listOf(TankPlaceEntity(place = 0, catchId = catches[2]), TankPlaceEntity(place = 4, catchId = catches[0])))
        db.metaDao().put(MetaEntity(GameMeta.SEED, SEED))
        db.metaDao().put(MetaEntity(GameMeta.STEPS_SINCE, "990"))
    }

    /** Starts a workout with one set that is not done, and returns the set's id. */
    private suspend fun App.startWithOneSet(): Long {
        val entry = workouts.logExercise(workouts.start(null, "Today", NOW), "squat", NOW, 100.0 to 5)
        return onlySet().also { check(it.workoutExerciseId == entry) }.id.also { workouts.setDone(it, null) }
    }

    private suspend fun App.onlyExercise() = workouts.all().single().exercises.single()

    private suspend fun App.onlySet() = onlyExercise().sets.single()

    /** 100 kg × 5, not ticked. */
    private suspend fun App.addSet(entryId: Long): Long =
        workouts.addSet(entryId, SetType.NORMAL, NOW).also { workouts.updateSet(it, 100.0, 5, null) }

    private suspend fun App.tick(writer: GameWriter, setId: Long) {
        workouts.setDone(setId, NOW)
        writer.onTicked(setId, restWasOver = false)
    }

    /** Casts, catches and xp. */
    private suspend fun App.gameTotals(): List<Int> =
        listOf(db.gameDao().casts().size, db.gameDao().catches().size, db.gameDao().xpByWater().sumOf { it.xp })

    /** As the app wrote it before the game. */
    private fun asFormat1(text: String) = JsonObject(
        Json.parseToJsonElement(text).jsonObject - setOf("casts", "stepDays", "tank") + ("format" to JsonPrimitive(1)),
    ).toString()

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

    /** All that the owner has entered and caught, in the order the app shows it. */
    private data class Contents(
        val exercises: List<ExerciseEntity>,
        val routines: List<RoutineWithExercises>,
        val workouts: List<WorkoutWithExercises>,
        val measurements: List<MeasurementEntity>,
        val casts: List<GameCastEntity>,
        val catches: List<FishCatchEntity>,
        val stepDays: List<StepDayEntity>,
        val tank: List<TankPlaceEntity>,
        val gameMeta: Map<String, String>,
    )

    /**
     * The whole rows. Only generated ids are changed: routines, workouts and sets have their number in
     * the order of the lists, a cast its serial number, a fish its place in the order of landing, and
     * the rest none.
     */
    private suspend fun App.contents(): Contents {
        val routines = routines.observeAll().first()
        val numbers = routines.withIndex().associate { (index, item) -> item.routine.id to index.toLong() }
        val stored = workouts.all()
        val workoutNumbers = stored.withIndex().associate { (index, item) -> item.workout.id to index.toLong() }
        val setNumbers = stored.flatMap { it.exercises }.flatMap { it.sets }.withIndex()
            .associate { (index, set) -> set.id to index.toLong() }
        val game = db.gameBackupDao()
        val casts = game.casts()
        val serials = casts.associate { it.id to it.serial }
        val catches = game.catches()
        val catchNumbers = catches.withIndex().associate { (index, fish) -> fish.id to index.toLong() }
        return Contents(
            exercises = db.exerciseDao().all(),
            routines = routines.map { item ->
                item.copy(
                    routine = item.routine.copy(id = numbers.getValue(item.routine.id)),
                    exercises = item.exercises.map { it.copy(entry = it.entry.copy(id = 0, routineId = 0)) },
                )
            },
            workouts = stored.map { item ->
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
            casts = casts.map {
                it.copy(
                    id = it.serial,
                    setId = it.setId?.let(setNumbers::getValue),
                    workoutId = it.workoutId?.let(workoutNumbers::getValue),
                )
            },
            catches = catches.map { it.copy(id = catchNumbers.getValue(it.id), castId = serials.getValue(it.castId)) },
            stepDays = game.stepDays(),
            tank = game.tank().map { it.copy(catchId = catchNumbers.getValue(it.catchId)) },
            gameMeta = db.metaDao().all().associate { it.key to it.value }.filterKeys { it.startsWith("game_") || it.startsWith("steps_") },
        )
    }

    private fun json(backup: Backup) = BackupJson.encode(backup)

    private fun custom(id: String) = BackupExercise(id, "Custom", MuscleGroup.CORE)

    private fun cast(serial: Long, workout: Int? = null, exercise: Int? = null, set: Int? = null, fish: BackupFish? = null) =
        BackupCast(
            serial = serial, source = CastSource.SET, water = Water.LAKE, workoutIndex = workout, exerciseIndex = exercise,
            setIndex = set, epochDay = 1, atMs = 1, outcome = Outcome.MATCHED, xp = 3, state = CastState.LANDED,
            result = CastResult.FISH, fish = fish,
        )

    private companion object {
        const val SEED = "-6148914691236517206"
    }
}
