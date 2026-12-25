package com.example.reel_reps.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.ViewModelProvider
import com.example.reel_reps.AppContainer
import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.core.logging.SetPerf
import com.example.reel_reps.core.logging.SetType
import com.example.reel_reps.data.DAY_MS
import com.example.reel_reps.data.db.SetEntryEntity
import com.example.reel_reps.data.db.WorkoutEntity
import com.example.reel_reps.data.db.WorkoutExerciseEntity
import com.example.reel_reps.data.db.WorkoutSource
import com.example.reel_reps.data.db.WorkoutStatus
import com.example.reel_reps.data.targetContext
import com.example.reel_reps.ui.pixel.KEYPAD_VALUE_TAG
import com.example.reel_reps.ui.records.dateText
import com.example.reel_reps.ui.workout.Confirmed
import com.example.reel_reps.ui.workout.EditWorkoutViewModel
import com.example.reel_reps.ui.workout.WorkoutViewModel
import java.time.ZoneId
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource

private const val TEST_DB = "edit-workout-test.db"
private const val DELETE_INSTEAD = "Delete the workout from its page instead."

/** The edit mode of a finished workout, in the real shell. */
class EditWorkoutTest {
    /** Around the other rule, so that the file goes only after the screens that read it. */
    @get:Rule(order = 0)
    val database = object : ExternalResource() {
        override fun after() {
            targetContext().deleteDatabase(TEST_DB)
        }
    }

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    private lateinit var container: AppContainer
    private lateinit var bench: String
    private lateinit var plank: String
    private val now = System.currentTimeMillis()

    @Before
    fun createContainer() = runBlocking {
        container = freshContainer(TEST_DB)
        bench = container.exercises.createCustom("Bench", MuscleGroup.CHEST, SetKind.WEIGHT_REPS)
        plank = container.exercises.createCustom("Plank", MuscleGroup.CORE, SetKind.TIMED)
    }

    private fun hold(seconds: Int) = SetType.NORMAL to SetPerf(SetKind.TIMED, durationSec = seconds)

    private fun log(vararg exercises: Pair<String, List<Pair<SetType, SetPerf>>>, title: String = "Push day", daysAgo: Int = 2) =
        runBlocking { container.logWorkout(title, now - daysAgo * DAY_MS, *exercises, minutes = 65) }

    private fun logPushDay() = log(bench to listOf(warmup(20.0, 12), kg(45.0, 10), kg(47.5, 8)), plank to listOf(hold(40)))

    private fun stored(workoutId: Long) = runBlocking { container.workouts.get(workoutId)!! }

    private fun sets(workoutId: Long, exercise: Int = 0) = stored(workoutId).exercises[exercise].sets

    private fun drainWrites() = runBlocking { container.workoutWrites.addAndAwait {} }

    private fun openPage(title: String = "Push day") {
        compose.waitFor(hasText(title) and hasClickAction())
        compose.onNode(hasText(title) and hasClickAction()).performClick()
        compose.waitFor(hasText("Back") and hasClickAction() and !isSelectable())
        compose.waitFor(button("Delete") or hasText("Set 1"))
    }

    private fun tapEdit() {
        // To the end of the page, where the life ring does not lie over the button.
        compose.scrollTo(button("Delete"))
        compose.onNode(button("Edit")).performClick()
        compose.waitFor(isToggleable())
    }

    private fun openEditor(title: String = "Push day") {
        compose.showHistory(container)
        openPage(title)
        tapEdit()
    }

    private fun goBack() = compose.onNode(button("Back") and !isSelectable()).performClick()

    private fun cell(set: String, unit: String) = hasContentDescription("Set $set $unit")

    private fun options(set: String) = hasContentDescription("$set options") and hasClickAction()

    private fun tap(text: String) = compose.onNode(button(text)).performClick()

    /** Types [keys] over the value of the first exercise on screen that has the box. */
    private fun enter(set: String, unit: String, vararg keys: String) {
        compose.scrollTo(cell(set, unit))
        compose.onNode(cell(set, unit)).performClick()
        for (key in keys) tap(key)
        tap("Done")
    }

    private fun waitForCell(set: String, unit: String, value: String) =
        compose.waitFor(cell(set, unit) and hasStateDescription(value))

