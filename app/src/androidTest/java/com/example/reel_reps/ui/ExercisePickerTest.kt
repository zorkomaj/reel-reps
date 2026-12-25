package com.example.reel_reps.ui

import android.os.SystemClock
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.data.DAY_MS
import com.example.reel_reps.data.logSession
import com.example.reel_reps.ui.pixel.Dest
import com.example.reel_reps.ui.shell.ExercisesPage
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ExercisePickerTest : PageTest() {
    private lateinit var bench: String
    private lateinit var row: String
    private lateinit var squat: String
    private lateinit var curl: String

    @Before
    fun fillLibrary() = runBlocking {
        val exercises = container.exercises
        bench = exercises.createCustom("Bench Press", MuscleGroup.CHEST, SetKind.WEIGHT_REPS)
        row = exercises.createCustom("Cable Row", MuscleGroup.BACK, SetKind.WEIGHT_REPS)
        squat = exercises.createCustom("Squat Press", MuscleGroup.LEGS, SetKind.WEIGHT_REPS)
        curl = exercises.createCustom("Curl", MuscleGroup.ARMS, SetKind.WEIGHT_REPS)
    }

    private fun showLibrary() {
        show(ExercisesPage)
        waitFor(exercise("Curl"))
    }

    private fun exercise(name: String) = hasText(name) and hasText("·", substring = true) and hasClickAction()

    /** The rows on screen from top to bottom. */
    private fun names(): List<String> =
        compose.onAllNodes(hasText("·", substring = true) and hasClickAction()).fetchSemanticsNodes()
            .sortedBy { it.boundsInRoot.top }
            .map { it.config[SemanticsProperties.Text].first().text }

    private fun waitForNames(vararg expected: String) {
        waitUntil { names() == expected.toList() }
    }

    private fun startWorkoutWith(vararg ids: String): Long = runBlocking {
        val now = System.currentTimeMillis()
        container.workouts.start(null, "Test day", now).also { id ->
            ids.forEach { container.workouts.addExercise(id, it, now) }
        }
    }

    private fun exercisesOf(workoutId: Long): List<String> =
        runBlocking { container.workouts.get(workoutId)!!.exercises.map { it.exercise.id } }

    @Test
    fun typingFiltersByName() {
        showLibrary()
        field("Search exercises").performTextInput("PRESS")
        waitForNames("Bench Press", "Squat Press")
        field("Search exercises").performTextReplacement("press ben")
        waitForNames("Bench Press")
        tap("Clear search")
        waitForNames("Bench Press", "Cable Row", "Curl", "Squat Press")
    }

    @Test
    fun groupFilterNarrowsTheList() {
        showLibrary()
        button("All").assertIsSelected()
        assertAtLeast48dp(button("Legs"))
        tap("Legs")
        waitForNames("Squat Press")
        button("Legs").assertIsSelected()
        compose.onNode(hasText("Back") and isSelectable()).performClick()
        waitForNames("Cable Row")
    }

    @Test
    fun usedExercisesComeFirst() {
        val now = System.currentTimeMillis()
        runBlocking {
            container.workouts.logSession(curl, now - 9 * DAY_MS, 10.0 to 10)
            container.workouts.logSession(squat, now - DAY_MS, 80.0 to 10)
            container.workouts.logSession(curl, now - 5 * DAY_MS, 10.0 to 10)
        }
        showLibrary()
        waitForNames("Squat Press", "Curl", "Bench Press", "Cable Row")
    }

    @Test
    fun creatingACustomExerciseSelectsIt() {
        val workoutId = startWorkoutWith(bench)
        openAddExercise()
        tap("Chest")
        tap("+ New exercise")
        field("Name").performTextInput("  Pec Machine ")
        tapAtRest("Timed hold")
        button("Timed hold").assertIsSelected()
        tapAtRest("Create")
        waitForSign("Test day")
        waitUntil { exercisesOf(workoutId).size == 2 }
        val made = runBlocking { container.exercises.get(exercisesOf(workoutId).last())!! }
        assertEquals("Pec Machine", made.name)
        assertEquals(MuscleGroup.CHEST, made.grp)
        assertEquals(SetKind.TIMED, made.kind)
        assertTrue(made.isCustom)
    }

    /** The keyboard moves the form up, and a tap that was aimed before can land beside its button. */
    private fun waitForRest(text: String) {
        var place = Rect.Zero
        var since = 0L
        waitUntil {
            val now = button(text).fetchSemanticsNode().boundsInRoot
            if (now != place) since = SystemClock.uptimeMillis()
            place = now
            SystemClock.uptimeMillis() - since >= 500
        }
    }

    private fun tapAtRest(text: String) {
        waitForRest(text)
        tap(text)
    }

    private fun openAddExercise() {
        show(null, Dest.WORKOUT)
        waitForSign("Test day")
        scrollTo(hasText("+ Add exercise"))
        tap("+ Add exercise")
        waitForSign("Add exercise")
        waitFor(exercise("Curl"))
    }

    @Test
    fun emptySearchResultOffersNewExercise() {
        showLibrary()
        field("Search exercises").performTextInput("Zercher")
        waitFor(hasText("Nothing called \"Zercher\"."))
        tap("+ New exercise")
        field("Name").assert(hasText("Zercher"))
    }

    @Test
    fun aNameMustBeThereAndNewAndAGroupPicked() {
        showLibrary()
        tap("+ New exercise")
        tapAtRest("Create")
        assertMarked("Name")
        compose.onNode(hasText("Pick a muscle group.")).assertExists()
        field("Name").performTextInput("bench press ")
        tapAtRest("Create")
        assertMarked("Name")
        compose.onNode(hasText("You already have one with this name.")).assertExists()
        assertEquals(4, runBlocking { container.exercises.observe("", null).first() }.size)
    }

    @Test
    fun the41stCharacterIsRefused() {
        showLibrary()
        tap("+ New exercise")
        field("Name").performTextInput("x".repeat(40))
        field("Name").performTextInput("y")
        field("Name").assert(hasText("x".repeat(40)))
    }

    @Test
    fun pickingFromTheWorkoutAddsTheExercise() {
        val workoutId = startWorkoutWith(bench)
        openAddExercise()
        assertAtLeast48dp(button("Curl"))
        tap("Curl")
        waitForSign("Test day")
        waitUntil { exercisesOf(workoutId) == listOf(bench, curl) }
    }

    @Test
    fun swappingReplacesTheExercise() {
        val workoutId = startWorkoutWith(bench, row)
        show(null, Dest.WORKOUT)
        waitForSign("Test day")
        scrollTo(hasText("Swap machine"))
        tap("Swap machine")
        waitFor(exercise("Curl"))
        tap("Curl")
        waitForSign("Test day")
        waitUntil { exercisesOf(workoutId) == listOf(curl, row) }
    }

    @Test
    fun leavingThePickerPicksNothing() {
        val workoutId = startWorkoutWith(bench)
        openAddExercise()
        pressBack()
        waitForSign("Test day")
        scrollTo(hasText("+ Add exercise"))
        tap("+ Add exercise")
        waitForSign("Add exercise")
        goBack()
        waitForSign("Test day")
        drainWrites()
        assertEquals(listOf(bench), exercisesOf(workoutId))
    }

    @Test
    fun theLibraryEditsRestAndMachineSettings() {
        showLibrary()
        tap("Bench Press")
        waitFor(hasSetTextAction() and hasContentDescription("Machine settings"))
        field("Machine settings").performTextInput("Seat 4")
        tap("Rest between sets")
        for (key in listOf("9", "0", "Done")) tap(key)
        button("Rest between sets").assert(hasText("1:30") and hasStateDescription("1:30"))
        field("Machine settings").assert(hasText("Seat 4"))
        tap("Save")
        waitUntil { runBlocking { container.exercises.get(bench)!! }.let { it.restSec == 90 && it.settingsNote == "Seat 4" } }
    }

    @Test
    fun aRestOfZeroMeansNoTimer() {
        showLibrary()
        tap("Bench Press")
        waitFor(hasContentDescription("Rest between sets"))
        tap("Rest between sets")
        for (key in listOf("0", "Done")) tap(key)
        button("Rest between sets").assert(hasText("No rest timer"))
        tap("Save")
        waitUntil { runBlocking { container.exercises.get(bench)!! }.restSec == 0 }
    }

    @Test
    fun theKeypadIsNotBehindTheKeyboard() {
        showLibrary()
        field("Search exercises").performClick()
        waitUntil { keyboardIsOpen() }
        field("Search exercises").performTextInput("bench")
        waitForNames("Bench Press")
        tap("Bench Press")
        waitFor(hasContentDescription("Rest between sets"))
        tap("Rest between sets")
        waitUntil { !keyboardIsOpen() }
        button("Done").assertIsDisplayed()
        for (key in listOf("9", "0", "Done")) tap(key)
        tap("Cancel")
        field("Search exercises").assertIsNotFocused().assert(hasText("bench"))
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun aNewExercisesNameIsWhatTheKeyboardTypes() {
        showLibrary()
        field("Search exercises").performClick()
        field("Search exercises").performTextInput("Zercher")
        waitFor(hasText("Nothing called \"Zercher\"."))
        tap("+ New exercise")
        compose.waitForIdle()
        // To whatever has the focus, and past the keyboard app, which may still be starting.
        compose.onRoot().performKeyInput { pressKey(Key.S) }
        field("Name").assertIsFocused().assert(hasText("Zerchers"))
        tap("Cancel")
        field("Search exercises").assertIsNotFocused().assert(hasText("Zercher"))
    }

    @Test
    fun settingsAreSavedOnTheExerciseTheyBelongTo() {
        runBlocking {
            container.exercises.setSettings(bench, 60, "Seat 1")
            container.exercises.setSettings(row, 300, "Seat 9")
        }
        showLibrary()
        val hold = CompletableDeferred<Unit>()
        container.workoutWrites.add { hold.await() }
        tap("Bench Press")
        tap("Cable Row")
        hold.complete(Unit)
        waitFor(hasText("Save"))
        drainWrites()
        compose.waitForIdle()
        compose.onNode(isHeading() and hasText("Bench Press")).assertExists()
        field("Machine settings").performTextReplacement("Seat 2")
        tapAtRest("Save")
        drainWrites()
        val stored = runBlocking { listOf(bench, row).map { container.exercises.get(it)!! } }
        assertEquals(listOf(60 to "Seat 2", 300 to "Seat 9"), stored.map { it.restSec to it.settingsNote })
        // The next one opens as itself.
        tap("Cable Row")
        waitFor(hasSetTextAction() and hasText("Seat 9"))
    }

    @Test
    fun theWorkoutStaysChosenUnderItsPicker() {
        startWorkoutWith(bench)
        openAddExercise()
        compose.onNode(hasContentDescription("Workout in progress")).assertIsSelected()
        assertEquals(0, count(isSelected() and hasText("Today")))
    }

    @Test
    fun aDoubleTapOnARowAddsOnce() {
        val workoutId = startWorkoutWith(bench)
        openAddExercise()
        doubleTap("Curl")
        waitForSign("Test day")
        drainWrites()
        assertEquals(listOf(bench, curl), exercisesOf(workoutId))
    }

    @Test
    fun aDoubleTapOnCreateAddsOnce() {
        val workoutId = startWorkoutWith(bench)
        openAddExercise()
        tap("+ New exercise")
        field("Name").performTextInput("Pec Machine")
        tapAtRest("Chest")
        button("Chest").assertIsSelected()
        doubleTap("Create")
        waitForSign("Test day")
        waitUntil { exercisesOf(workoutId).size > 1 }
        drainWrites()
        assertEquals(2, exercisesOf(workoutId).size)
        assertEquals(5, runBlocking { container.exercises.observe("", null).first() }.size)
    }

    @Test
    fun aMachineNoteStopsAtFortyCharacters() {
        showLibrary()
        tap("Bench Press")
        waitFor(hasContentDescription("Machine settings"))
        field("Machine settings").performTextInput("x".repeat(45))
        field("Machine settings").assert(hasText("x".repeat(40)))
        tapAtRest("Save")
        drainWrites()
        assertEquals("x".repeat(40), runBlocking { container.exercises.get(bench)!! }.settingsNote)
    }
}
