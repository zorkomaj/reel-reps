package com.example.reel_reps.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.reel_reps.core.hevy.HevyCsvException
import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.core.logging.SetType
import com.example.reel_reps.data.db.AppDatabase
import com.example.reel_reps.data.db.ExerciseEntity
import com.example.reel_reps.data.db.WorkoutSource
import com.example.reel_reps.data.db.WorkoutStatus
import com.example.reel_reps.data.db.WorkoutWithExercises
import java.time.Instant
import java.time.ZoneOffset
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
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** All workouts here are invented. */
@RunWith(AndroidJUnit4::class)
class HevyImporterTest {
    private lateinit var db: AppDatabase
    private lateinit var workouts: WorkoutRepository
    private lateinit var exercises: ExerciseRepository
    private lateinit var measurements: MeasurementRepository
    private lateinit var importer: HevyImporter
    private lateinit var writes: WriteQueue
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Before
    fun setUp() {
        db = inMemoryDatabase()
        workouts = WorkoutRepository(db)
        exercises = ExerciseRepository(db)
        measurements = MeasurementRepository(db)
        writes = WriteQueue(scope)
        importer = HevyImporter(db, writes) { mapOf("Anchor Row (Cable)" to "row", "Net Haul" to "not_in_the_library") }
    }

    @After
    fun tearDown() {
        scope.cancel()
        db.close()
    }

    @Test
    fun previewCountsWorkoutsAndSets() = runTest {
        library("row", "Cable Row")
        val text = csv(
            row(exercise = "Anchor Row (Cable)", index = 0),
            row(exercise = "Anchor Row (Cable)", index = 1),
            row(title = "Second", exercise = "Anchor Row (Cable)"),
        )

        val before = preview(text)
        assertEquals(listOf(2, 3, 0), listOf(before.workouts, before.sets, before.alreadyImported))
        assertEquals(emptyList<WorkoutWithExercises>(), workouts.all())

        import(csv(row(title = "Second", exercise = "Anchor Row (Cable)")))
        val after = preview(text)
        assertEquals(listOf(2, 3, 1), listOf(after.workouts, after.sets, after.alreadyImported))
    }

    @Test
    fun aliasedTitleResolves() = runTest {
        library("row", "Cable Row")
        // An exercise that has the very name must not win over the alias table.
        library("other", "Anchor Row (Cable)")
        val text = csv(row(exercise = "Anchor Row (Cable)"))

        val preview = preview(text)
        assertEquals(listOf(TitleMatch("Anchor Row (Cable)", "row", "Cable Row", MatchSource.ALIAS)), preview.matches)
        assertEquals(emptyList<String>(), preview.unmatchedTitles)

        import(text)
        assertEquals("row", workouts.all().single().exercises.single().entry.exerciseId)
    }

    @Test
    fun exactNameMatchResolves() = runTest {
        library("climb", "Rope Climb")
        library("climb2", "Rope Climb, Weighted")
        val text = csv(row(exercise = "rope CLIMB"))

        assertEquals(
            listOf(TitleMatch("rope CLIMB", "climb", "Rope Climb", MatchSource.NAME)),
            preview(text).matches,
        )
        import(text)
        assertEquals("climb", workouts.all().single().exercises.single().entry.exerciseId)
    }

    @Test
    fun unknownTitleIsListedAsUnmatched() = runTest {
        library("climb", "Rope Climb")
        // "Net Haul" has an alias, but to an exercise this database does not have.
        val text = csv(
            row(exercise = "Kettle Toss"),
            row(exercise = "Rope Climb"),
            row(exercise = "Net Haul"),
            row(title = "Second", exercise = "Kettle Toss"),
        )

        val preview = preview(text)
        assertEquals(listOf("Kettle Toss", "Net Haul"), preview.unmatchedTitles)
        assertEquals(listOf("Rope Climb"), preview.matches.map { it.title })
    }

    @Test
    fun anUnresolvedTitleStopsTheImport() = runTest {
        library("climb", "Rope Climb")
        val text = csv(row(exercise = "Rope Climb"), row(exercise = "Kettle Toss"))

        val missing = assertImportFails<IllegalArgumentException>(text)
        assertTrue(missing.message, missing.message!!.contains("Kettle Toss"))
        val gone = assertImportFails<IllegalArgumentException>(
            text,
            mapOf("Kettle Toss" to Resolution.UseExisting("no_such_id")),
        )
        assertTrue(gone.message, gone.message!!.contains("no_such_id"))
        assertEquals(emptyList<WorkoutWithExercises>(), workouts.all())
    }

