package com.example.reel_reps.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import com.example.reel_reps.AppContainer
import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.core.logging.SetPerf
import com.example.reel_reps.core.logging.SetType
import com.example.reel_reps.data.DAY_MS
import com.example.reel_reps.data.targetContext
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelGrid
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

private const val TEST_DB = "records-test.db"

class RecordsTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private lateinit var container: AppContainer
    private val now = System.currentTimeMillis()

    @Before
    fun createContainer() {
        container = freshContainer(TEST_DB)
    }

    @After
    fun deleteDatabase() {
        targetContext().deleteDatabase(TEST_DB)
    }

    private fun exercise(name: String, group: MuscleGroup, kind: SetKind = SetKind.WEIGHT_REPS) =
        runBlocking { container.exercises.createCustom(name, group, kind) }

    private fun log(daysAgo: Int, vararg exercises: Pair<String, List<Pair<SetType, SetPerf>>>): Long =
        runBlocking { container.logWorkout("Session", now - daysAgo * DAY_MS, *exercises) }

    /** A card is one node with all its texts. */
    private fun card(vararg texts: String) = texts.map { hasText(it) }.reduce(SemanticsMatcher::and)

    @Test
    fun listsOnlyExercisesWithHistory() {
        val bench = exercise("Bench", MuscleGroup.CHEST)
        val squat = exercise("Squat", MuscleGroup.LEGS)
        exercise("Never done", MuscleGroup.CHEST)
        log(2, bench to listOf(kg(45.0, 10)))
        runBlocking { container.workouts.addExercise(container.workouts.start(null, "Now", now), squat, now) }
        compose.showRecords(container)
        compose.waitFor(hasText("Bench"))
        compose.onNodeWithText("Never done").assertDoesNotExist()
        compose.onNodeWithText("Squat").assertDoesNotExist()
    }

    @Test
    fun showsBestEstimateHeaviestAndBestSet() {
        val bench = exercise("Bench", MuscleGroup.CHEST)
        log(9, bench to listOf(kg(30.0, 10)))
        log(2, bench to listOf(warmup(90.0, 10), kg(45.0, 8), kg(43.5, 10)))
        compose.showRecords(container)
        compose.waitFor(card("Bench", "58", "kg", "Est. 1 rep max", "Heaviest", "45 kg × 8", "Best set", "43.5 kg × 10"))
    }

    @Test
    fun groupFilterWorks() {
        log(2, exercise("Bench", MuscleGroup.CHEST) to listOf(kg(45.0, 10)))
        log(3, exercise("Squat", MuscleGroup.LEGS) to listOf(kg(80.0, 5)))
        compose.showRecords(container)
        compose.waitFor(hasText("Bench"))
        compose.onNode(choice("All")).assertIsSelected()
        compose.onNodeWithText("Squat").assertExists()

        compose.onNode(choice("Legs")).performClick()
        compose.waitUntilGone(hasText("Bench"))
        compose.onNode(choice("Legs")).assertIsSelected()
        compose.onNode(choice("All")).assertIsNotSelected()
        compose.onNodeWithText("Squat").assertExists()

        compose.onNode(choice("Back")).performClick()
        compose.waitFor(hasText("No records for this group yet"))
        compose.onNode(choice("All")).performClick()
        compose.waitFor(hasText("Bench"))
    }

    @Test
    fun timedExerciseShowsSeconds() {
        val plank = exercise("Plank", MuscleGroup.CORE, SetKind.TIMED)
        log(2, plank to listOf(40, 75).map { SetType.NORMAL to SetPerf(SetKind.TIMED, durationSec = it) })
        compose.showRecords(container)
        compose.waitFor(card("Plank", "Longest hold", "75", "s", "75 s"))
        compose.onNodeWithText("Est. 1 rep max").assertDoesNotExist()
        compose.onNodeWithText("Heaviest").assertDoesNotExist()
    }

    @Test
    fun assistedExerciseShowsTheLowestAssistance() {
        val dips = exercise("Dips", MuscleGroup.ARMS, SetKind.ASSISTED)
        log(2, dips to listOf(30.0 to 12, 20.0 to 5).map { (kg, reps) -> SetType.NORMAL to SetPerf(SetKind.ASSISTED, kg, reps) })
        compose.showRecords(container)
        compose.waitFor(card("Dips", "Least assist", "20", "20 kg × 5"))
        compose.onNodeWithText("Least assistance").assertDoesNotExist()
    }

    /** Looks at the text as it was laid out and drawn: semantics have the whole text even when it is cut off. */
    @Test
    fun everyTextOfACardIsDrawnWhole() {
        assertEquals("made for the phone's width", 1080, targetContext().resources.displayMetrics.widthPixels)
        val assisted = exercise("Dips", MuscleGroup.ARMS, SetKind.ASSISTED)
        val figures = listOf(
            Triple("Squat", exercise("Squat", MuscleGroup.LEGS) to listOf(kg(225.0, 1)), "225" to "kg"),
            Triple("Press", exercise("Press", MuscleGroup.LEGS) to listOf(kg(1000.0, 1)), "1000" to "kg"),
            Triple("Pushups", exercise("Pushups", MuscleGroup.CHEST, SetKind.BODYWEIGHT_REPS) to listOf(SetType.NORMAL to SetPerf(SetKind.BODYWEIGHT_REPS, reps = 25)), "25" to "reps"),
            Triple("Plank", exercise("Plank", MuscleGroup.CORE, SetKind.TIMED) to listOf(SetType.NORMAL to SetPerf(SetKind.TIMED, durationSec = 120)), "120" to "s"),
            Triple("Dips", assisted to listOf(SetType.NORMAL to SetPerf(SetKind.ASSISTED, 112.25, 8)), "112.25" to "kg"),
        )
        log(2, *figures.map { it.second }.toTypedArray())
        compose.showRecords(container)
        compose.waitFor(hasText("Dips"))
        val problems = mutableListOf<String>()
        for ((name, _, figure) in figures) {
            compose.scrollTo(hasText(name))
            compose.waitForIdle()
            val card = hasAnyAncestor(hasClickAction() and hasAnyDescendant(hasText(name)))
            val texts = compose.onAllNodes(card and SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true)
            val nodes = texts.fetchSemanticsNodes()
            val all = nodes.map { it.config[SemanticsProperties.Text].single().text }
            for (part in listOf(figure.first, figure.second, "Best set")) assertTrue("$part in $all", part in all)
            nodes.forEachIndexed { i, node ->
                val layout = texts[i].layout()
                val drawn = all[i].take(layout.getLineEnd(0, visibleEnd = true))
                if (drawn != all[i] || layout.getLineRight(0) > layout.size.width + 1) problems += "$name: '${all[i]}' is drawn as '$drawn'"
            }
            // The column of the figure ends where the chart's gap begins: 10 + 118 units into the card.
            val unit = PixelGrid.unitPx(1080)
            val columnEnd = compose.onNode(hasText(name) and hasClickAction()).fetchSemanticsNode().positionInRoot.x + (10 + 118) * unit
            val i = all.indexOf(figure.second)
            val unitText = texts[i].layout()
            val last = unitText.getBoundingBox(figure.second.lastIndex).translate(nodes[i].positionInRoot)
            if (last.right > columnEnd + 1) problems += "$name: $figure ends at ${last.right}, its column at $columnEnd"
        }
        assertEquals(emptyList<String>(), problems)
    }

    private fun SemanticsNodeInteraction.layout(): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!(results)
        return results.single()
    }

    /** UI spec 2.3, for a whole card: it goes down 4 units, and its shadow is gone. */
    @Test
    fun aCardHasAnArrowAndGoesDownWhileItIsPressed() {
        log(2, exercise("Bench", MuscleGroup.CHEST) to listOf(kg(45.0, 10)))
        compose.showRecords(container)
        compose.waitFor(hasText("Bench"))
        compose.assertGoesDownWhilePressed("Bench", arrow = Pal.white)
    }

    @Test
    fun deletingTheRecordWorkoutLowersTheRecord() {
        val bench = exercise("Bench", MuscleGroup.CHEST)
        log(9, bench to listOf(kg(30.0, 10)))
        val best = log(2, bench to listOf(kg(43.5, 10)))
        compose.showRecords(container)
        compose.waitFor(card("58", "43.5 kg × 10"))
        container.workoutWrites.add { container.workouts.delete(best) }
        compose.waitFor(card("40", "30 kg × 10"))
        compose.onNodeWithText("43.5 kg × 10").assertDoesNotExist()
    }

    /** Through the repository: there is no screen yet that edits a finished workout. */
    @Test
    fun editingASetChangesTheRecord() {
        val bench = exercise("Bench", MuscleGroup.CHEST)
        log(9, bench to listOf(kg(30.0, 10)))
        val typo = log(2, bench to listOf(kg(435.0, 10)))
        compose.showRecords(container)
        compose.waitFor(card("580", "435 kg × 10"))
        val set = runBlocking { container.workouts.get(typo)!!.exercises.single().sets.single() }
        container.workoutWrites.add { container.workouts.updateSet(set.id, 43.5, 10, null) }
        compose.waitFor(card("58", "43.5 kg × 10"))
        compose.onNodeWithText("435 kg × 10").assertDoesNotExist()
    }

    @Test
    fun saysSoWhenNothingIsLogged() {
        compose.showRecords(container)
        compose.waitFor(hasText("Nothing logged yet"))
        compose.onNodeWithText("Finish a workout and it shows up here").assertExists()
        compose.onNode(choice("History")).performClick()
        compose.waitFor(choice("History") and SemanticsMatcher.expectValue(SemanticsProperties.Selected, true))
        compose.waitFor(hasText("Nothing logged yet"))
    }

    @Test
    fun theSwitchChangesTheContentAndKeepsTheTab() {
        log(2, exercise("Bench", MuscleGroup.CHEST) to listOf(kg(45.0, 10)))
        compose.showRecords(container)
        compose.waitFor(hasText("Bench"))
        compose.onNode(choice("Records")).assertIsSelected()
        compose.onNode(choice("History")).performClick()
        compose.waitFor(hasText("Session"))
        compose.onNode(choice("History")).assertIsSelected()
        compose.onNodeWithText("Bench").assertDoesNotExist()
        compose.onNode(isRecordsTab).assertIsSelected()
        compose.onNode(choice("Records")).performClick()
        compose.waitFor(hasText("Bench"))
    }

    private val isRecordsTab = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab) and hasText("Records")

    @Test
    fun touchTargetsAreAtLeast48dp() {
        val bench = exercise("Bench", MuscleGroup.CHEST)
        log(2, bench to listOf(kg(45.0, 10)))
        compose.showRecords(container)
        compose.waitFor(hasText("Bench"))
        for (text in listOf("Records", "History", "All", "Chest")) compose.assertAtLeast48dp(choice(text))
        compose.onNodeWithText("Bench").performClick()
        compose.waitFor(hasText("Back"))
        compose.assertAtLeast48dp(button("Back"))
    }

    @Test
    fun aCardOpensTheExercisesOwnPage() {
        val bench = exercise("Bench", MuscleGroup.CHEST)
        log(9, bench to listOf(kg(60.0, 5)))
        log(2, bench to listOf(kg(45.0, 10), kg(45.0, 9)))
        compose.showRecords(container)
        compose.waitFor(hasText("Bench"))
        compose.onNodeWithText("Bench").performClick()
        compose.waitFor(card("Best set volume", "450 kg", "45 kg × 10"))
        compose.onNode(isHeading()).assertTextEquals("Bench")
        compose.onNode(isRecordsTab).assertIsSelected()
        compose.onNode(card("Best session volume", "855 kg")).assertExists()
        compose.scrollTo(card("60 kg", "5 reps"))
        compose.scrollTo(card("45 kg", "10 reps"))
        compose.onNodeWithText("Back").performClick()
        compose.waitFor(choice("History"))
        compose.onNode(isHeading()).assertTextEquals("Records")
    }
}
