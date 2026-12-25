package com.example.reel_reps.ui.workout

import android.os.SystemClock
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextEquals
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
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextRange
import androidx.core.app.ActivityOptionsCompat
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.test.platform.app.InstrumentationRegistry
import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.data.ExerciseRepository
import com.example.reel_reps.data.NOW
import com.example.reel_reps.data.WorkoutRepository
import com.example.reel_reps.data.WriteQueue
import com.example.reel_reps.data.db.AppDatabase
import com.example.reel_reps.data.inMemoryDatabase
import com.example.reel_reps.rest.FakeRestAlarms
import com.example.reel_reps.rest.FakeRestNotifier
import com.example.reel_reps.rest.RestTimer
import com.example.reel_reps.ui.pixel.LocalReducedMotion
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelGridProvider
import com.example.reel_reps.ui.pixel.PixelOverlayHost
import kotlin.math.abs
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

private const val NOT_SAVED = "Could not save. Try again."

/** Ways out of a workout, and out of its sets, on a write queue that the test can hold up. One exercise with three sets. */
class WorkoutLeavingTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var db: AppDatabase
    private lateinit var workouts: WorkoutRepository
    private lateinit var exercises: ExerciseRepository
    private lateinit var writeScope: CoroutineScope
    private lateinit var writes: WriteQueue
    private lateinit var exerciseId: String
    private val store = ViewModelStore()
    private lateinit var viewModel: WorkoutViewModel
    private val alarms = FakeRestAlarms()
    private val notifier = FakeRestNotifier()

    @Volatile
    private var now = NOW + 1

    @Volatile
    private var timesLeft = 0
    private var reducedMotion = false

    @Before
    fun setUp() {
        db = inMemoryDatabase()
        workouts = WorkoutRepository(db)
        exercises = ExerciseRepository(db)
        writeScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        writes = WriteQueue(writeScope)
        runBlocking {
            exerciseId = exercises.createCustom("Bench", MuscleGroup.CHEST, SetKind.WEIGHT_REPS)
            val entryId = workouts.addExercise(workouts.start(null, "Today", NOW), exerciseId, NOW)
            for (set in workouts.observeInProgress().first()!!.exercises.single { it.entry.id == entryId }.sets) {
                workouts.updateSet(set.id, 45.0, 10, null)
            }
        }
    }

    @After
    fun tearDown() {
        val job = viewModel.viewModelScope.coroutineContext.job
        store.clear()
        // A query still running when the database closes would crash the test process.
        runBlocking {
            job.join()
            writeScope.coroutineContext.job.cancelAndJoin()
        }
        db.close()
    }

    private fun show() {
        createViewModel()
        compose.setContent { Screen() }
        waitFor(tick("1"))
    }

    private fun createViewModel() {
        val rest = RestTimer(db, writes, alarms, notifier) { now }
        val factory = viewModelFactory { initializer { WorkoutViewModel(workouts, exercises, writes, rest) { now } } }
        viewModel = ViewModelProvider(store, factory)[WorkoutViewModel::class.java]
    }

    @Composable
    private fun Screen() = CompositionLocalProvider(LocalReducedMotion provides reducedMotion) {
        PixelGridProvider {
            PixelOverlayHost { WorkoutScreen(viewModel, onPickExercise = {}, onFinished = { timesLeft++ }) }
        }
    }

    private fun tick(set: String) = isToggleable() and hasContentDescription("Set $set done")

    private fun waitFor(matcher: SemanticsMatcher) =
        waitUntil { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }

    private fun waitUntil(condition: () -> Boolean) = compose.waitUntil(20_000, condition)

    private fun button(text: String) = compose.onNode(hasText(text) and hasClickAction())

    /** Nothing asked for from now on is written until the returned gate is completed. */
    private fun holdWrites() = CompletableDeferred<Unit>().also { gate -> writes.add { gate.await() } }

    private fun storedDoneSets() = runBlocking {
        workouts.observeInProgress().first()?.exercises?.flatMap { it.sets }?.count { it.doneAtMs != null }
    }

    @Test
    fun theQuestionFollowsATickThatComesLate() {
        show()
        val gate = holdWrites()
        compose.onNode(tick("1")).performClick()
        button("Finish").performClick()
        button("Discard").assertIsDisplayed()
        gate.complete(Unit)
        waitFor(hasText("2 sets are not ticked and will be dropped."))
        button("Discard").assertDoesNotExist()
        compose.onNodeWithText("Finish workout?").assertIsDisplayed()
    }

    @Test
    fun discardNeverTakesASetTickedJustBefore() {
        show()
        val gate = holdWrites()
        compose.onNode(tick("1")).performClick()
        button("Finish").performClick()
        button("Discard").performClick()
        gate.complete(Unit)
        waitFor(hasText("2 sets are not ticked and will be dropped."))
        assertEquals(1, storedDoneSets())
        assertEquals(0, timesLeft)
        button("Finish").performClick()
        waitUntil { timesLeft == 1 }
    }

    @Test
    fun discardWithNothingTickedLeaves() {
        show()
        button("Finish").performClick()
        button("Discard").performClick()
        waitUntil { timesLeft == 1 }
        assertEquals(null, storedDoneSets())
    }

    @Test
    fun finishDoesNotAskWhenEverySetIsTicked() {
        show()
        for (set in listOf("1", "2", "3")) {
            compose.onNode(tick(set)).performClick()
            waitFor(tick(set) and isOn())
        }
        button("Finish").performClick()
        waitUntil { timesLeft == 1 }
        assertEquals(null, storedDoneSets())
    }

    @Test
    fun twoConfirmsInOneFrameLeaveOnce() {
        show()
        compose.onNode(tick("1")).performClick()
        waitFor(tick("1") and isOn())
        button("Finish").performClick()
        val confirm = button("Finish").fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
        compose.runOnUiThread {
            confirm()
            confirm()
        }
        waitUntil { timesLeft > 0 }
        // Both calls would have gone through the queue by the time this has.
        runBlocking { writes.addAndAwait {} }
        compose.waitForIdle()
        assertEquals(1, timesLeft)
    }

    @Test
    fun aFailedFinishStaysOnTheScreen() {
        show()
        compose.onNode(tick("1")).performClick()
        waitFor(tick("1") and isOn())
        runBlocking { writeScope.coroutineContext.job.cancelAndJoin() } // Every write fails from here.
        repeat(2) {
            button("Finish").performClick()
            button("Finish").performClick()
            waitFor(hasText(NOT_SAVED))
            button("OK").performClick()
            compose.onNodeWithText(NOT_SAVED).assertDoesNotExist()
        }
        assertEquals(0, timesLeft)
        compose.onNode(tick("1") and isOn()).assertIsDisplayed()
    }

    @Test
    fun aFailedDiscardOrRemovalSaysSo() {
        show()
        runBlocking { writeScope.coroutineContext.job.cancelAndJoin() }
        button("Finish").performClick()
        button("Discard").performClick()
        waitFor(hasText(NOT_SAVED))
        button("OK").performClick()
        openOptions("1")
        button("Remove set").performClick()
        waitFor(hasText(NOT_SAVED))
        button("OK").performClick()
        compose.onNode(tick("1")).assertIsDisplayed()
        assertEquals(0, timesLeft)
    }

    private fun openOptions(set: String) = compose.onNode(hasContentDescription("Set $set options")).performClick()

    @Test
    fun removingASetTickedJustBeforeAsks() {
        show()
        val gate = holdWrites()
        compose.onNode(tick("1")).performClick()
        openOptions("1")
        button("Remove set").performClick()
        gate.complete(Unit)
        waitFor(hasText("This set is logged. Remove it?"))
        assertEquals(1, storedDoneSets())
        button("Remove").performClick()
        waitUntil { storedDoneSets() == 0 }
        waitUntil { compose.onAllNodes(tick("3")).fetchSemanticsNodes().isEmpty() }
    }

    /** Three removals in the time of one: the last set is still there, and the question is about the exercise. */
    @Test
    fun removingTheLastSetTickedJustBeforeAsksAboutBoth() {
        show()
        for (left in listOf("2", "1")) {
            openOptions("1")
            button("Remove set").performClick()
            waitUntil { compose.onAllNodes(tick("${left.toInt() + 1}")).fetchSemanticsNodes().isEmpty() }
        }
        val gate = holdWrites()
        compose.onNode(tick("1")).performClick()
        openOptions("1")
        button("Remove set").performClick()
        gate.complete(Unit)
        waitFor(hasText("Remove Bench and its logged set?"))
        assertEquals(1, storedDoneSets())
        button("Keep").performClick()
        compose.onNode(tick("1") and isOn()).assertIsDisplayed()
    }

    /** The question comes up where the menu was, with Remove below the menu's own button. */
    @Test
    fun aDoubleTapOnRemoveSetDoesNotAnswerTheQuestion() {
        show()
        compose.onNode(tick("1")).performClick()
        waitFor(tick("1") and isOn())
        openOptions("1")
        val menuButton = button("Remove set").fetchSemanticsNode().boundsInRoot
        button("Remove set").performClick()
        waitFor(hasText("This set is logged. Remove it?"))
        val both = menuButton.intersect(button("Remove").fetchSemanticsNode().boundsInRoot)
        assertTrue("$both", both.width > 0 && both.height > 0)
        button("Keep").performClick()
        openOptions("1")
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        val tapThere = { compose.onNode(isRoot()).performTouchInput { click(both.center) } }
        tapThere()
        waitUntil {
            compose.mainClock.advanceTimeByFrame()
            compose.onAllNodes(hasText("This set is logged. Remove it?")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.mainClock.advanceTimeBy(100) // as fast as a double tap is
        tapThere()
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        runBlocking { writes.addAndAwait {} }
        compose.onNodeWithText("This set is logged. Remove it?").assertIsDisplayed()
        assertEquals(1, storedDoneSets())
    }

    private fun tapAt(spot: Offset) = compose.onNode(isRoot()).performTouchInput { click(spot) }

    /** With the test's clock held, so that the next tap can come as fast as in a double tap. */
    private fun advanceUntil(condition: () -> Boolean) = waitUntil {
        compose.mainClock.advanceTimeByFrame()
        condition()
    }

    private fun shows(text: String) = compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()

    /** The menu's own button lies over the Done column, where one tap un-ticks a logged set. */
    @Test
    fun aDoubleTapThatClosesAMenuDoesNotUntickASet() {
        show()
        for (set in listOf("1", "2", "3")) {
            compose.onNode(tick(set)).performClick()
            waitFor(tick(set) and isOn())
        }
        val ticks = compose.onAllNodes(isToggleable()).fetchSemanticsNodes().map { it.boundsInRoot }
        openOptions("1")
        val close = button("Close").fetchSemanticsNode().boundsInRoot
        val both = ticks.map { it.intersect(close) }.firstOrNull { it.width > 0 && it.height > 0 }
        assertNotNull("no tick under $close: $ticks", both)

        compose.mainClock.autoAdvance = false
        tapAt(both!!.center)
        advanceUntil { !shows("Close") }
        compose.mainClock.advanceTimeBy(100)
        tapAt(both.center)
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        runBlocking { writes.addAndAwait {} }
        assertEquals("ticked after a double tap", 3, storedDoneSets())

        tapAt(both.center)
        waitUntil { storedDoneSets() == 2 }
    }

    /** The set is ticked while the question about its exercise is open, so the question changes. */
    @Test
    fun aQuestionThatChangesTakesNoTapAtFirst() {
        show()
        for (left in listOf(2, 1)) {
            openOptions("1")
            button("Remove set").performClick()
            // Behind an open menu there are no ticks at all, so the one that stays has to be back.
            waitFor(tick("$left"))
            waitUntil { compose.onAllNodes(tick("${left + 1}")).fetchSemanticsNodes().isEmpty() }
        }
        openOptions("1")
        button("Remove set").performClick()
        waitFor(hasText("Remove Bench from this workout?"))
        compose.waitForIdle()
        val keep = button("Keep").fetchSemanticsNode().boundsInRoot.center
        compose.mainClock.autoAdvance = false
        viewModel.tick(viewModel.state.value!!.exercises.single().sets.single().id)
        val changed = "Remove Bench and its logged set?"
        advanceUntil { shows(changed) }
        compose.mainClock.advanceTimeBy(100)
        tapAt(keep)
        repeat(3) { compose.mainClock.advanceTimeByFrame() }
        compose.onNodeWithText(changed).assertIsDisplayed()
        compose.mainClock.advanceTimeBy(400)
        tapAt(keep)
        compose.mainClock.autoAdvance = true
        waitUntil { !shows(changed) }
    }

    @Test
    fun theFailureMessageTakesNoTapAtFirst() {
        show()
        runBlocking { writeScope.coroutineContext.job.cancelAndJoin() }
        button("Finish").performClick()
        button("Discard").performClick()
        waitFor(hasText(NOT_SAVED))
        val ok = button("OK").fetchSemanticsNode().boundsInRoot.center
        button("OK").performClick()
        button("Finish").performClick()
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        button("Discard").performClick()
        advanceUntil { shows(NOT_SAVED) }
        compose.mainClock.advanceTimeBy(100)
        tapAt(ok)
        repeat(3) { compose.mainClock.advanceTimeByFrame() }
        compose.onNodeWithText(NOT_SAVED).assertIsDisplayed()
        compose.mainClock.advanceTimeBy(400)
        tapAt(ok)
        compose.mainClock.autoAdvance = true
        waitUntil { !shows(NOT_SAVED) }
    }

    private fun setRestSec(seconds: Int) = runBlocking { exercises.setRestSec(exerciseId, seconds) }

    /** The phone's time and the test's own go on together. */
    private fun letPass(ms: Long) {
        now += ms
        compose.mainClock.advanceTimeBy(maxOf(200, minOf(ms, 5_000)))
        compose.waitForIdle()
    }

    @Test
    fun aRestCountsDownAndSaysWhenItIsOver() {
        setRestSec(90)
        show()
        compose.onNodeWithText("Next rest").assertIsDisplayed()
        button("Reel in").assertDoesNotExist()
        compose.onNode(tick("1")).performClick()
        waitFor(hasText("1:30"))
        compose.onNodeWithText("Casting").assertExists()
        letPass(1_000)
        compose.onNodeWithText("Rest").assertExists()
        compose.onNodeWithText("1:29").assertExists()
        button("Reel in").assertIsDisplayed()
        letPass(88_500)
        compose.onNodeWithText("0:01").assertExists()
        letPass(500)
        compose.onNodeWithText("Rest over").assertIsDisplayed()
        compose.onNodeWithText("0:00").assertExists()
        button("Reel in").assertDoesNotExist()
        compose.mainClock.advanceTimeBy(4_100)
        waitFor(hasText("Next rest"))
        compose.onNodeWithText("1:30").assertExists()
        assertEquals(null, alarms.atMs)
    }

    /** The alarm waits for the phone's clock, so it would come an hour late. */
    @Test
    fun aClockSetBackEndsTheRestOnTheScreen() {
        setRestSec(90)
        show()
        compose.onNode(tick("1")).performClick()
        waitFor(hasText("Reel in"))
        letPass(10_000)
        compose.onNodeWithText("1:20").assertExists()
        now -= 3_600_000
        waitFor(hasText("Next rest"))
        button("Reel in").assertDoesNotExist()
        assertEquals(null, alarms.atMs)
        assertEquals(null, notifier.countdown)
        compose.onNode(tick("1")).assertIsOn()
    }

    @Test
    fun theClockKeepsItsWidthWhateverItSays() {
        setRestSec(90)
        show()
        fun width(label: String) = compose.onNodeWithText(label).fetchSemanticsNode().boundsInRoot.width
        val idle = width("Next rest")
        compose.onNode(tick("1")).performClick()
        waitFor(hasText("Casting"))
        assertEquals("Casting", idle, width("Casting"))
        letPass(1_000)
        assertEquals("Rest", idle, width("Rest"))
        letPass(88_500)
        letPass(500)
        assertEquals("Rest over", idle, width("Rest over"))
    }

    @Test
    fun reelInEndsTheRest() {
        show()
        compose.onNode(tick("1")).performClick()
        waitFor(hasText("Reel in"))
        val atLeast = 48 * InstrumentationRegistry.getInstrumentation().targetContext.resources.displayMetrics.density
        val size = button("Reel in").fetchSemanticsNode().touchBoundsInRoot
        assertTrue("$size", size.width >= atLeast - .5f && size.height >= atLeast - .5f)
        button("Reel in").performClick()
        waitFor(hasText("Next rest"))
        button("Reel in").assertDoesNotExist()
        assertEquals(null, notifier.countdown)
        compose.onNode(tick("1")).assertIsOn()
    }

    private val list get() = compose.onNode(hasScrollToNodeAction())

    /** Far enough down for the pier to be out of sight. */
    private fun scrollDownTo(set: String) {
        repeat(6) { viewModel.addSet(viewModel.state.value!!.exercises.single().workoutExerciseId) }
        waitUntil { viewModel.state.value!!.exercises.single().sets.size == 9 }
        list.performScrollToNode(tick(set))
        list.performScrollToNode(hasText("+ Add exercise"))
        compose.onNodeWithText("Next rest").assertIsNotDisplayed()
    }

    private fun assertPierInSight(inSight: Boolean, label: String) {
        val shown = compose.onAllNodes(hasText(label)).fetchSemanticsNodes().any { it.boundsInRoot.bottom > 0 }
        assertEquals("pier in sight", inSight, shown)
    }

    @Test
    fun aTickThatStartsARestBringsThePierBack() {
        show()
        scrollDownTo("9")
        compose.onNode(tick("9")).performClick()
        waitFor(hasText("Reel in"))
        compose.waitForIdle()
        button("Reel in").assertIsDisplayed()
        // The same again, after the owner has put a finger on the list in the middle of the way.
        list.performScrollToNode(hasText("+ Add exercise"))
        compose.onNode(tick("8")).performClick()
        waitFor(hasText("Reel in"))
        compose.waitForIdle()
        button("Reel in").assertIsDisplayed()
    }

    @Test
    fun aTickWithoutARestLeavesTheListAlone() {
        setRestSec(0)
        show()
        scrollDownTo("9")
        val before = compose.onNode(tick("9")).fetchSemanticsNode().boundsInRoot.top
        compose.onNode(tick("9")).performClick()
        waitFor(tick("9") and isOn())
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
        assertPierInSight(false, "Next rest")
        val after = compose.onNode(tick("9")).fetchSemanticsNode().boundsInRoot.top
        assertTrue("moved from $before to $after", abs(after - before) < 60)
    }

    /** In the next frame, without a way there. */
    @Test
    fun reducedMotionJumpsToThePier() {
        reducedMotion = true
        show()
        scrollDownTo("9")
        compose.mainClock.autoAdvance = false
        compose.onNode(tick("9")).performClick()
        var frames = 0
        advanceUntil {
            if (viewModel.rest.value != null) frames++
            shows("Reel in") && compose.onAllNodes(hasText("Reel in")).fetchSemanticsNodes().single().boundsInRoot.top > 0
        }
        val top = button("Reel in").fetchSemanticsNode().boundsInRoot.top
        repeat(10) { compose.mainClock.advanceTimeByFrame() }
        assertEquals("still on its way after $frames frames", top, button("Reel in").fetchSemanticsNode().boundsInRoot.top)
    }

    /** As after a page that was opened over the workout, or a turn of the phone. */
    @Test
    fun comingBackKeepsTheOpenedExerciseAndThePlace() {
        runBlocking {
            val workoutId = workouts.observeInProgress().first()!!.workout.id
            for (name in listOf("Fly", "Dip", "Row")) {
                workouts.addExercise(workoutId, exercises.createCustom(name, MuscleGroup.CHEST, SetKind.WEIGHT_REPS), NOW)
            }
        }
        createViewModel()
        val restoration = StateRestorationTester(compose)
        restoration.setContent { Screen() }
        waitFor(tick("1"))
        val row = SemanticsMatcher("opens Row") { node ->
            node.config.getOrElse(SemanticsProperties.ContentDescription) { emptyList() }.any { it.startsWith("Open Row") }
        }
        list.performScrollToNode(row)
        compose.onNode(row).performClick()
        waitUntil { compose.onAllNodes(row).fetchSemanticsNodes().isEmpty() }
        list.performScrollToNode(isHeading() and hasText("Row"))
        compose.waitForIdle()
        val heading = isHeading() and hasText("Row")
        val before = compose.onNode(heading).fetchSemanticsNode().boundsInRoot.top

        restoration.emulateSavedInstanceStateRestore()

        waitFor(heading)
        compose.waitForIdle()
        assertEquals(before, compose.onNode(heading).fetchSemanticsNode().boundsInRoot.top)
        compose.onNode(row).assertDoesNotExist()
    }

    @Test
    fun asksOnceWhetherItMayShowNotifications() {
        notifier.allowed = false
        show()
        compose.onNodeWithText("Rest notifications?").assertDoesNotExist()
        compose.onNode(tick("1")).performClick()
        waitFor(hasText("Rest notifications?"))
        button("Allow").assertIsDisplayed()
        button("Not now").performClick()
        waitUntil { !shows("Rest notifications?") }
        compose.onNodeWithText("Reel in").assertIsDisplayed()
        compose.onNode(tick("2")).performClick()
        waitFor(tick("2") and isOn())
        runBlocking { writes.addAndAwait {} }
        compose.waitForIdle()
        compose.onNodeWithText("Rest notifications?").assertDoesNotExist()
    }

    /** Android would answer a second request at once with a refusal, while its question is still open. */
    @Test
    fun aSecondTapOnAllowAsksAndroidNoSecondTime() {
        val requests = mutableListOf<Int>()
        val android = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(
                requestCode: Int,
                contract: ActivityResultContract<I, O>,
                input: I,
                options: ActivityOptionsCompat?,
            ) {
                requests += requestCode
            }
        }
        val owner = object : ActivityResultRegistryOwner {
            override val activityResultRegistry = android
        }
        notifier.allowed = false
        createViewModel()
        compose.setContent { CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) { Screen() } }
        waitFor(tick("1"))
        compose.onNode(tick("1")).performClick()
        waitFor(hasText("Rest notifications?"))
        repeat(2) { button("Allow").performClick() }
        assertEquals(1, requests.size)
        compose.onNodeWithText("Rest notifications?").assertIsDisplayed()

        notifier.allowed = true
        compose.runOnUiThread { android.dispatchResult(requests.single(), true) }
        waitUntil { !shows("Rest notifications?") }
        runBlocking { writes.addAndAwait {} }
        assertNotNull("the rest that is running", notifier.countdown)
    }

    @Test
    fun aLongSettingsNoteCanBeShortened() {
        runBlocking { exercises.setSettingsNote(exerciseId, "x".repeat(60)) }
        show()
        compose.onNodeWithText("x".repeat(60)).performClick()
        val field = compose.onNode(hasSetTextAction())
        field.performTextReplacement("x".repeat(50))
        field.assertTextEquals("x".repeat(50))
        field.performTextReplacement("x".repeat(51))
        field.assertTextEquals("x".repeat(50))
        field.performTextReplacement("x".repeat(40))
        field.performTextReplacement("x".repeat(41))
        field.assertTextEquals("x".repeat(40))
    }

    @Test
    fun selectedSettingsTextLiesOnTheKitsYellow() {
        runBlocking { exercises.setSettingsNote(exerciseId, "Seat 4") }
        show()
        compose.onNodeWithText("Seat 4").performClick()
        val field = compose.onNode(hasSetTextAction())
        field.performTextInputSelection(TextRange(0, 6))
        compose.waitForIdle()
        val bounds = field.fetchSemanticsNode().boundsInWindow
        // Not captureToImage(): copying the window fails while the keyboard comes up.
        waitUntil {
            val screen = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return@waitUntil false
            var yellow = 0
            for (y in bounds.top.toInt() until bounds.bottom.toInt()) {
                for (x in bounds.left.toInt() until bounds.right.toInt()) {
                    if (screen.getPixel(x, y) == Pal.yellow.toArgb()) yellow++
                }
            }
            yellow > 100
        }
    }

    @Test
    fun selectingSettingsTextOpensNoSystemMenu() {
        runBlocking { exercises.setSettingsNote(exerciseId, "Seat 4") }
        show()
        compose.onNodeWithText("Seat 4").performClick()
        val field = compose.onNode(hasSetTextAction())
        field.performTouchInput { longClick(percentOffset(.07f, .5f)) }
        waitUntil { !field.fetchSemanticsNode().config[SemanticsProperties.TextSelectionRange].collapsed }
        // The menu is a window of its own over the heading, and takes a moment to come.
        val heading = compose.onNode(isHeading() and hasText("Machine settings")).fetchSemanticsNode().boundsInWindow
        val end = SystemClock.uptimeMillis() + 4_000
        waitUntil {
            val screen = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return@waitUntil false
            // Half a line above the text, the plate is white all the way.
            val row = (heading.left.toInt() until heading.right.toInt()).map { screen.getPixel(it, heading.top.toInt()) }
            assertEquals(setOf(Pal.white.toArgb()), row.toSet())
            SystemClock.uptimeMillis() > end
        }
    }
}