    @Test
    fun importWithResolutionCreatesCustomExercise() = runTest {
        val text = csv(row(exercise = "Kettle Toss"), row(title = "Second", exercise = "Kettle Toss"))
        val resolutions = mapOf("Kettle Toss" to Resolution.CreateCustom(MuscleGroup.CORE, SetKind.BODYWEIGHT_REPS))

        assertEquals(ImportResult(workoutsAdded = 2, setsAdded = 2, skipped = 0), import(text, resolutions))

        val created = exercises.observe("", null).first().single()
        assertTrue(created.isCustom)
        assertEquals("Kettle Toss", created.name)
        assertEquals(MuscleGroup.CORE, created.grp)
        assertEquals(SetKind.BODYWEIGHT_REPS, created.kind)
        assertEquals(setOf(created.id), workouts.all().flatMap { it.exercises }.map { it.entry.exerciseId }.toSet())

        // Next time the title finds it by name, and the same answer does not make a second one.
        val newer = csv(row(title = "Third", exercise = "Kettle Toss"))
        assertEquals(listOf(created.id), preview(newer).matches.map { it.exerciseId })
        import(newer, resolutions)
        assertEquals(listOf(created), exercises.observe("", null).first())
    }

    @Test
    fun aResolutionToAnExistingExerciseWinsOverAMatch() = runTest {
        library("row", "Cable Row")
        library("climb", "Rope Climb")
        val text = csv(row(exercise = "Anchor Row (Cable)"), row(exercise = "Kettle Toss"))

        import(text, listOf("Anchor Row (Cable)", "Kettle Toss").associateWith { Resolution.UseExisting("climb") })

        assertEquals(listOf("climb", "climb"), workouts.all().single().exercises.map { it.entry.exerciseId })
    }

    @Test
    fun importedWorkoutsAreFinishedAndDone() = runTest {
        library("climb", "Rope Climb")
        library("row", "Cable Row")
        val text = csv(
            row(exercise = "Rope Climb", description = "windy", notes = "slow", index = 0, type = "warmup", weight = "10", reps = "9"),
            row(exercise = "Rope Climb", description = "windy", index = 1, type = "dropset", weight = "47.5", reps = "6"),
            row(exercise = "Anchor Row (Cable)", description = "windy", weight = "30", reps = "12"),
        )

        assertEquals(ImportResult(workoutsAdded = 1, setsAdded = 3, skipped = 0), import(text))

        val imported = workouts.all().single()
        val workout = imported.workout
        val end = utc("2026-11-09T08:00:00Z")
        assertEquals("Test Day", workout.title)
        assertEquals("windy", workout.note)
        assertEquals(utc("2026-11-09T07:05:00Z"), workout.startedAtMs)
        assertEquals(end, workout.endedAtMs)
        assertEquals(WorkoutStatus.FINISHED, workout.status)
        assertEquals(WorkoutSource.HEVY, workout.source)
        assertEquals("hevy:Test Day|${workout.startedAtMs}", workout.importKey)
        assertEquals(listOf("climb", "row"), imported.exercises.map { it.entry.exerciseId })
        assertEquals(listOf(0, 1), imported.exercises.map { it.entry.position })
        assertEquals(listOf("slow", ""), imported.exercises.map { it.entry.note })
        val climbs = imported.exercises.first().sets
        assertEquals(listOf(SetType.WARMUP, SetType.NORMAL), climbs.map { it.type })
        assertEquals(listOf(0, 1), climbs.map { it.position })
        assertEquals(listOf(10.0 to 9, 47.5 to 6), climbs.map { it.weightKg to it.reps })
        assertTrue(imported.exercises.flatMap { it.sets }.all { it.doneAtMs == end })
    }

    @Test
    fun aSetKeepsOnlyTheFieldsOfItsKind() = runTest {
        val expected = mapOf(
            SetKind.WEIGHT_REPS to Triple(20.0, 8, null),
            SetKind.BODYWEIGHT_REPS to Triple(20.0, 8, null),
            SetKind.ASSISTED to Triple(20.0, 8, null),
            SetKind.TIMED to Triple(null, null, 45),
        )
        expected.keys.forEach { library(it.name, "Test ${it.name}", it) }

        import(
            csv(
                *expected.keys.map {
                    row(exercise = "Test ${it.name}", weight = "20", reps = "8", distance = "1.5", duration = "45")
                }.toTypedArray(),
            ),
        )

        val stored = workouts.all().single().exercises.associate { exercise ->
            exercise.exercise.kind to exercise.sets.single().let { Triple(it.weightKg, it.reps, it.durationSec) }
        }
        assertEquals(expected, stored)
    }

