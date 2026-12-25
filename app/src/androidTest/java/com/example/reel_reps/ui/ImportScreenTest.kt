package com.example.reel_reps.ui

import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.ui.pixel.Dest
import com.example.reel_reps.ui.pixel.PixelGridProvider
import com.example.reel_reps.ui.pixel.PixelOverlayHost
import com.example.reel_reps.ui.shell.AppShell
import com.example.reel_reps.ui.shell.BackRoomPage
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

private const val HEADER = "title,start_time,end_time,description,exercise_title,superset_id,exercise_notes," +
    "set_index,set_type,weight_kg,reps,distance_km,duration_seconds,rpe"

/** All workouts here are invented. */
class ImportScreenTest : PageTest() {
    private val picker = FakeFilePicker()
    private lateinit var row: String

    @Before
    fun fillLibrary() = runBlocking {
        // The page fills the library before it reads a file. This has only the two exercises below.
        container.librarySeeder.seed()
        container.database.openHelper.writableDatabase.execSQL("DELETE FROM exercise")
        row = container.exercises.createCustom("Cable Row", MuscleGroup.BACK, SetKind.WEIGHT_REPS)
        container.exercises.createCustom("Plank", MuscleGroup.CORE, SetKind.TIMED)
        Unit
    }

    @After
    fun deleteFile() = picker.delete()

    private fun line(exercise: String, day: Int = 9, index: Int = 0) =
        "\"Test Day\",\"$day Nov 2026, 07:05\",\"$day Nov 2026, 08:00\",\"\",\"$exercise\",,\"\",$index,\"normal\",20,8,,,"

    private fun csv(vararg lines: String) = (listOf(HEADER) + lines).joinToString("\n")

    private val twoUnknown = csv(line("cable row"), line("Kettle Toss"), line("Net Haul"), line("Net Haul", index = 1))

