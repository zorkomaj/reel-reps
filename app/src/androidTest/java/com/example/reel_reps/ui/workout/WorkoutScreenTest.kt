package com.example.reel_reps.ui.workout

import android.content.Intent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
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
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.core.app.ActivityScenario
import com.example.reel_reps.AppContainer
import com.example.reel_reps.MainActivity
import com.example.reel_reps.data.db.SetEntryEntity
import com.example.reel_reps.data.targetContext
import com.example.reel_reps.ui.pixel.KEYPAD_VALUE_TAG
import com.example.reel_reps.ui.pixel.Pal
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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

    /** The description takes the place of the text for a screen reader. */
    @Test
    fun numberBoxesSpeakTheirValue() {
        openWorkout()
        cell("1", "kg").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "45"))
        cell("1", "reps").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "10"))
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

    /** Taps "+ Add set" and lets less time pass than between the taps of a double tap, but enough for the new row. */
    private fun tapAddSetAndWaitForItsRow(): Offset {
        openWorkout()
        list.performScrollToIndex(2) // far from the bottom bar
        // Its left end, where the number of the new row will be, which opens the menu of the set.
        val button = compose.onNodeWithText("+ Add set").fetchSemanticsNode().boundsInRoot
        val place = button.centerLeft + Offset(button.width / 10, 0f)
        compose.mainClock.autoAdvance = false
        tapAt(place)
        repeat(10) {
            Thread.sleep(50) // for the database, which does not follow the test's clock
            compose.mainClock.advanceTimeByFrame()
        }
        cell("4", "kg").assertExists()
        return place
    }

    private fun tapAt(place: Offset) = compose.onNode(isRoot()).performTouchInput { click(place) }

    private fun shownContainer(): AppContainer {
        var container: AppContainer? = null
        scenario!!.onActivity { container = it.shownContainer }
        return container!!
    }

    /** As stored, once every change made so far is written. */
    private fun storedSets(): List<SetEntryEntity> = runBlocking {
        val container = shownContainer()
        container.workoutWrites.addAndAwait {}
        container.workouts.observeInProgress().first()!!.exercises.first().sets
    }

    private fun setsOfTheFirstExercise(): Int = storedSets().size

    /**
     * Puts away what the casts so far have caught, which is shown over the screen and takes its place for
     * a screen reader too. The dice decide whether there is anything. A tick lands the cast before it.
     */
    private fun seeTheCatches() {
        val container = shownContainer()
        runBlocking { container.workoutWrites.addAndAwait {} }
        val keepLifting = hasText("Keep lifting") and hasClickAction()
        waitUntil {
            if (count(keepLifting) > 0) compose.onNode(keepLifting).performClick()
            count(keepLifting) == 0 && runBlocking { container.gameReads.unseen.first() }.isEmpty()
        }
        compose.mainClock.advanceTimeBy(400) // the screen takes no taps just after
    }

    /** As at the end of a rest, so that the next tick has nothing to land. */
    private fun landAndSeeTheCatch() {
        val container = shownContainer()
        runBlocking { container.workoutWrites.addAndAwait { container.gameWriter.landWaiting(fullRest = false) } }
        seeTheCatches()
    }

    @Test
    fun aDoubleTapAddsOneSet() {
        val place = tapAddSetAndWaitForItsRow()
        tapAt(place) // where the new row is by now
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        assertEquals(4, setsOfTheFirstExercise())
        compose.onNodeWithTag(KEYPAD_VALUE_TAG).assertDoesNotExist()
        compose.onNode(hasText("Close") and hasClickAction()).assertDoesNotExist()

        compose.mainClock.advanceTimeBy(400)
        val add = compose.onNodeWithText("+ Add set").fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
        compose.runOnUiThread { repeat(2) { add() } } // with nothing drawn between the two
        waitFor(hasContentDescription("Set 5 kg"))
        assertEquals(5, setsOfTheFirstExercise())
    }

    @Test
    fun aTickRightAfterAddingASetCounts() {
        tapAddSetAndWaitForItsRow()
        tickOf("4").performClick()
        compose.mainClock.autoAdvance = true
        waitForDone("4")
    }

    /** Ticks a set and lets less time pass than between the taps of a double tap, but enough to draw it done. */
    private fun tickAndSeeItDone(set: String = "1") {
        if (scenario == null) openWorkout()
        compose.mainClock.autoAdvance = false
        val tappedAt = compose.mainClock.currentTime
        tickOf(set).performClick()
        var looks = 0
        waitUntil {
            // The database does not follow the test's clock, so that one moves more slowly than the real one.
            if (++looks % 5 == 0) compose.mainClock.advanceTimeByFrame()
            count(isOn() and hasContentDescription("Set $set done")) > 0
        }
        val passed = compose.mainClock.currentTime - tappedAt
        assertTrue("drawn only after $passed ms", passed < 300)
    }

    /** The clock goes on by itself again. */
    private fun letTimePass() {
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
    }

    @Test
    fun aDoubleTapOnTheTickLogsTheSet() {
        tickAndSeeItDone()
        tickOf("1").performClick()
        tickOf("2").performClick() // another set is not held up
        letTimePass()
        seeTheCatches()
        waitForDone("2")
        val sets = storedSets()
        assertEquals(listOf(true, true, false), sets.map { it.doneAtMs != null })
        assertEquals(sets[1].id, shownContainer().restTimer.state.value?.setId)
        tickOf("1").assertIsOn()
    }

    @Test
    fun aDoubleTapOnTheTickKeepsItsRest() {
        tickAndSeeItDone()
        storedSets() // the rest starts just after the tick is stored
        val rest = shownContainer().restTimer.state.value
        tickOf("1").performClick()
        letTimePass()
        val first = storedSets().first()
        assertTrue("still done", first.doneAtMs != null)
        assertEquals(first.id, rest?.setId)
        assertEquals(rest, shownContainer().restTimer.state.value)
    }

    /** The rest scrolls the list, which can bring an earlier set under the finger. */
    @Test
    fun aDoubleTapThatLandsOnAnEarlierSetLeavesItLogged() {
        tickAndSeeItDone("1")
        letTimePass()
        landAndSeeTheCatch()
        tickAndSeeItDone("2")
        tickOf("1").performClick()
        letTimePass()
        assertEquals(listOf(true, true, false), storedSets().map { it.doneAtMs != null })

        compose.mainClock.advanceTimeBy(400)
        tickOf("1").performClick()
        waitUntil { count(isOn()) == 1 }
        assertEquals(listOf(false, true, false), storedSets().map { it.doneAtMs != null })
    }

    @Test
    fun aLaterTapOnTheTickUnticksAndEndsTheRest() {
        tickAndSeeItDone()
        compose.mainClock.advanceTimeBy(400)
        tickOf("1").performClick()
        letTimePass()
        waitUntil { count(isOn()) == 0 }
        assertEquals(null, storedSets().first().doneAtMs)
        assertEquals(null, shownContainer().restTimer.state.value)
    }

    /** What is already ticked stays on the screen when the next exercise's turn comes. */
    @Test
    fun aFinishedExerciseStaysAboveTheNextOne() {
        openWorkout()
        for (set in listOf("1", "2", "3")) {
            tickOf(set).performScrollTo().performClick()
            seeTheCatches()
            waitForDone(set)
        }
        list.performScrollToNode(hasText("Best of last 3: 3 × 12 @ 32 kg"))
        list.performScrollToNode(hasText("Chest Press (Machine)"))
        compose.onNodeWithText("Chest Press (Machine)").assertIsDisplayed()
    }

    /** The third exercise, so that the second one stays in the list of those to come. */
    @Test
    fun anUpNextRowOpensThatExerciseInItsPlace() {
        openWorkout()
        val row = hasContentDescription("Open Triceps Rope Pushdown, 3 sets, last 3 × 12 @ 20 kg") and hasClickAction()
        list.performScrollToNode(row)
        assertAtLeast48dp(compose.onNode(row))
        compose.onNode(row).performScrollTo().performClick()
        waitUntil { count(row) == 0 }
        list.performScrollToNode(isHeading() and hasText("Triceps Rope Pushdown"))
        list.performScrollToNode(hasText("20 × 12"))
        // The first exercise may still be composed above it.
        compose.onAllNodes(isToggleable() and hasContentDescription("Set 1 done")).onLast()
            .performScrollTo().performClick()
        waitForDone("1")
        compose.onAllNodes(hasText("20 × 12")).assertCountEquals(3)
        list.performScrollToNode(hasContentDescription("Open Chest Fly (Machine), 3 sets, last 3 × 12 @ 32 kg"))
        list.performScrollToNode(isHeading() and hasText("Chest Press (Machine)"))
        list.performScrollToNode(hasText("45 × 10"))
        compose.onAllNodes(hasText("45 × 10")).onFirst().assertIsDisplayed()
        compose.onNodeWithText("1 / 9").assertExists()
    }

    private fun options(set: String) = hasContentDescription("$set options") and hasClickAction()

    private fun chooseFor(set: String, option: String) {
        compose.onNode(options(set)).performScrollTo().performClick()
        key(option).performClick()
    }

    @Test
    fun aSetIsMarkedAsWarmupAndBack() {
        openWorkout()
        assertAtLeast48dp(compose.onNode(options("Set 1")))
        compose.onNode(options("Set 1")).performClick()
        compose.onNode(isHeading() and hasText("Set 1")).assertIsDisplayed()
        key("Close").performClick()
        chooseFor("Set 1", "Warm-up set")
        waitFor(options("Warm-up set") and hasText("W"))
        compose.onNode(options("Set 1")).assert(hasText("1"))
        compose.onNode(options("Set 2")).assert(hasText("2"))
        compose.onNode(options("Set 3")).assertDoesNotExist()
        compose.onNodeWithText("0 / 8").assertExists()
        chooseFor("Warm-up set", "Working set")
        waitFor(options("Set 3"))
        compose.onNode(options("Warm-up set")).assertDoesNotExist()
    }

    @Test
    fun aSetThatIsNotDoneIsRemovedAtOnce() {
        openWorkout()
        chooseFor("Set 2", "Remove set")
        waitUntil { count(options("Set 3")) == 0 }
        compose.onNode(options("Set 2")).assertExists()
        compose.onNodeWithText("0 / 8").assertExists()
    }

    @Test
    fun removingALoggedSetAsksFirst() {
        openWorkout()
        tickOf("1").performClick()
        waitForDone("1")
        chooseFor("Set 1", "Remove set")
        compose.onNodeWithText("This set is logged. Remove it?").assertIsDisplayed()
        key("Keep").performClick()
        tickOf("1").assertIsOn()
        compose.onNodeWithText("1 / 9").assertExists()
        chooseFor("Set 1", "Remove set")
        key("Remove").performClick()
        waitFor(hasText("0 / 8"))
        compose.onAllNodes(isOn()).assertCountEquals(0)
    }

    @Test
    fun removingTheLastSetAsksAboutTheExercise() {
        openWorkout()
        for (left in listOf("0 / 8", "0 / 7")) {
            chooseFor("Set 1", "Remove set")
            waitFor(hasText(left))
        }
        chooseFor("Set 1", "Remove set")
        val question = "Remove Chest Press (Machine) from this workout?"
        compose.onNodeWithText(question).assertIsDisplayed()
        key("Keep").performClick()
        compose.onNodeWithText("0 / 7").assertExists()
        chooseFor("Set 1", "Remove set")
        key("Remove").performClick()
        waitFor(hasText("0 / 6"))
        compose.onNodeWithText("Chest Press (Machine)").assertDoesNotExist()
        compose.onNode(isHeading() and hasText("Chest Fly (Machine)")).assertExists()
    }

    @Test
    fun aTickedRowEndsFullyDone() {
        openWorkout()
        tickOf("1").performClick()
        waitForDone("1")
        compose.mainClock.advanceTimeBy(400)
        val pixels = compose.onNode(options("Set 1")).captureToImage().toPixelMap()
        assertEquals(Pal.leaf, pixels[1, 1])
    }

    @Test
    fun comingBackOpensAtTheCurrentExercise() {
        openWorkout()
        for (set in listOf("1", "2", "3")) {
            tickOf(set).performScrollTo().performClick()
            seeTheCatches()
            waitForDone(set)
        }
        // From the top, so that a remembered place in the list cannot pass for the right one.
        list.performScrollToNode(hasText("Reel in"))
        compose.onNodeWithText("Today").performClick()
        waitFor(isHeading() and hasText("Today"))
        compose.onNode(hasContentDescription("Workout in progress")).performClick()
        val header = isHeading() and hasText("Chest Fly (Machine)")
        waitFor(header)
        compose.onNode(header).assertIsDisplayed()
        // At the top of the list, not merely somewhere on the screen.
        val window = compose.onNode(isRoot()).fetchSemanticsNode().boundsInRoot
        val top = compose.onNode(header).fetchSemanticsNode().boundsInRoot.top
        assertTrue("header at $top of ${window.height}", top < window.height / 4)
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
        waitUntil { runBlocking { shownContainer().workouts.observeInProgress().first() } == null }
        seeTheCatches() // what the set brought is shown over the summary
        waitFor(isHeading() and hasText("Workout done"))
        pressBack()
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