    @Test
    fun negativeValuesAreLeftOutAndNamed() = runTest {
        library("climb", "Rope Climb")
        library("hang", "Dead Hang", SetKind.TIMED)
        val text = csv(
            row(exercise = "Rope Climb", index = 0, weight = "-20", reps = "8"),
            row(exercise = "Rope Climb", index = 1, weight = "20", reps = "-8", distance = "-1.5"),
            row(exercise = "Rope Climb", index = 2, weight = "0", reps = "0"),
            row(exercise = "Dead Hang", duration = "-45"),
        )

        assertEquals(
            listOf(
                "Test Day, 9 Nov 2026 07:05, Rope Climb, set 1: negative weight left out",
                "Test Day, 9 Nov 2026 07:05, Rope Climb, set 2: negative reps, distance left out",
                "Test Day, 9 Nov 2026 07:05, Dead Hang, set 1: negative duration left out",
            ),
            preview(text).warnings,
        )
        assertEquals(4, import(text).setsAdded)
        val (climb, hang) = workouts.all().single().exercises
        assertEquals(listOf(null to 8, 20.0 to null, 0.0 to 0), climb.sets.map { it.weightKg to it.reps })
        assertEquals(listOf(null), hang.sets.map { it.durationSec })
        assertEquals(emptyList<String>(), preview(csv(row(exercise = "Rope Climb"))).warnings)
    }

    @Test
    fun importingTwiceAddsNothing() = runTest {
        library("climb", "Rope Climb")
        val text = csv(
            row(exercise = "Rope Climb", weight = "-1"),
            row(exercise = "Kettle Toss"),
            row(title = "Second", exercise = "Rope Climb"),
        )
        import(text, mapOf("Kettle Toss" to Resolution.UseExisting("climb")))
        val first = workouts.all()

        // Nothing is left to add, so there is nothing to ask or to warn about.
        val preview = preview(text)
        assertEquals(2, preview.alreadyImported)
        assertEquals(emptyList<String>(), preview.unmatchedTitles)
        assertEquals(emptyList<String>(), preview.warnings)
        assertEquals(ImportResult(workoutsAdded = 0, setsAdded = 0, skipped = 2), import(text))
        assertEquals(first, workouts.all())
    }

    @Test
    fun aNewerExportAddsOnlyTheNewWorkouts() = runTest {
        library("climb", "Rope Climb")
        val old = row(exercise = "Rope Climb", reps = "5")
        import(csv(old))
        val first = workouts.all()

        val result = import(
            csv(row(start = "16 Nov 2026, 07:05", end = "16 Nov 2026, 08:00", exercise = "Rope Climb", reps = "6"), old),
        )

        assertEquals(ImportResult(workoutsAdded = 1, setsAdded = 1, skipped = 1), result)
        assertEquals(first, workouts.all().take(1))
        assertEquals(listOf(5, 6), workouts.all().map { it.exercises.single().sets.single().reps })
    }

    @Test
    fun aBrokenFileWritesNothing() = runTest {
        library("climb", "Rope Climb")
        val good = row(exercise = "Rope Climb")
        val custom = mapOf("Kettle Toss" to Resolution.CreateCustom(MuscleGroup.CORE, SetKind.TIMED))

        val broken = assertImportFails<HevyCsvException>(csv(good, row(title = "Second", exercise = "Rope Climb", reps = "x")))
        assertEquals("line 3: cannot read number \"x\"", broken.message)

        // Fails in the middle of writing: the second workout cannot be stored.
        db.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER fail_second BEFORE INSERT ON workout WHEN NEW.title = 'Second' " +
                "BEGIN SELECT RAISE(ABORT, 'disk full'); END",
        )
        val text = csv(good, row(exercise = "Kettle Toss"), row(title = "Second", exercise = "Rope Climb"))
        assertImportFails<Exception>(text, custom)

