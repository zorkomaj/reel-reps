package com.example.reel_reps.ui.today

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.lifecycle.SavedStateHandle
import com.example.reel_reps.AppContainer
import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.data.db.WorkoutWithExercises
import com.example.reel_reps.data.targetContext
import com.example.reel_reps.ui.pixel.PixelGridProvider
import com.example.reel_reps.ui.pixel.PixelOverlayHost
import com.example.reel_reps.ui.shell.AppShell
import java.time.LocalDate
import kotlin.math.abs
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

private const val TEST_DB = "today-test.db"

/** Today inside the real shell, on a database of its own. */
class TodayScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private lateinit var container: AppContainer

    @Before
    fun createDatabase() {
        targetContext().deleteDatabase(TEST_DB)
        container = AppContainer(targetContext(), TEST_DB)
    }

    @After
    fun deleteDatabase() {
        targetContext().deleteDatabase(TEST_DB)
    }

    private val isSlot = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)
    private val isTab = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)

    private fun slot(label: String) = compose.onNode(isSlot and hasText(label))

    private fun tab(label: String) = compose.onNode(isTab and hasText(label))

    /** Each routine gets one exercise of its own name. Returns the routines' ids. */
    private fun addRoutines(vararg names: String): List<Long> = runBlocking {
        names.map { name ->
            val exercise = container.exercises.createCustom("$name press", MuscleGroup.CHEST, SetKind.WEIGHT_REPS)
            container.routines.create(name).also { container.routines.setExercises(it, listOf(exercise to 2)) }
        }
    }

    /** [slot] must be one of the four at the left, or it is not there to wait for. */
    private fun showShell(slot: String = "Empty") {
        compose.setContent { PixelGridProvider { PixelOverlayHost { AppShell(container) } } }
        waitFor(isSlot and hasText(slot))
    }

    private fun waitFor(matcher: SemanticsMatcher) = compose.waitUntil(10_000) {
        compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()
    }

    private fun waitForStart(label: String) = waitFor(hasText(label))

    private fun workoutInProgress(): WorkoutWithExercises? = runBlocking { container.workouts.observeInProgress().first() }

    private fun assertWorkoutOpensAs(title: String) {
        waitFor(isHeading() and hasText(title))
        compose.onNodeWithText("Finish").assertIsDisplayed()
    }

    @Test
    fun routinesAppearAsTiles() {
        addRoutines("Push", "Legs")
        showShell()
        waitFor(isSlot and hasText("Legs"))
        val labels = compose.onAllNodes(isSlot).fetchSemanticsNodes()
            .sortedBy { it.boundsInRoot.left }
            .flatMap { node -> node.config[SemanticsProperties.Text].map { it.text } }
        assertEquals(listOf("Push", "Legs", "Empty"), labels)
        slot("Push").assertIsSelected().assert(hasContentDescription("Push, 1 exercise"))
        compose.onNodeWithText("Start Push day").assertIsDisplayed()
    }

    @Test
    fun startOpensTheWorkoutWithThatRoutine() {
        val (_, legs) = addRoutines("Push", "Legs")
        showShell()
        slot("Legs").performClick()
        waitForStart("Start Legs day")
        compose.onNodeWithText("Start Legs day").performClick()
        assertWorkoutOpensAs("Legs")
        val workout = workoutInProgress()!!
        assertEquals(legs, workout.workout.routineId)
        assertEquals("Legs", workout.workout.title)
        assertEquals(listOf("Legs press"), workout.exercises.map { it.exercise.name })
        assertEquals(2, workout.exercises.single().sets.size)
    }

    @Test
    fun emptyStartsAnEmptyWorkout() {
        addRoutines("Push")
        showShell()
        slot("Empty").performClick()
        waitForStart("Start empty workout")
        compose.onNodeWithText("Start empty workout").performClick()
        assertWorkoutOpensAs("Workout")
        val workout = workoutInProgress()!!
        assertEquals(null, workout.workout.routineId)
        assertEquals("Workout", workout.workout.title)
        assertTrue(workout.exercises.isEmpty())
    }

    @Test
    fun showsBackToWorkoutWhileOneIsRunning() {
        addRoutines("Push")
        val running = runBlocking { container.workouts.start(null, "Morning", System.currentTimeMillis()) }
        showShell()
        waitForStart("Back to workout")
        compose.onAllNodes(hasText("Start", substring = true)).assertCountEquals(0)
        compose.onNodeWithText("Back to workout").performClick()
        assertWorkoutOpensAs("Morning")
        assertEquals(running, workoutInProgress()!!.workout.id)
    }

    /** The date is the only text with a digit on the whole screen. */
    @Test
    fun noGameNumbersAreInventedInThisStage() {
        addRoutines("Push")
        showShell()
        val texts = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text)).fetchSemanticsNodes()
            .flatMap { node -> node.config[SemanticsProperties.Text].map { it.text } }
        assertEquals(listOf(dateText(LocalDate.now())), texts.filter { text -> text.any(Char::isDigit) })
        for (label in listOf("Steps today", "Caught today", "Your waters", "Stream", "Reef", "Open sea")) {
            assertTrue("$label is missing", label in texts)
        }
        assertEquals("the two panels and seven waters", 9, texts.count { it == SOON })
    }

    @Test
    fun withoutRoutinesEmptyIsSelected() {
        showShell()
        compose.onAllNodes(isSlot).assertCountEquals(1)
        slot("Empty").assertIsSelected()
        compose.onNodeWithText("Start empty workout").assertIsDisplayed()
    }

    @Test
    fun selectingASlotChangesTheStartLabel() {
        addRoutines("Push", "Leg day")
        showShell()
        waitForStart("Start Push day")
        for ((label, start) in listOf("Leg day" to "Start Leg day", "Empty" to "Start empty workout", "Push" to "Start Push day")) {
            slot(label).performClick()
            waitForStart(start)
            slot(label).assertIsSelected()
            compose.onAllNodes(isSlot and SemanticsMatcher.expectValue(SemanticsProperties.Selected, true))
                .assertCountEquals(1)
        }
        assertEquals(null, workoutInProgress())
    }

    @Test
    fun theChoiceSurvivesLeavingToday() {
        addRoutines("Push", "Legs")
        showShell()
        slot("Legs").performClick()
        waitForStart("Start Legs day")
        tab("Records").performClick()
        // Read first, so that Records is open by the time of going back.
        compose.onNode(isHeading()).assertTextEquals("Records")
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("Start Legs day").assertIsDisplayed()
        tab("Records").performClick()
        tab("Today").performClick()
        compose.onNodeWithText("Start Legs day").assertIsDisplayed()
        slot("Legs").assertIsSelected()
    }

    @Test
    fun systemBackKeepsTheScrollPosition() {
        showShell()
        compose.onNodeWithText("Open sea").performScrollTo()
        val before = compose.onNodeWithText("Open sea").fetchSemanticsNode().positionInRoot.y
        tab("Journal").performClick()
        compose.onNode(isHeading()).assertTextEquals("Journal")
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNode(isHeading()).assertTextEquals("Today")
        assertEquals(before, compose.onNodeWithText("Open sea").fetchSemanticsNode().positionInRoot.y)
    }

    @Test
    fun manyRoutinesScrollInWholeSlots() {
        addRoutines("One", "Two", "Three", "Four", "Five", "Six")
        showShell(slot = "One")
        val first = slot("One").fetchSemanticsNode().positionInRoot.x
        val row = compose.onNode(hasScrollToNodeAction())
        row.performTouchInput { swipeLeft(startX = centerX, endX = centerX - width / 6f, durationMillis = 400) }
        compose.waitForIdle()
        val lefts = compose.onAllNodes(isSlot).fetchSemanticsNodes().map { it.positionInRoot.x }
        assertTrue("no slot starts at $first: $lefts", lefts.any { abs(it - first) <= 1f })
        assertTrue("the row did not move", compose.onAllNodes(isSlot and hasText("Five")).fetchSemanticsNodes().isNotEmpty())
        repeat(3) { row.performTouchInput { swipeLeft() } }
        slot("Empty").assertIsDisplayed().performClick()
        waitForStart("Start empty workout")
    }

    @Test
    fun theGearOpensTheBackRoom() {
        var opened = 0
        val vm = TodayViewModel(container.routines, container.workouts, SavedStateHandle())
        compose.setContent {
            PixelGridProvider { TodayScreen(vm, onStart = {}, onOpenWorkout = {}, onOpenBackRoom = { opened++ }) }
        }
        val gear = compose.onNodeWithContentDescription("Back room").assertIsDisplayed()
        val atLeast = 48 * targetContext().resources.displayMetrics.density
        val bounds = gear.fetchSemanticsNode().touchBoundsInRoot
        assertTrue("$bounds is smaller than $atLeast", bounds.width >= atLeast - .5f && bounds.height >= atLeast - .5f)
        gear.performClick()
        compose.runOnIdle { assertEquals(1, opened) }
    }
}
