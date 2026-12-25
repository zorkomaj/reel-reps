package com.example.reel_reps.ui.today

import android.os.SystemClock
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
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
import androidx.compose.ui.unit.toSize
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelProvider
import com.example.reel_reps.AppContainer
import com.example.reel_reps.core.game.Water
import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.data.db.WorkoutWithExercises
import com.example.reel_reps.data.game.CreelFish
import com.example.reel_reps.data.game.GameOverview
import com.example.reel_reps.data.game.GameReads
import com.example.reel_reps.data.game.WaterOverview
import com.example.reel_reps.data.targetContext
import com.example.reel_reps.data.testContainer
import com.example.reel_reps.ui.pixel.LocalPixelMetrics
import com.example.reel_reps.ui.pixel.PixelGridProvider
import com.example.reel_reps.ui.pixel.PixelOverlayHost
import com.example.reel_reps.ui.shell.AppShell
import com.example.reel_reps.ui.shell.START_TIMEOUT_MS
import com.example.reel_reps.ui.workout.WorkoutViewModel
import java.time.ZoneOffset
import java.time.ZonedDateTime
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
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
        container = testContainer(TEST_DB)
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

    /** The screen by itself. [probe] is composed beside it. */
    private fun showScreen(
        onStart: (Long?) -> Unit = {},
        onOpenWorkout: () -> Unit = {},
        onOpenBackRoom: () -> Unit = {},
        clock: () -> ZonedDateTime = ZonedDateTime::now,
        onOpenSteps: () -> Unit = {},
        game: GameOverview = overview(),
        probe: @Composable () -> Unit = {},
    ) {
        val reads = object : GameReads by container.gameReads {
            override val overview = flowOf(game)
        }
        val vm = TodayViewModel(container.routines, container.workouts, reads, SavedStateHandle())
        compose.setContent {
            PixelGridProvider {
                probe()
                TodayScreen(vm, onStart, onOpenWorkout, onOpenBackRoom, clock, onOpenSteps)
            }
        }
        waitFor(isSlot)
    }

    /** Of a new player, unless told otherwise. */
    private fun overview(
        waters: List<WaterOverview> = Water.entries.map { water(it) },
        bait: Int = 0,
        creel: List<CreelFish> = emptyList(),
        stepsToday: Int? = null,
        stepsToNextBait: Int = 2_000,
    ) = GameOverview(waters, 0, 600, bait, creel, dailyCatches = 12, stepsToday, stepsToNextBait)

    private fun water(water: Water, skill: Int = 1, open: Boolean = water != Water.HIDDEN) =
        WaterOverview(water, skill, progress = 0f, weeksKeptUp = 0, caught = 0, total = 80, open = open)

    private fun assertSign(title: String) = compose.onNode(isHeading() and hasText(title)).assertIsDisplayed()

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

    @Test
    fun startAndBackToWorkoutAskForDifferentThings() {
        val (push) = addRoutines("Push")
        val started = mutableListOf<Long?>()
        var opened = 0
        showScreen(onStart = { started += it }, onOpenWorkout = { opened++ })
        waitForStart("Start Push day")
        compose.onNodeWithText("Start Push day").performClick()
        compose.runOnIdle { assertEquals(listOf<Long?>(push) to 0, started.toList() to opened) }
        runBlocking { container.workouts.start(null, "Morning", System.currentTimeMillis()) }
        waitForStart("Back to workout")
        compose.onNodeWithText("Back to workout").performClick()
        compose.runOnIdle { assertEquals(listOf<Long?>(push) to 1, started.toList() to opened) }
    }

    @Test
    fun anotherDestinationChosenBeforeTheWorkoutAppearsStays() {
        val held = holdWrites()
        showShell()
        compose.onNodeWithText("Start empty workout").performClick()
        tab("Records").performClick()
        assertSign("Records")
        held.complete(Unit)
        waitForTheWorkoutToAppear()
        assertSign("Records")
    }

    @Test
    fun aWorkoutThatAppearsTooLateDoesNotOpenByItself() {
        val held = holdWrites()
        showShell()
        compose.onNodeWithText("Start empty workout").performClick()
        val tooLate = SystemClock.uptimeMillis() + START_TIMEOUT_MS + 1_000
        compose.waitUntil(START_TIMEOUT_MS + 5_000) { SystemClock.uptimeMillis() > tooLate }
        held.complete(Unit)
        waitForTheWorkoutToAppear()
        assertSign("Today")
        waitForStart("Back to workout")
        compose.onNodeWithText("Back to workout").performClick()
        assertWorkoutOpensAs("Workout")
    }

    @Test
    fun theGearInTheShellOpensTheBackRoom() {
        showShell()
        compose.onNodeWithContentDescription("Back room").performClick()
        assertSign("Back room")
        // It belongs to Today, which stays the chosen one.
        tab("Today").assertIsSelected()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        assertSign("Today")
    }

    @Test
    fun theBackRoomOpenedBeforeTheWorkoutAppearsStays() {
        val held = holdWrites()
        showShell()
        compose.onNodeWithText("Start empty workout").performClick()
        compose.onNodeWithContentDescription("Back room").performClick()
        assertSign("Back room")
        held.complete(Unit)
        waitForTheWorkoutToAppear()
        assertSign("Back room")
        tab("Today").assertIsSelected()
    }

    /** Nothing asked of the database through the app's queue is done until the result is completed. */
    private fun holdWrites() = CompletableDeferred<Unit>().also { held -> container.workoutWrites.add { held.await() } }

    /** Waits for the very state that the shell waits for, and for what the shell does then. */
    private fun waitForTheWorkoutToAppear() {
        val vm = ViewModelProvider(compose.activity)[WorkoutViewModel::class.java]
        compose.waitUntil(10_000) { vm.state.value != null }
        compose.waitForIdle()
    }

    @Test
    fun aNewPlayerSeesTheGameAtItsStart() {
        addRoutines("Push")
        showScreen(clock = { ZonedDateTime.of(2026, 12, 24, 12, 0, 0, 0, ZoneOffset.UTC) })
        waitForStart("Bait × 0")
        waitForStart("Start Push day")
        val nodes = compose.onAllNodes(SemanticsMatcher("any") { true }).fetchSemanticsNodes().map { it.config }
        val texts = nodes.flatMap { it.getOrNull(SemanticsProperties.Text).orEmpty() }.map { it.text }
        val numbers = texts.filter { text -> text.any(Char::isDigit) }
        assertEquals((listOf("Thu 24 Dec", "Bait × 0", "0 / 12") + List(7) { "1" }).sorted(), numbers.sorted())
        assertEquals("a leftover", 0, texts.count { "soon" in it })
        compose.onNodeWithText("number = skill level").assertExists()
        compose.onNodeWithText("Steps today").assertTextEquals("Steps today", "–", "Tap to set up")
        compose.onNodeWithText("Caught today").assertTextEquals("Caught today", "0 / 12")
        compose.onNodeWithText("Stream").assertTextEquals("1", "Stream", "Arms")
        compose.onNodeWithText("???").assertTextEquals("?", "???").assert(hasContentDescription("Uncharted water"))
    }

    @Test
    fun theNumbersOfTheGameAreShown() {
        val fish = runBlocking { container.rosterAssets.roster() }.of(Water.COAST).take(2)
        val waters = Water.entries.map { water(it, skill = it.ordinal + 9, open = true) }
        val creel = listOf(CreelFish(fish[0], shiny = false), CreelFish(fish[1], shiny = true))
        showScreen(game = overview(waters, bait = 1, creel, stepsToday = 1_930, stepsToNextBait = 70))
        waitForStart("Bait × 1")
        compose.onNodeWithText("Steps today").assertTextEquals("Steps today", "1,930", "70 to next bait")
        compose.onNodeWithText("Caught today").assertTextEquals("Caught today", "2 / 12")
            .assert(hasContentDescription("Caught today, 2 of 12: ${fish[0].name}, shiny ${fish[1].name}"))
        compose.onNodeWithText("River").assertTextEquals("9", "River", "Legs")
        compose.onNodeWithText("Mangrove").assertTextEquals("14", "Mangrove", "Core")
            .assert(hasContentDescription("Mangrove, Core, skill level 14"))
        compose.onNodeWithText("Blue Hollow").assertExists()
        compose.onAllNodes(hasText("???")).assertCountEquals(0)
    }

    @Test
    fun theStepsPanelOpensTheSteps() {
        var opened = 0
        showScreen(onOpenSteps = { opened++ })
        waitForStart("Tap to set up")
        compose.onNodeWithText("Steps today").performClick()
        compose.runOnIdle { assertEquals(1, opened) }
    }

    @Test
    fun theSignAndBothTitlesAreHeadings() {
        showShell()
        for (title in listOf("Today", "Pick a routine", "Your waters")) {
            compose.onNode(isHeading() and hasText(title)).assertExists()
        }
        compose.onAllNodes(isHeading()).assertCountEquals(3)
    }

    /** At the mockup's own type size nothing grows. On a wider screen only the three longest names do. */
    @Test
    fun mapLabelsHaveTheMockupsPlacesAndSizes() {
        var unit = 0f
        showScreen { unit = LocalPixelMetrics.current.unitPx.toFloat() }
        fun bounds(name: String) = compose.onNodeWithText(name).fetchSemanticsNode()
            .let { Rect(it.positionInRoot, it.size.toSize()) }
        val origin = bounds("Stream").topLeft - Offset(10 * unit, 62 * unit)
        fun units(name: String) = bounds(name).translate(-origin).let { listOf(it.left, it.top, it.width, it.height) }
            .map { (it / unit).roundToInt() }
        val exact = mapOf(
            "Stream" to listOf(10, 62, 106, 42), "Lake" to listOf(150, 104, 106, 42),
            "River" to listOf(256, 178, 106, 42), "Coast" to listOf(112, 262, 106, 42),
            "???" to listOf(264, 28, 72, 42),
        )
        assertEquals(exact, exact.mapValues { (name, _) -> units(name) })
        for ((name, left, top) in listOf(Triple("Mangrove", 8, 198), Triple("Open sea", 90, 336), Triple("Reef", 266, 254))) {
            val (x, y, width, height) = units(name)
            Log.i("MapLabels", "$name: left $x, width $width")
            assertEquals("$name's top and height", top to 42, y to height)
            assertTrue("$name is $width wide", width in 106..122)
            assertEquals("$name's left", if (name == "Reef") 372 - width else left, x)
        }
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
        assertSign("Records")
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
        val unscrolled = compose.onNodeWithText("Open sea").fetchSemanticsNode().positionInRoot.y
        compose.onNodeWithText("Open sea").performScrollTo()
        val before = compose.onNodeWithText("Open sea").fetchSemanticsNode().positionInRoot.y
        assertTrue("nothing scrolled: $unscrolled, $before", before < unscrolled - 1f)
        tab("Journal").performClick()
        assertSign("Journal")
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        assertSign("Today")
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
        val slots = compose.onAllNodes(isSlot).fetchSemanticsNodes()
        val atFirst = slots.find { abs(it.positionInRoot.x - first) <= 1f }
        assertNotNull("no slot starts at $first: ${slots.map { it.positionInRoot.x }}", atFirst)
        assertNotEquals("the row did not move", "One", atFirst!!.config[SemanticsProperties.Text].first().text)
        repeat(3) { row.performTouchInput { swipeLeft() } }
        slot("Empty").assertIsDisplayed().performClick()
        waitForStart("Start empty workout")
    }

    @Test
    fun theGearOpensTheBackRoom() {
        var opened = 0
        showScreen(onOpenBackRoom = { opened++ })
        val gear = compose.onNodeWithContentDescription("Back room").assertIsDisplayed()
        val atLeast = 48 * targetContext().resources.displayMetrics.density
        val bounds = gear.fetchSemanticsNode().touchBoundsInRoot
        assertTrue("$bounds is smaller than $atLeast", bounds.width >= atLeast - .5f && bounds.height >= atLeast - .5f)
        gear.performClick()
        compose.runOnIdle { assertEquals(1, opened) }
    }
}