    private fun chooseFor(set: String, option: String) {
        compose.scrollTo(options(set))
        compose.onNode(options(set)).performClick()
        tap(option)
    }

    @Test
    fun anEditIsOnThePageOfTheWorkout() {
        val id = logPushDay()
        val before = stored(id)
        openEditor()
        compose.onNode(isHeading() and hasText("Push day")).assertIsDisplayed()
        compose.onNodeWithText(dateText(before.workout.startedAtMs, ZoneId.systemDefault())).assertIsDisplayed()
        compose.onNode(hasText("Records") and isSelectable()).assertIsSelected()
        enter("1", "kg", "5", "2", ",", "5")
        waitForCell("1", "kg", "52.5")
        enter("2", "reps", "−1")
        waitForCell("2", "reps", "7")
        compose.scrollTo(cell("1", "seconds"))
        enter("1", "seconds", "+5")
        waitForCell("1", "seconds", "45")
        goBack()
        compose.waitFor(hasText("Set 1") and hasText("52.5 × 10"))
        compose.onNode(hasText("Set 2") and hasText("47.5 × 7")).assertExists()
        compose.scrollTo(hasText("Set 1") and hasText("45 s"))
        assertEquals(before.workout, stored(id).workout)
        assertEquals(before.exercises.map { e -> e.sets.map { it.doneAtMs } }, stored(id).exercises.map { e -> e.sets.map { it.doneAtMs } })
    }

    @Test
    fun hasNothingOfAWorkoutInProgress() {
        log(bench to listOf(kg(40.0, 10)), daysAgo = 9, title = "Earlier")
        log(bench to listOf(kg(40.0, 10)), daysAgo = 6, title = "Earlier")
        log(bench to listOf(kg(45.0, 10), kg(45.0, 9))) // a record, were it new
        openEditor()
        for (set in listOf("1", "2")) compose.onNode(hasContentDescription("Set $set done")).assertIsOn().assertIsNotEnabled()
        compose.onNodeWithText("Best of last 3: 2 × 10 @ 40 kg").assertExists()
        compose.onNodeWithText("855 kg").assertExists()
        val absent = listOf(
            "Finish", "Discard", "Next rest", "Reel in", "Swap machine", "+ Add exercise", "Up next",
            "XP", "record", "your best", "cast into", "Logged",
        )
        for (text in absent) compose.onNode(hasText(text, substring = true)).assertDoesNotExist()
        compose.scrollTo(button("+ Add set"))
    }

    @Test
    fun anAddedSetIsACopyAndCountsAtOnce() {
        val id = logPushDay()
        openEditor()
        compose.onNodeWithText("830 kg").assertExists()
        tapAddSet()
        compose.waitFor(cell("3", "kg") and hasStateDescription("47.5"))
        compose.onNode(hasContentDescription("Set 3 done")).assertIsOn()
        compose.waitFor(hasText("1,210 kg"))
        val (last, added) = sets(id).takeLast(2)
        assertEquals(last.copy(id = added.id, position = added.position), added)
        goBack()
        compose.waitFor(hasText("Set 3") and hasText("47.5 × 8"))
    }

    private fun tapAddSet() {
        compose.scrollTo(cell("1", "kg"))
        compose.onAllNodes(button("+ Add set"))[0].performClick()
    }

    @Test
    fun anExerciseWithOnlyAWarmupGetsAWorkingSet() {
        val id = log(bench to listOf(warmup(20.0, 12)), plank to listOf(hold(40)))
        openEditor()
        compose.onAllNodes(button("+ Add set"))[0].performClick()
        waitForCell("1", "kg", "20")
        assertEquals(listOf(SetType.WARMUP, SetType.NORMAL), sets(id).map { it.type })
    }

