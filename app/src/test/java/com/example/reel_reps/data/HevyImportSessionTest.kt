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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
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
    private val unknown = mutableListOf("Toss", "Haul")
    private var prepare: suspend () -> Unit = {}
    private var previewFails: Throwable? = null
    private var importFails: Exception? = null
    private var matches = listOf(TitleMatch("rope climb", "climb", "Rope Climb", SetKind.WEIGHT_REPS, MatchSource.NAME))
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
                unmatchedTitles = unknown - answers.keys,
                matches = matches,
            )
        },
        import = { text, zone, answers ->
            imported += Triple(text, zone, answers)
            hold?.await()
            importFails?.let { throw it }
            ImportResult(2, 9, 0)
        },
        zone = { ZoneOffset.UTC },
        prepare = { prepare() },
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
        session.refuse("no picker")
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
    fun leavingKeepsTheFileAndTheAnswers() = runTest {
        val session = session()
        session.open { "file" }
        session.leave()
        runCurrent()
        session.answer("Toss", ROW)
        session.leave()
        runCurrent()
        assertEquals(mapOf("Toss" to ROW), session.choosing().answers)
        assertEquals(listOf("Haul"), session.choosing().preview.unmatchedTitles)
        session.open { "another file" }
        runCurrent()
        assertEquals("another file" to emptyMap<String, Resolution>(), session.choosing().run { text to answers })
    }

    @Test
    fun aProblemIsForgottenWhenThePageIsLeft() = runTest {
        val session = session()
        session.refuse("no picker")
        runCurrent()
        assertEquals(Idle("no picker"), session.state.value)
        session.leave()
        assertEquals(Idle(), session.state.value)
    }

    @Test
    fun aPickerThatDoesNotOpenKeepsTheAnswers() = runTest {
        val session = answered()
        session.refuse("no picker")
        runCurrent()
        assertEquals("no picker", session.choosing().problem)
        assertEquals(setOf("Toss", "Haul"), session.choosing().answers.keys)
        assertTrue(session.choosing().canImport)
    }

    @Test
    fun noAnswerIsDroppedWhenManyComeAtOnce() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val session = HevyImportSession(
            scope,
            preview = { _, _, answers -> ImportPreview(1, 1, 0, if (answers.isEmpty()) listOf("Toss") else emptyList()) },
            import = { _, _, _ -> error("not asked for") },
        )
        session.open { "file" }
        session.state.first { it is Choosing }
        (1..4).map { by -> launch(Dispatchers.Default) { repeat(500) { session.answer("$by $it", ROW) } } }.joinAll()
        assertEquals(2_000, session.choosing().answers.size)
        withTimeout(10_000) { session.state.first { it is Choosing && !it.checking } }
        scope.cancel()
    }

    @Test
    fun anAnswerThatCannotBeCheckedIsTakenBackAndTheOthersStay() = runTest {
        val session = session()
        session.open { "file" }
        runCurrent()
        session.answer("Toss", ROW)
        runCurrent()
        for (problem in listOf(IllegalStateException("database"), OutOfMemoryError())) {
            previewFails = problem
            session.answer("Haul", CUSTOM)
            runCurrent()
            assertEquals(mapOf("Toss" to ROW), session.choosing().answers)
            assertEquals(listOf("Haul"), session.choosing().preview.unmatchedTitles)
            assertEquals("Your last answer could not be checked. Please give it again.", session.choosing().problem)
            assertFalse(session.choosing().checking)
        }
        previewFails = null
        session.answer("Haul", CUSTOM)
        runCurrent()
        assertEquals(null, session.choosing().problem)
        assertTrue(session.choosing().canImport)
    }

    /** An exercise can be renamed or archived between two previews. */
    @Test
    fun aTitleThatIsUnknownOnlyLaterIsOpenToo() = runTest {
        val session = session()
        session.open { "file" }
        runCurrent()
        unknown += "rope climb"
        session.answer("Toss", ROW)
        runCurrent()
        assertEquals(listOf("Toss", "Haul", "rope climb"), session.choosing().openTitles)
    }

    private fun makeToss() {
        unknown -= "Toss"
        matches += TitleMatch("Toss", "toss", "Toss", SetKind.TIMED, MatchSource.NAME)
    }

    @Test
    fun aWorkoutDeletedMeanwhileCanBeImportedAgain() = runTest {
        here = 2
        val session = answered()
        assertTrue(session.choosing().nothingNew)
        here = 1
        session.recheck()
        assertFalse("not before the preview says so", session.choosing().canImport)
        runCurrent()
        assertTrue(session.choosing().canImport)
        assertEquals(setOf("Toss", "Haul"), session.choosing().answers.keys)
    }

    @Test
    fun anExerciseMadeMeanwhileIsFound() = runTest {
        val session = session()
        session.open { "file" }
        runCurrent()
        makeToss()
        session.recheck()
        runCurrent()
        assertEquals(listOf("Haul"), session.choosing().openTitles)
        assertFalse(session.choosing().canCreate("Toss"))
    }

    @Test
    fun anAnswerDuringTheRecheckLosesNeither() = runTest {
        val session = session()
        session.open { "file" }
        runCurrent()
        makeToss()
        session.recheck()
        session.answer("Haul", CUSTOM)
        runCurrent()
        assertFalse(session.choosing().canCreate("Toss"))
        assertTrue(session.choosing().canImport)
        session.answer("Haul", ROW)
        session.recheck()
        runCurrent()
        assertEquals(mapOf("Haul" to ROW), session.choosing().answers)
        assertFalse(session.choosing().checking)
    }

    @Test
    fun aRecheckThatFailsKeepsTheAnswersAndSaysSo() = runTest {
        val session = answered()
        previewFails = IllegalStateException("database")
        session.recheck()
        runCurrent()
        assertEquals(setOf("Toss", "Haul"), session.choosing().answers.keys)
        assertEquals("This file could not be checked again. What it says here may be out of date.", session.choosing().problem)
    }

    @Test
    fun theLibraryIsFilledBeforeTheFirstPreview() = runTest {
        val filled = CompletableDeferred<Unit>()
        prepare = { filled.await() }
        val session = session()
        session.open { "file" }
        runCurrent()
        assertEquals(0, asked.size)
        filled.complete(Unit)
        runCurrent()
        assertEquals(1, asked.size)
        assertTrue(session.state.value is Choosing)
    }

    @Test
    fun aFileThatNeedsTooMuchMemoryIsTooLarge() = runTest {
        previewFails = OutOfMemoryError()
        val session = session()
        session.open { "file" }
        runCurrent()
        assertEquals(Idle("This file is too large to be a Hevy export."), session.state.value)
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
