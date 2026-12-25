package com.example.reel_reps.data

import android.database.Cursor
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.reel_reps.AppContainer
import com.example.reel_reps.core.game.CastResult
import com.example.reel_reps.core.game.CastSource
import com.example.reel_reps.core.game.CastState
import com.example.reel_reps.core.game.Water
import com.example.reel_reps.core.logging.Outcome
import com.example.reel_reps.data.db.AppDatabase
import com.example.reel_reps.data.db.CorruptFiles
import com.example.reel_reps.data.db.GameCastEntity
import java.io.File
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val TEST_DB = "migration-test.db"

/** A file written by the first version of the app, opened by this one. Nothing in it may change. */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    private val file: File = targetContext().getDatabasePath(TEST_DB)

    /** Opens files the way the app does. */
    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
        emptyList(),
        CorruptFiles { file }.openHelperFactory,
    )

    private val oldTables = setOf(
        "exercise", "routine", "routine_exercise", "workout", "workout_exercise", "set_entry", "measurement", "meta",
    )
    private val newTables = setOf("game_cast", "fish_catch", "step_day", "tank_place")

    private var container: AppContainer? = null

    @Before
    fun startClean() {
        removeFiles()
        file.parentFile!!.mkdirs()
    }

    @After
    fun cleanUp() {
        container?.database?.close()
        removeFiles()
    }

    private fun removeFiles() =
        file.parentFile!!.listFiles().orEmpty().filter { it.name.startsWith(TEST_DB) }.forEach { it.delete() }

    @Test
    fun everyRowOfVersion1IsUnchangedAndTheGameIsEmpty() {
        val before = createVersion1()

        // Compares the tables with the exported schema as well.
        val db = helper.runMigrationsAndValidate(TEST_DB, 2, true)

        assertMigrated(before, db)
        db.close()
    }

    /** Without the helper: the real builder, with nothing but the file. */
    @Test
    fun theAppOpensAFileOfVersion1() = runTest {
        val before = createVersion1()

        val app = testContainer(TEST_DB).also { container = it }

        assertMigrated(before, app.database.openHelper.writableDatabase)
        assertFalse("set aside as corrupt", app.corruptFiles.tellOwner.value)
        val (finished, current) = app.workouts.all()
        assertEquals(listOf("Pier \u017e", "Now"), listOf(finished, current).map { it.workout.title })
        assertEquals(listOf(47.5, 20.0), finished.exercises.single().sets.map { it.weightKg })
        assertEquals("Pin 4", app.exercises.get("custom_1")!!.settingsNote)

        // The new tables take a cast of an old set, and an old id is not given again.
        val set = finished.exercises.single().sets.first()
        app.database.gameBackupDao().insertCasts(listOf(castOf(set.id, finished.workout.id)))
        assertEquals(set.id, app.database.gameBackupDao().casts().single().setId)
        val added = app.workouts.addSet(current.exercises.single().entry.id, set.type, NOW)
        assertTrue("$added", added > REMOVED_SET)
    }

    private fun assertMigrated(before: Map<String, List<Map<String, Any?>>>, db: SupportSQLiteDatabase) {
        assertEquals(2, db.version)
        assertEquals(oldTables + newTables, db.tables())
        for (table in oldTables + "sqlite_sequence") assertEquals(table, before.getValue(table), db.rows(table))
        for (table in newTables) assertEquals(table, emptyList<Any>(), db.rows(table))
        assertEquals(emptyList<Any>(), db.query("PRAGMA foreign_key_check").use { it.rows() })
    }

    /** Fills every column of every table, closes the file, and returns what is in it. */
    private fun createVersion1(): Map<String, List<Map<String, Any?>>> {
        val db = helper.createDatabase(TEST_DB, 1)
        val statements = listOf(
            "INSERT INTO exercise (id, name, grp, equipment, kind, instructions, isCustom, settingsNote, restSec, archived) VALUES " +
                "('bench', 'Bench Press', 'CHEST', 'barbell', 'WEIGHT_REPS', '[\"Lie down.\"]', 0, 'Seat 3', 90, 1), " +
                "('custom_1', 'Dock \"Pull\"', 'BACK', NULL, 'BODYWEIGHT_REPS', '[]', 1, 'Pin 4', 0, 0)",
            "INSERT INTO routine (id, name, position) VALUES (3, 'Push', 1), (7, 'Pull', 0)",
            "INSERT INTO routine_exercise (id, routineId, exerciseId, position, targetSets) VALUES " +
                "(2, 3, 'bench', 0, 4), (5, 7, 'custom_1', 1, 2)",
            "INSERT INTO workout (id, title, startedAtMs, endedAtMs, note, status, routineId, source, importKey) VALUES " +
                "(4, 'Pier \u017e', 1000, 2000, 'windy', 'FINISHED', 3, 'HEVY', 'hevy:1'), " +
                "(9, 'Now', 3000, NULL, '', 'IN_PROGRESS', NULL, 'APP', NULL)",
            "INSERT INTO workout_exercise (id, workoutId, exerciseId, position, note) VALUES " +
                "(6, 4, 'bench', 1, 'slow'), (8, 9, 'custom_1', 0, '')",
            "INSERT INTO set_entry (id, workoutExerciseId, position, type, weightKg, reps, durationSec, doneAtMs) VALUES " +
                "(10, 6, 0, 'NORMAL', 47.5, 8, NULL, 1100), (11, 6, 1, 'WARMUP', 20.0, 12, 45, 1200), " +
                "(12, 8, 0, 'NORMAL', NULL, 5, NULL, NULL), ($REMOVED_SET, 8, 1, 'NORMAL', NULL, 5, NULL, NULL)",
            "DELETE FROM set_entry WHERE id = $REMOVED_SET",
            "INSERT INTO measurement (id, atMs, metric, value) VALUES (1, 500, 'weight_kg', 80.5), (2, 500, 'neck_cm', 33.25)",
            "INSERT INTO meta (`key`, value) VALUES ('library_version', '12-ab'), ('rest', '{\"a\": 1}')",
        )
        statements.forEach(db::execSQL)
        assertEquals(oldTables, db.tables())
        val content = (oldTables + "sqlite_sequence").associateWith { db.rows(it) }
        for (table in oldTables) {
            val rows = content.getValue(table)
            for (column in rows.first().keys) assertTrue("$table.$column is not filled", rows.any { it[column] != null })
        }
        db.close()
        return content
    }

    private fun castOf(setId: Long, workoutId: Long) = GameCastEntity(
        serial = 1, source = CastSource.SET, water = Water.COAST, setId = setId, workoutId = workoutId, exerciseId = "bench",
        epochDay = 1, atMs = 1, outcome = Outcome.MATCHED, xp = 3, state = CastState.LANDED, result = CastResult.NO_BITE,
        baited = false, landedWater = null, speciesId = null, sizeRoll = null, shiny = false,
    )

    /** Without SQLite's and Room's own. */
    private fun SupportSQLiteDatabase.tables(): Set<String> =
        query("SELECT name FROM sqlite_master WHERE type = 'table'").use { it.rows() }
            .map { it.getValue("name") as String }
            .filterNot { it.startsWith("sqlite_") || it == "android_metadata" || it == "room_master_table" }
            .toSet()

    private fun SupportSQLiteDatabase.rows(table: String) = query("SELECT * FROM $table ORDER BY 1").use { it.rows() }

    private fun Cursor.rows(): List<Map<String, Any?>> = buildList {
        while (moveToNext()) {
            add(
                columnNames.withIndex().associate { (index, name) ->
                    name to when (getType(index)) {
                        Cursor.FIELD_TYPE_NULL -> null
                        Cursor.FIELD_TYPE_INTEGER -> getLong(index)
                        Cursor.FIELD_TYPE_FLOAT -> getDouble(index)
                        else -> getString(index)
                    }
                },
            )
        }
    }

    private companion object {
        /** A set that was removed again: its id is used up. */
        const val REMOVED_SET = 20L
    }
}