    /** At the speed of a finger, and with nothing drawn between the two. */
    @Test
    fun aDoubleTapAddsOneSet() {
        val id = log(bench to listOf(kg(45.0, 10)))
        openEditor()
        val place = compose.onNode(button("+ Add set")).fetchSemanticsNode().boundsInRoot.center
        compose.mainClock.autoAdvance = false
        compose.onNode(isRoot()).performTouchInput { click(place) }
        compose.mainClock.advanceTimeBy(100)
        compose.onNode(isRoot()).performTouchInput { click(place) } // the button may have moved down by now
        compose.mainClock.autoAdvance = true
        waitForCell("2", "kg", "45")
        drainWrites()
        assertEquals(2, sets(id).size)
        compose.onNodeWithTag(KEYPAD_VALUE_TAG).assertDoesNotExist()
        compose.onNode(button("Close")).assertDoesNotExist()

        val add = compose.onNode(button("+ Add set")).fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
        compose.runOnUiThread { repeat(2) { add() } }
        waitForCell("3", "kg", "45")
        drainWrites()
        assertEquals(3, sets(id).size)
    }

    /** Back is at the same place on both pages. */
    @Test
    fun aDoubleTapOnBackStaysOnThePageOfTheWorkout() {
        logPushDay()
        openEditor()
        val place = compose.onNode(button("Back") and !isSelectable()).fetchSemanticsNode().boundsInRoot.center
        compose.mainClock.autoAdvance = false
        compose.onNode(isRoot()).performTouchInput { click(place) }
        compose.waitUntil(10_000) {
            compose.mainClock.advanceTimeByFrame()
            compose.count(isToggleable()) == 0 && compose.count(button("Back") and !isSelectable()) == 1
        }
        compose.onNode(isRoot()).performTouchInput { click(place) }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        compose.onNode(choice("History")).assertDoesNotExist()
        goBack()
        compose.waitFor(choice("History"))
    }

    @Test
    fun aSetIsMarkedAsWarmupAndBack() {
        val id = logPushDay()
        openEditor()
        chooseFor("Set 2", "Warm-up set")
        compose.waitUntil(10_000) { sets(id).count { it.type == SetType.WARMUP } == 2 }
        compose.waitUntilGone(options("Set 2"))
        compose.onAllNodes(options("Warm-up set"))[1].performClick()
        tap("Working set")
        compose.waitFor(options("Set 2"))
        assertEquals(1, sets(id).count { it.type == SetType.WARMUP })
    }

    @Test
    fun removingASetAsksFirst() {
        val id = logPushDay()
        openEditor()
        chooseFor("Set 2", "Remove set")
        compose.waitFor(hasText("This set is logged. Remove it?"))
        tap("Keep")
        drainWrites()
        assertEquals(3, sets(id).size)
        chooseFor("Set 2", "Remove set")
        compose.waitFor(button("Remove"))
        tap("Remove")
        compose.waitUntilGone(cell("2", "kg"))
        assertEquals(listOf(20.0, 45.0), sets(id).map { it.weightKg })
    }

    @Test
    fun theLastSetOfAnExerciseGoesWithItButNotTheLastOfTheWorkout() {
        val id = log(bench to listOf(kg(45.0, 10)), plank to listOf(hold(40)))
        openEditor()
        compose.onAllNodes(options("Set 1"))[0].performClick()
        tap("Remove set")
        compose.waitFor(hasText("Remove Bench and its logged set?"))
        tap("Remove")
        compose.waitUntilGone(isHeading() and hasText("Bench"))
        assertEquals(listOf(plank), stored(id).exercises.map { it.exercise.id })

        val left = stored(id)
        chooseFor("Set 1", "Remove set")
        compose.waitFor(hasText(DELETE_INSTEAD))
        compose.onNode(button("Remove")).assertDoesNotExist()
        tap("OK")
        compose.waitUntilGone(hasText(DELETE_INSTEAD))
        assertEquals(left, stored(id))
        compose.onNode(cell("1", "seconds")).assertIsDisplayed()
    }

