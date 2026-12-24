package com.example.reel_reps.ui.workout

import android.content.Intent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.core.app.ActivityScenario
import com.example.reel_reps.MainActivity
import com.example.reel_reps.data.targetContext
import com.example.reel_reps.ui.pixel.KEYPAD_VALUE_TAG
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** The screen on the demo's sample workout, through the real activity and shell. */
class WorkoutScreenTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private var scenario: ActivityScenario<MainActivity>? = null

    @After
    fun close() {
        scenario?.close()
    }

    private fun open(demo: String) {
        scenario = ActivityScenario.launch(
            Intent(targetContext(), MainActivity::class.java).putExtra("demo", demo),
        )
    }

    private fun openWorkout() {
        open("workout")
        waitFor(hasContentDescription("Set 1 kg"))
    }

    private fun waitFor(matcher: SemanticsMatcher) = waitUntil { count(matcher) > 0 }

    private fun waitUntil(condition: () -> Boolean) = compose.waitUntil(20_000, condition)

    private fun count(matcher: SemanticsMatcher) = compose.onAllNodes(matcher).fetchSemanticsNodes().size

    private fun tickOf(set: String) = compose.onNode(isToggleable() and hasContentDescription("Set $set done"))

    private fun cell(set: String, unit: String) = compose.onNode(hasContentDescription("Set $set $unit"))

    /** Not the box with the typed value, which can read the same. */
    private fun key(text: String) = compose.onNode(hasText(text) and hasClickAction())

    private fun waitForCell(set: String, unit: String, text: String) =
        waitFor(hasContentDescription("Set $set $unit") and hasText(text))

    private fun waitForDone(set: String) = waitFor(isOn() and hasContentDescription("Set $set done"))

    private val list get() = compose.onNode(hasScrollToNodeAction())

    @Test
    fun showsTableHeadings() {
        openWorkout()
        for (heading in listOf("Set", "Previous", "KG", "Reps", "Done")) {
            compose.onNodeWithText(heading).assertIsDisplayed()
        }
    }

    @Test
    fun previousColumnShowsLastBest() {
        openWorkout()
        compose.onAllNodes(hasText("45 × 10")).assertCountEquals(3)
        compose.onNodeWithText("Best of last 3: 3 × 10 @ 45 kg").assertExists()
        list.performScrollToNode(hasText("Chest Fly (Machine)"))
        compose.onNodeWithText("3 sets · last 3 × 12 @ 32 kg").assertExists()
    }

    @Test
    fun noRowLooksDoneBeforeTicking() {
        openWorkout()
        compose.onAllNodes(isToggleable()).assertCountEquals(3)
        compose.onAllNodes(isOn()).assertCountEquals(0)
    }

    @Test
    fun tickingMarksTheRowDoneAndShowsOutcome() {
        openWorkout()
        tickOf("1").performClick()
        waitForDone("1")
        compose.onAllNodes(isOn()).assertCountEquals(1)
        compose.onNodeWithText("Matched your best · cast into the Coast").assertExists()
        compose.onNodeWithText("+15 XP").assertExists()
        compose.onNodeWithText("450 kg").assertExists()
        compose.onNodeWithText("1 / 9").assertExists()
    }

    @Test
    fun tappingADoneTickUnticksIt() {
        openWorkout()
        tickOf("1").performClick()
        waitForDone("1")
        tickOf("1").performClick()
        waitUntil { count(isOn()) == 0 }
        compose.onNodeWithText("0 / 9").assertExists()
    }

    @Test
    fun tickTargetIsAtLeast48dp() {
        openWorkout()
        for (set in listOf("1", "2", "3")) assertAtLeast48dp(tickOf(set))
        assertAtLeast48dp(compose.onNodeWithText("Finish"))
        assertAtLeast48dp(compose.onNodeWithText("Seat 4 · Pin 7"))
        cell("1", "kg").performClick()
        for (key in listOf("1", "0", ",", "−2.5", "Done")) assertAtLeast48dp(key(key))
    }

    private fun assertAtLeast48dp(node: SemanticsNodeInteraction) {
        val atLeast = 48 * targetContext().resources.displayMetrics.density
        val bounds: Rect = node.fetchSemanticsNode().touchBoundsInRoot
        // Half a pixel, because the area is laid out in whole ones.
        assertTrue("$bounds is smaller than $atLeast", bounds.width >= atLeast - .5f && bounds.height >= atLeast - .5f)
    }

    @Test
    fun keypadCommaEntrySavesHalfKilos() {
        openWorkout()
        cell("1", "kg").performClick()
        for (key in listOf("4", "7", ",", "5", "Done")) key(key).performClick()
        waitForCell("1", "kg", "47.5")
        cell("2", "kg").assert(hasText("45"))
        cell("1", "reps").assert(hasText("10"))
    }

    @Test
    fun keypadMinusLowersWeight() {
        openWorkout()
        cell("1", "kg").performClick()
        key("−2.5").performClick()
        key("Done").performClick()
        waitForCell("1", "kg", "42.5")
    }

    @Test
    fun keypadStaysOpenOnAnUnparsableValue() {
        openWorkout()
        cell("1", "kg").performClick()
        repeat(2) { compose.onNode(hasContentDescription("Delete")).performClick() }
        key("Done").performClick()
        val value = compose.onNodeWithTag(KEYPAD_VALUE_TAG)
        value.assertIsDisplayed().assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Error))
        key("5").performClick()
        value.assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Error))
        key("Done").performClick()
        waitForCell("1", "kg", "5")
    }

    @Test
    fun keypadDoesNotEmptyADoneSet() {
        openWorkout()
        tickOf("1").performClick()
        waitForDone("1")
        cell("1", "reps").performClick()
        key("0").performClick()
        key("Done").performClick()
        compose.onNodeWithTag(KEYPAD_VALUE_TAG).assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Error))
        pressBack()
        waitForCell("1", "reps", "10")
        tickOf("1").assertIsOn()
    }

    @Test
    fun keypadIsLeftWithoutSaving() {
        openWorkout()
        for (leave in listOf(::pressBack, ::touchTopLeft)) {
            cell("1", "kg").performClick()
            key("9").performClick()
            leave()
            waitUntil { count(hasText("Done") and hasClickAction()) == 0 }
            cell("1", "kg").assert(hasText("45"))
        }
    }

    private fun pressBack() {
        scenario!!.onActivity { it.onBackPressedDispatcher.onBackPressed() }
    }

    private fun touchTopLeft() {
        compose.onNode(isRoot()).performTouchInput {
            down(percentOffset(.5f, .2f))
            up()
        }
    }

    @Test
    fun aSetWithoutAValueIsMarkedAndStaysUsable() {
        openWorkout()
        cell("1", "reps").performClick()
        key("0").performClick()
        key("Done").performClick()
        waitForCell("1", "reps", "0")
        tickOf("1").performClick()
        val marked = hasContentDescription("Set 1 reps") and SemanticsMatcher.keyIsDefined(SemanticsProperties.Error)
        waitFor(marked)
        cell("1", "kg").assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Error))
        compose.onAllNodes(isOn()).assertCountEquals(0)
        cell("1", "reps").performClick()
        key("8").performClick()
        key("Done").performClick()
        waitUntil { count(marked) == 0 }
        tickOf("1").performClick()
        waitForDone("1")
    }

    @Test
    fun machineSettingsAreEditedInOneLine() {
        openWorkout()
        compose.onNodeWithText("Seat 4 · Pin 7").performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("Seat 2 · Pin 5")
        compose.onNodeWithText("Save").performClick()
        waitFor(hasText("Seat 2 · Pin 5") and hasClickAction())
        compose.onNodeWithText("Save").assertDoesNotExist()
    }

    @Test
    fun addSetAddsARow() {
        openWorkout()
        compose.onNodeWithText("Swap machine").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("+ Add set").performClick()
        waitForCell("4", "kg", "45")
    }

    /** What is already ticked stays on the screen when the next exercise's turn comes. */
    @Test
    fun aFinishedExerciseStaysAboveTheNextOne() {
        openWorkout()
        for (set in listOf("1", "2", "3")) {
            tickOf(set).performScrollTo().performClick()
            waitForDone(set)
        }
        list.performScrollToNode(hasText("Best of last 3: 3 × 12 @ 32 kg"))
        list.performScrollToNode(hasText("Chest Press (Machine)"))
        compose.onNodeWithText("Chest Press (Machine)").assertIsDisplayed()
    }

    @Test
    fun finishWithUntickedSetsAsksFirst() {
        openWorkout()
        tickOf("1").performClick()
        waitForDone("1")
        compose.onNodeWithText("Finish").performClick()
        // Two of the first exercise and three of each of the others.
        compose.onNodeWithText("8 sets are not ticked and will be dropped.").assertIsDisplayed()
        compose.onNodeWithText("Go back").performClick()
        tickOf("1").assertIsOn()
        compose.onNodeWithText("Finish").performClick()
        key("Finish").performClick()
        waitFor(isHeading() and hasText("Today"))
        waitFor(hasContentDescription("Start workout"))
    }

    @Test
    fun finishWithNothingTickedOffersToDiscard() {
        openWorkout()
        compose.onNodeWithText("Finish").performClick()
        compose.onNodeWithText("Discard workout?").assertIsDisplayed()
        compose.onNodeWithText("Go back").performClick()
        compose.onNode(isHeading() and hasText("Push day")).assertIsDisplayed()
        compose.onNodeWithText("Finish").performClick()
        compose.onNodeWithText("Discard").performClick()
        waitFor(isHeading() and hasText("Today"))
        waitFor(hasContentDescription("Start workout"))
    }

    @Test
    fun lastButtonIsNotCoveredByTheBottomBar() {
        openWorkout()
        list.performScrollToNode(hasText("+ Add exercise"))
        repeat(3) { list.performTouchInput { swipeUp() } }
        val button = compose.onNodeWithText("+ Add exercise").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val ring = compose.onNode(hasContentDescription("Workout in progress")).fetchSemanticsNode().boundsInRoot
        assertTrue("$button reaches the bar at ${ring.top}", button.bottom < ring.top)
    }

    @Test
    fun otherKindsHaveTheirOwnColumns() {
        open("workout-kinds")
        waitFor(hasText("+KG"))
        compose.onNodeWithText("+5 × 10").assertExists()
        cell("W", "reps").assertExists()
        compose.onNode(hasText("W")).assertIsDisplayed()
        list.performScrollToNode(hasText("Assist"))
        compose.onAllNodes(hasText("25 × 8")).fetchSemanticsNodes().let { assertEquals(2, it.size) }
        list.performScrollToNode(hasText("Sec"))
        compose.onNode(hasContentDescription("Set 2 seconds")).performScrollTo().performClick()
        key("+5").performClick()
        key("Done").performClick()
        waitForCell("2", "seconds", "45")
    }

    @Test
    fun saysSoWhenThereIsNoWorkout() {
        open("today")
        waitFor(hasContentDescription("Start workout"))
        compose.onNode(hasContentDescription("Start workout")).performClick()
        waitFor(hasText("No workout in progress"))
        compose.onNodeWithText("Start one from Today").assertIsDisplayed()
        compose.onNode(isHeading()).assertTextEquals("Workout")
        compose.onNodeWithText("Finish").assertDoesNotExist()
        compose.onNodeWithText("Next rest").assertDoesNotExist()
    }
}