        assertEquals(emptyList<WorkoutWithExercises>(), workouts.all())
        assertEquals(listOf("climb"), exercises.observe("", null).first().map { it.id })
    }

    @Test
    fun importedHistoryFeedsPreviousAndRecords() = runTest {
        library("climb", "Rope Climb")
        import(
            csv(
                row(exercise = "Rope Climb", index = 0, weight = "40", reps = "8"),
                row(exercise = "Rope Climb", index = 1, weight = "42.5", reps = "6"),
            ),
        )
        val end = utc("2026-11-09T08:00:00Z")

        val workoutId = workouts.start(null, "Today", end + DAY_MS)
        val entryId = workouts.addExercise(workoutId, "climb", end + DAY_MS)

        assertEquals(listOf(40.0 to 8, 42.5 to 6), workouts.setsOf(workoutId, entryId).map { it.weightKg to it.reps })
        assertEquals(listOf("climb"), workouts.exercisesWithHistory())
        assertEquals(listOf(end, end), workouts.datedSets("climb").map { it.atMs })
    }

    @Test
    fun aWorkoutInProgressIsLeftAloneAndKeepsItsTicks() = runTest {
        library("climb", "Rope Climb")
        val id = workouts.start(null, "Test Day", utc("2026-11-09T07:05:00Z"))
        val entryId = workouts.logExercise(id, "climb", NOW, 50.0 to 5, 50.0 to 4)
        val sets = workouts.setsOf(id, entryId)
        workouts.setDone(sets[1].id, null)

        // The tick was asked for first and has not been written yet, so the import has to wait for it.
        val gate = CompletableDeferred<Unit>()
        writes.add { gate.await() }
        writes.add { workouts.setDone(sets[1].id, NOW + 1) }
        val import = scope.async { import(csv(row(exercise = "Rope Climb"))) }
        withContext(Dispatchers.Default) { delay(500) }
        assertEquals(listOf(id), workouts.all().map { it.workout.id })
        gate.complete(Unit)

        assertEquals(1, import.await().workoutsAdded)
        val current = workouts.observeInProgress().first()!!
        assertEquals(id, current.workout.id)
        assertEquals(listOf(NOW, NOW + 1), current.exercises.single().sets.map { it.doneAtMs })
        assertEquals(2, workouts.all().size)
    }

    @Test
    fun measurementsUpsert() = runTest {
        measurements.upsert(utc("2026-11-09T07:05:00Z"), "weight_kg", 99.0)
        val text = """
            "date","weight_kg","waist_cm"
            "9 Nov 2026, 07:05",71.5,
            "16 Nov 2026, 07:05",71,80
        """.trimIndent()

        assertEquals(3, importer.importMeasurements(text, ZoneOffset.UTC))
        assertEquals(3, importer.importMeasurements(text, ZoneOffset.UTC))

        assertEquals(listOf(71.0, 71.5), measurements.observe("weight_kg").first().map { it.value })
        assertEquals(listOf(80.0), measurements.observe("waist_cm").first().map { it.value })
        try {
            importer.importMeasurements(text.replace("71.5", "72").replace(",80", ",x"), ZoneOffset.UTC)
            fail("a broken file was imported")
        } catch (_: HevyCsvException) {
        }
        assertEquals(listOf(71.0, 71.5), measurements.observe("weight_kg").first().map { it.value })
    }

    private suspend fun preview(text: String) = importer.preview(text, ZoneOffset.UTC)

    private suspend fun import(text: String, resolutions: Map<String, Resolution> = emptyMap()) =
        importer.import(text, ZoneOffset.UTC, resolutions)

    private suspend inline fun <reified E : Exception> assertImportFails(
        text: String,
        resolutions: Map<String, Resolution> = emptyMap(),
    ): E {
        try {
            import(text, resolutions)
        } catch (e: Exception) {
            if (e is E) return e
            throw e
        }
        throw AssertionError("the import did not fail")
    }

    private suspend fun library(id: String, name: String, kind: SetKind = SetKind.WEIGHT_REPS) {
        db.exerciseDao().insertOrIgnore(listOf(ExerciseEntity(id, name, MuscleGroup.BACK, null, kind)))
    }

    private fun utc(text: String) = Instant.parse(text).toEpochMilli()

    private fun csv(vararg rows: String) = (listOf(HEADER) + rows).joinToString("\n")

    private fun row(
        title: String = "Test Day",
        start: String = "9 Nov 2026, 07:05",
        end: String = "9 Nov 2026, 08:00",
        description: String = "",
        exercise: String,
        notes: String = "",
        index: Int = 0,
        type: String = "normal",
        weight: String = "",
        reps: String = "",
        distance: String = "",
        duration: String = "",
    ) = """"$title","$start","$end","$description","$exercise",,"$notes",""" +
        """$index,"$type",$weight,$reps,$distance,$duration,"""

    private companion object {
        const val HEADER =
            "title,start_time,end_time,description,exercise_title,superset_id,exercise_notes," +
                "set_index,set_type,weight_kg,reps,distance_km,duration_seconds,rpe"
    }
}