    @Test
    fun aLoggedSetIsNeverEmptied() {
        val id = logPushDay()
        openEditor()
        enter("1", "reps", "0")
        compose.onNodeWithTag(KEYPAD_VALUE_TAG).assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Error))
        assertEquals(10, sets(id)[1].reps)
    }

    @Test
    fun changesAreSavedWhenThePageIsLeftAtOnce() {
        val id = logPushDay()
        openEditor()
        val gate = CompletableDeferred<Unit>()
        container.workoutWrites.add { gate.await() }
        enter("1", "kg", "5", "0")
        goBack()
        compose.waitFor(hasText("Set 1") and hasText("45 × 10"))
        goBack()
        compose.waitFor(choice("History"))
        gate.complete(Unit)
        drainWrites()
        assertEquals(50.0, sets(id)[1].weightKg)
    }

    @Test
    fun aWorkoutInProgressIsLeftAlone() {
        val finished = logPushDay()
        val rows = container.exercises.let { runBlocking { it.createCustom("Rows", MuscleGroup.BACK, SetKind.WEIGHT_REPS) } }
        log(rows to listOf(kg(60.0, 10), kg(60.0, 10)), title = "Pull day", daysAgo = 3)
        val running = runBlocking {
            container.workouts.start(null, "Now", now - 60_000).also { container.workouts.addExercise(it, rows, now) }
        }
        compose.showHistory(container)
        compose.onNode(hasContentDescription("Workout in progress")).performClick()
        compose.waitFor(hasContentDescription("Set 1 done"))
        compose.onNode(hasContentDescription("Set 1 done")).performClick()
        compose.waitFor(hasText("Reel in"))
        drainWrites()
        val live = ViewModelProvider(compose.activity)[WorkoutViewModel::class.java]
        compose.waitUntil(10_000) { live.state.value?.doneSets == 1 }
        val before = Triple(stored(running), live.state.value, container.restTimer.state.value)
        assertNotNull(before.third)

        compose.onNode(hasText("Records")).performClick()
        compose.waitFor(choice("History"))
        compose.onNode(choice("History")).performClick()
        openPage()
        tapEdit()
        enter("1", "kg", "5", "0")
        waitForCell("1", "kg", "50")
        tapAddSet()
        compose.waitFor(cell("3", "kg"))
        chooseFor("Set 3", "Remove set")
        compose.waitFor(button("Remove"))
        tap("Remove")
        compose.waitUntilGone(cell("3", "kg"))
        chooseFor("Set 2", "Warm-up set")
        compose.waitUntilGone(cell("2", "kg"))
        drainWrites()

        assertEquals(50.0, sets(finished)[1].weightKg)
        assertEquals(before, Triple(stored(running), live.state.value, container.restTimer.state.value))
        compose.onNode(hasContentDescription("Workout in progress")).performClick()
        compose.waitFor(hasText("Reel in"))
        compose.onNode(isHeading() and hasText("Now")).assertIsDisplayed()
    }

    /** The changes that [vm] made to the first exercise of [workoutId], one tried after the other. */
    private fun changesMade(vm: EditWorkoutViewModel, workoutId: Long): List<String> {
        val entry = stored(workoutId).exercises.first()
        val set = entry.sets.first().id
        val changes = listOf<Pair<String, suspend () -> Unit>>(
            "edit" to { vm.edit(set, 99.0, 3, null) },
            "toggleWarmup" to { vm.toggleWarmup(set) },
            "addSet" to { vm.addSet(entry.entry.id) },
            "removeSet" to { vm.removeSet(set, Confirmed.LoggedSet) },
        )
        return changes.filter { (_, change) ->
            val before = stored(workoutId)
            runBlocking { change() }
            drainWrites()
            stored(workoutId) != before
        }.map { it.first }
    }

    /** The page offers only its own sets, so this asks the view model for others. */
    @Test
    fun onlyTheEditedWorkoutIsWithinReachAndOnlyWhenFinished() {
        val edited = logPushDay()
        val finished = log(bench to listOf(kg(60.0, 10), kg(60.0, 9)), title = "Other day", daysAgo = 3)
        val running = runBlocking {
            container.workouts.start(null, "Now", now - 60_000).also { id ->
                container.workouts.addExercise(id, bench, now)
                while (sets(id).size < 2) container.workouts.addSet(stored(id).exercises.single().entry.id, SetType.NORMAL, now)
                for (set in sets(id)) {
                    container.workouts.updateSet(set.id, 60.0, 10, null)
                    container.workouts.setDone(set.id, now)
                }
            }
        }
        fun editorOf(id: Long) = EditWorkoutViewModel(id, container.workouts, container.workoutWrites)
        val beyondReach = mapOf(
            "another finished one" to changesMade(editorOf(edited), finished),
            "the one in progress" to changesMade(editorOf(edited), running),
            "one in progress as its own" to changesMade(editorOf(running), running),
        )
        assertEquals(beyondReach.mapValues { emptyList<String>() }, beyondReach)
        // The same calls do change what they may.
        assertEquals(listOf("edit", "toggleWarmup", "addSet", "removeSet"), changesMade(editorOf(finished), finished))
    }

    @Test
    fun anEditOnScreenChangesTheRecord() {
        log(bench to listOf(kg(30.0, 10)), title = "Earlier", daysAgo = 9)
        log(bench to listOf(kg(435.0, 10)))
        openEditor()
        enter("1", "kg", "4", "3", ",", "5")
        waitForCell("1", "kg", "43.5")
        goBack()
        compose.waitFor(hasText("43.5 × 10"))
        goBack()
        compose.waitFor(choice("Records"))
        compose.onNode(choice("Records")).performClick()
        compose.waitFor(hasText("58") and hasText("43.5 kg × 10"))
        compose.onNode(hasText("435 kg × 10")).assertDoesNotExist()
    }

    @Test
    fun anEditOnScreenChangesPreviousForTheNextSession() {
        log(bench to listOf(kg(45.0, 10), kg(45.0, 9)))
        openEditor()
        enter("1", "kg", "5", "0")
        waitForCell("1", "kg", "50")
        enter("1", "reps", "8")
        waitForCell("1", "reps", "8")
        runBlocking { container.workouts.addExercise(container.workouts.start(null, "Next", now), bench, now) }
        compose.waitFor(hasContentDescription("Workout in progress"))
        compose.onNode(hasContentDescription("Workout in progress")).performClick()
        compose.waitFor(isHeading() and hasText("Next"))
        compose.waitFor(hasText("50 × 8"))
        compose.onNodeWithText("45 × 9").assertExists()
        compose.onNodeWithText("45 × 10").assertDoesNotExist()
        compose.onNode(cell("1", "kg") and hasStateDescription("50")).assertExists()
    }

    /** One of its sets came without any value, which only an import can bring. */
    @Test
    fun anImportedWorkoutIsEditedAndStaysImported() {
        val id = runBlocking {
            val dao = container.database.workoutDao()
            val workout = WorkoutEntity(
                title = "Imported day", startedAtMs = now - 3 * DAY_MS, endedAtMs = now - 3 * DAY_MS + 3_600_000,
                status = WorkoutStatus.FINISHED, source = WorkoutSource.HEVY, importKey = "hevy:invented",
            )
            dao.insert(workout).also { id ->
                val entry = dao.insertExercise(WorkoutExerciseEntity(workoutId = id, exerciseId = bench, position = 0))
                dao.insertSets(listOf(SetEntryEntity(workoutExerciseId = entry, position = 0, doneAtMs = workout.endedAtMs)))
            }
        }
        val before = stored(id).workout
        openEditor("Imported day")
        enter("1", "kg", "4", "0")
        waitForCell("1", "kg", "40")
        enter("1", "reps", "9")
        waitForCell("1", "reps", "9")
        assertEquals(before, stored(id).workout)
        assertEquals(listOf(40.0 to 9), sets(id).map { it.weightKg to it.reps })
    }

    @Test
    fun touchTargetsAreAtLeast48dp() {
        log(bench to listOf(kg(45.0, 10)))
        compose.showHistory(container)
        openPage()
        compose.scrollTo(button("Edit"))
        compose.assertAtLeast48dp(button("Edit"))
        tapEdit()
        val targets = listOf(cell("1", "kg"), cell("1", "reps"), options("Set 1"), button("+ Add set"), button("Back") and !isSelectable())
        for (target in targets) compose.assertAtLeast48dp(target)
    }

    @Test
    fun theLastButtonIsNotCoveredByTheBottomBar() {
        log(bench to List(8) { kg(45.0, 10) }, plank to List(4) { hold(40) })
        openEditor()
        compose.scrollTo(cell("4", "seconds"))
        repeat(3) { compose.onNode(isRoot()).performTouchInput { down(center); moveBy(Offset(0f, -800f)); up() } }
        val last = compose.onAllNodes(button("+ Add set")).fetchSemanticsNodes().last().boundsInRoot
        val ring = compose.onNode(hasContentDescription("Start workout")).fetchSemanticsNode().boundsInRoot
        assertTrue("$last reaches the bar at ${ring.top}", last.bottom < ring.top)
    }
}
