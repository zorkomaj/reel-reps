package com.example.reel_reps.data

import com.example.reel_reps.core.hevy.HevyCsvException
import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.data.ImportState.Choosing
import com.example.reel_reps.data.ImportState.Done
import com.example.reel_reps.data.ImportState.Idle
import com.example.reel_reps.data.ImportState.Importing
import com.example.reel_reps.data.ImportState.Reading
import java.io.IOException
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private val ROW = Resolution.UseExisting("row")
private val CUSTOM = Resolution.CreateCustom(MuscleGroup.CORE, SetKind.TIMED)

/** The importer is played by two functions. "Toss" and "Haul" are the titles it does not know. */
@OptIn(ExperimentalCoroutinesApi::class)
class HevyImportSessionTest {
    private val asked = mutableListOf<Map<String, Resolution>>()
    private val imported = mutableListOf<Triple<String, ZoneId, Map<String, Resolution>>>()
    private var previewFails: Exception? = null
    private var importFails: Exception? = null
    private var workouts = 2
    private var here = 0

    /** Awaited by the next import, if there is one. */
    private var hold: CompletableDeferred<Unit>? = null

    private fun TestScope.session() = HevyImportSession(
        scope = backgroundScope,
        preview = { _, _, answers ->
            asked += answers
            previewFails?.let { throw it }
            ImportPreview(
                workouts = workouts,
                sets = 9,
                alreadyImported = here,
                unmatchedTitles = listOf("Toss", "Haul") - answers.keys,
                matches = listOf(TitleMatch("rope climb", "climb", "Rope Climb", SetKind.WEIGHT_REPS, MatchSource.NAME)),
            )
        },
        import = { text, zone, answers ->
            imported += Triple(text, zone, answers)
            hold?.await()
            importFails?.let { throw it }
            ImportResult(2, 9, 0)
        },
        zone = { ZoneOffset.UTC },
    )

    private fun HevyImportSession.choosing() = state.value as Choosing

    private fun TestScope.answered(): HevyImportSession = session().also {
        it.open { "file" }
        runCurrent()
        it.answer("Toss", ROW)
        it.answer("Haul", CUSTOM)
        runCurrent()
    }

    @Test
    fun everyAnswerIsPreviewedAndTheLastOneOpensTheImport() = runTest {
        val session = session()
        session.open { "file" }
        assertTrue(session.state.value is Reading)
        runCurrent()
        assertEquals(listOf("Toss", "Haul"), session.choosing().preview.unmatchedTitles)
        assertFalse(session.choosing().canImport)

        session.answer("Toss", ROW)
        runCurrent()
        assertEquals(listOf("Haul"), session.choosing().preview.unmatchedTitles)
        assertFalse(session.choosing().canImport)

        session.answer("Haul", CUSTOM)
        assertFalse("not before the preview says so", session.choosing().canImport)
        runCurrent()
        assertTrue(session.choosing().canImport)
        assertEquals(listOf(emptyMap(), mapOf("Toss" to ROW), mapOf("Toss" to ROW, "Haul" to CUSTOM)), asked)
        assertEquals(listOf("Toss", "Haul"), session.choosing().first.unmatchedTitles)
    }

    @Test
    fun answersGivenFasterThanThePreviewAreBothKept() = runTest {
        val session = answered()
        assertEquals(mapOf("Toss" to ROW, "Haul" to CUSTOM), session.choosing().answers)
        assertEquals(emptyList<String>(), session.choosing().preview.unmatchedTitles)
        session.answer("Toss", null)
        runCurrent()
        assertEquals(listOf("Toss"), session.choosing().preview.unmatchedTitles)
    }

    @Test
    fun nothingIsImportedWhileATitleIsOpen() = runTest {
        val session = session()
        session.open { "file" }
        runCurrent()
        session.import()
        runCurrent()
        assertEquals(0, imported.size)
    }

    @Test
    fun aDoubleTapImportsOnce() = runTest {
        val session = answered()
        repeat(2) { session.import() }
        runCurrent()
        session.import()
        runCurrent()
        assertEquals(listOf(Triple("file", ZoneOffset.UTC, mapOf("Toss" to ROW, "Haul" to CUSTOM))), imported.toList())
        assertEquals(Done(ImportResult(2, 9, 0)), session.state.value)
    }

    @Test
    fun leavingDoesNotStopAnImportAndNothingElseStartsMeanwhile() = runTest {
        val session = answered()
        val release = CompletableDeferred<Unit>().also { hold = it }
        session.import()
        runCurrent()
        session.leave()
        session.open { "another file" }
        session.answer("Toss", null)
        runCurrent()
        assertTrue(session.state.value is Importing)
        release.complete(Unit)
        runCurrent()
        assertTrue(session.state.value is Done)
        assertEquals(1, imported.size)
        session.leave()
        assertEquals(Idle(), session.state.value)
    }

    @Test
    fun leavingForgetsTheFile() = runTest {
        val session = answered()
        session.leave()
        assertEquals(Idle(), session.state.value)
        session.open { "file" }
        session.leave()
        runCurrent()
        assertEquals(Idle(), session.state.value)
    }

    @Test
    fun aFailedImportSaysSoAndCanBeTriedAgain() = runTest {
        val session = answered()
        importFails = IOException("disk")
        session.import()
        runCurrent()
        assertEquals("Could not import. Nothing was changed.", session.choosing().problem)
        importFails = null
        session.import()
        runCurrent()
        assertTrue(session.state.value is Done)
    }

    @Test
    fun aFileThatIsNoExportIsRefusedInPlainWords() = runTest {
        val session = session()
        fun problemAfter(e: Exception): String? {
            previewFails = e
            session.open { "file" }
            runCurrent()
            return (session.state.value as Idle).problem
        }
        assertEquals(
            "This is not a workouts export from Hevy: it has no column \"title\".",
            problemAfter(HevyCsvException("missing column: title")),
        )
        assertEquals(
            "This file has a problem on line 3: cannot read number \"x\".",
            problemAfter(HevyCsvException("line 3: cannot read number \"x\"")),
        )
        assertTrue(problemAfter(HevyCsvException("line 3: " + "x".repeat(9_000)))!!.length < 250)
        assertEquals("This file could not be checked.", problemAfter(IllegalStateException("database")))
        previewFails = null
        workouts = 0
        session.open { "file" }
        runCurrent()
        assertEquals(Idle("There are no workouts in this file."), session.state.value)
    }

    @Test
    fun aFileThatCannotBeReadIsRefused() = runTest {
        val session = session()
        session.open { throw UnreadableFileException("This file is empty.") }
        runCurrent()
        assertEquals(Idle("This file is empty."), session.state.value)
    }

    @Test
    fun aFileWithNothingNewCannotBeImported() = runTest {
        here = 2
        assertFalse(answered().choosing().canImport)
    }

    /** Two exercises of one name could not be told apart, and one without a name not at all. */
    @Test
    fun aNewExerciseIsNotOfferedForANameThatExists() = runTest {
        val choosing = answered().choosing()
        assertTrue(choosing.canCreate("Toss"))
        assertFalse(choosing.canCreate("rope climb"))
        assertFalse(choosing.canCreate(" "))
    }
}