    private fun showImport() {
        compose.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides picker) {
                PixelGridProvider { PixelOverlayHost { AppShell(container, Dest.TODAY, { BackRoomPage }) } }
            }
        }
        waitForSign("Back room")
        tap("Import from Hevy")
        waitForSign("Import from Hevy")
    }

    private fun pick(text: String) {
        picker.pick(text)
        tap("Pick a file")
    }

    private fun workouts() = runBlocking { container.workouts.all() }

    private fun exercises() = runBlocking { container.exercises.observe("", null).first() }.map { it.name }

    private fun reach(text: String) {
        waitUntil { runCatching { scrollTo(hasText(text)) }.isSuccess }
    }

    @Test
    fun everyTitleIsAnsweredBeforeAnythingIsWritten() {
        showImport()
        pick(twoUnknown)
        reach("1 workout, 4 sets.")
        reach("2 titles still need an answer.")
        reach("A workout you deleted here comes back if you import the same file again.")
        button("Import").assertIsNotEnabled()
        reach("Becomes Cable Row · weight and reps")

        scrollTo(hasContentDescription("Pick an exercise for Kettle Toss"))
        assertAtLeast48dp(button("Pick an exercise for Kettle Toss"))
        tap("Pick an exercise for Kettle Toss")
        waitForSign("Pick exercise")
        waitFor(hasText("Plank") and hasClickAction())
        // A new one would be written at once. It is made on the page below instead, by the import.
        assertEquals(0, count(hasText("+ New exercise")))
        tap("Plank")
        waitForSign("Import from Hevy")
        reach("Becomes Plank · timed hold")
        reach("Kettle Toss: weight and reps left out on 1 set (timed exercise)")
        reach("1 title still needs an answer.")
        button("Import").assertIsNotEnabled()

        scrollTo(hasContentDescription("New exercise for Net Haul"))
        tap("New exercise for Net Haul")
        tap("Use")
        compose.onNode(hasText("Pick a muscle group.")).assertExists()
        tap("Back")
        tap("Bodyweight reps")
        tap("Use")
        reach("Becomes a new exercise · bodyweight reps")
        reach("Import")
        waitUntil { runCatching { button("Import").assertIsEnabled() }.isSuccess }
        assertEquals(0, workouts().size)
        assertEquals(listOf("Cable Row", "Plank"), exercises())

        tap("Import")
        waitFor(hasText("Import done"))
        compose.onNode(hasText("1 workout added, with 4 sets.")).assertExists()
        reach("Kettle Toss: weight and reps left out on 1 set (timed exercise)")
        assertEquals(listOf("Cable Row", "Plank", "Net Haul"), workouts().single().exercises.map { it.exercise.name })
        val made = workouts().single().exercises.last().exercise
        assertEquals(MuscleGroup.BACK to SetKind.BODYWEIGHT_REPS, made.grp to made.kind)
        reach("Done")
        tap("Done")
        waitForSign("Back room")
    }

    @Test
    fun theAnswersAreStillThereWhenThePageIsOpenedAgain() {
        showImport()
        pick(twoUnknown)
        reach("Kettle Toss")
        scrollTo(hasContentDescription("New exercise for Kettle Toss"))
        tap("New exercise for Kettle Toss")
        tap("Core")
        tap("Use")
        reach("Becomes a new exercise · weight and reps")
        goBack()
        waitForSign("Back room")
        tap("Import from Hevy")
        waitForSign("Import from Hevy")
        reach("Becomes a new exercise · weight and reps")
        reach("1 title still needs an answer.")

        reach("Pick another file")
        assertAtLeast48dp(button("Pick another file"))
        picker.picked = null
        tap("Pick another file")
        reach("1 title still needs an answer.")
        picker.pick(csv(line("cable row")))
        reach("Pick another file")
        tap("Pick another file")
        reach("1 workout, 1 set.")
        reach("Becomes Cable Row · weight and reps")
        assertEquals(0, count(hasText("Kettle Toss")))
    }

    private fun leaveAndReturn(meanwhile: suspend () -> Unit) {
        goBack()
        waitForSign("Back room")
        runBlocking { meanwhile() }
        tap("Import from Hevy")
        waitForSign("Import from Hevy")
    }

    @Test
    fun aWorkoutDeletedMeanwhileCanBeImportedAgain() {
        showImport()
        pick(csv(line("Cable Row")))
        reach("Import")
        tap("Import")
        waitFor(hasText("Import done"))
        reach("Import another file")
        tap("Import another file")
        reach("There is nothing new in this file.")
        leaveAndReturn { container.workouts.delete(workouts().single().workout.id) }
        reach("Import")
        waitUntil { runCatching { button("Import").assertIsEnabled() }.isSuccess }
        assertEquals(0, count(hasText("There is nothing new in this file.")))
        tap("Import")
        waitFor(hasText("Import done"))
        assertEquals(1, workouts().size)
    }

    @Test
    fun anExerciseMadeMeanwhileIsFoundAndNotOfferedAgain() {
        showImport()
        pick(csv(line("Kettle Toss")))
        reach("Not in your exercises")
        leaveAndReturn { container.exercises.createCustom("Kettle Toss", MuscleGroup.CORE, SetKind.TIMED) }
        reach("Becomes Kettle Toss · timed hold")
        assertEquals(0, count(hasText("Not in your exercises")))
        tap("Kettle Toss")
        waitFor(hasText("Pick one"))
        assertEquals(0, count(hasText("New one")))
    }

    @Test
    fun aFilePickedBeforeTheLibraryIsFilledFindsItsExercises() {
        container.database.openHelper.writableDatabase.execSQL("DELETE FROM meta")
        showImport()
        pick(csv(line("Ab Roller")))
        reach("Becomes Ab Roller · bodyweight reps")
    }

    @Test
    fun aMatchCanBeChangedAndPutBack() {
        showImport()
        pick(csv(line("cable row")))
        reach("Becomes Cable Row · weight and reps")
        tap("cable row")
        assertEquals("a second exercise of the same name", 0, count(hasText("New one")))
        tap("Pick one")
        waitFor(hasText("Plank") and hasClickAction())
        tap("Plank")
        reach("Becomes Plank · timed hold")
        tap("cable row")
        tap("Undo my answer")
        reach("Becomes Cable Row · weight and reps")
    }

    @Test
    fun aDoubleTapImportsOnce() {
        showImport()
        pick(csv(line("Cable Row")))
        reach("Import")
        doubleTap("Import")
        waitFor(hasText("Import done"))
        drainWrites()
        assertEquals(1, workouts().size)
        compose.onNode(hasText("1 workout added, with 1 set.")).assertExists()
    }

    @Test
    fun leavingDoesNotCancelTheImport() {
        showImport()
        pick(csv(line("Cable Row")))
        reach("Import")
        val hold = CompletableDeferred<Unit>()
        container.workoutWrites.add { hold.await() }
        tap("Import")
        waitFor(hasContentDescription("Importing"))
        assertEquals("nothing left to tap", 0, count(hasText("Import") and hasClickAction()))
        goBack()
        waitForSign("Back room")
        tap("Import from Hevy")
        waitFor(hasContentDescription("Importing"))
        pressBack()
        waitForSign("Back room")
        assertEquals(0, workouts().size)
        hold.complete(Unit)
        waitUntil { workouts().size == 1 }
        tap("Import from Hevy")
        waitFor(hasText("Import done"))
        goBack()
        waitForSign("Back room")
        tap("Import from Hevy")
        waitFor(hasText("Pick a file"))
    }

    @Test
    fun aFailedImportChangesNothingAndSaysSo() {
        showImport()
        pick(csv(line("Cable Row"), line("Kettle Toss")))
        waitFor(hasText("In this file"))
        scrollTo(hasContentDescription("New exercise for Kettle Toss"))
        tap("New exercise for Kettle Toss")
        tap("Core")
        tap("Use")
        reach("Becomes a new exercise · weight and reps")
        // The last thing written, after the new exercise and the workout.
        val db = container.database.openHelper.writableDatabase
        db.execSQL("CREATE TRIGGER broken BEFORE INSERT ON set_entry BEGIN SELECT RAISE(ABORT, 'broken'); END")
        reach("Import")
        waitUntil { runCatching { button("Import").assertIsEnabled() }.isSuccess }
        tap("Import")
        waitFor(hasText("Could not import. Nothing was changed."))
        assertEquals(0, workouts().size)
        assertEquals(listOf("Cable Row", "Plank"), exercises())
        db.execSQL("DROP TRIGGER broken")
        reach("Import")
        tap("Import")
        waitFor(hasText("Import done"))
        assertEquals(1, workouts().size)
    }

    @Test
    fun aFileThatIsNoExportIsRefused() {
        showImport()
        pick("name,age\nx,3")
        waitFor(hasText("This is not a workouts export from Hevy: it has no column \"title\"."))
        pick("")
        waitFor(hasText("This file is empty."))
        picker.pickAFileThatIsGone()
        tap("Pick a file")
        waitFor(hasText("This file could not be opened."))
        assertEquals(3, picker.opened)
    }

    @Test
    fun pickingNoFileChangesNothing() {
        showImport()
        tap("Pick a file")
        compose.waitForIdle()
        button("Pick a file").performClick()
        assertEquals(2, picker.opened)
        button("Pick a file").assertExists()
    }

    @Test
    fun aFileThatIsHereAlreadyHasNothingToImport() {
        showImport()
        pick(csv(line("Cable Row")))
        reach("Import")
        tap("Import")
        waitFor(hasText("Import done"))
        reach("Import another file")
        tap("Import another file")
        waitFor(hasText("1 of them is here already and is skipped."))
        reach("There is nothing new in this file.")
        button("Import").assertIsNotEnabled()
    }

    @Test
    fun aTitleTheFontsCannotDrawIsStillReadable() {
        showImport()
        pick(csv(line("Toss \uD83D\uDCAA")))
        reach("Toss ?")
        assertEquals(0, count(hasText("\uD83D\uDCAA", substring = true)))
    }
}
