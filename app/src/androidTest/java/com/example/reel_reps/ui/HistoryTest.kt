package com.example.reel_reps.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.reel_reps.AppContainer
import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.core.logging.SetPerf
import com.example.reel_reps.core.logging.SetType
import com.example.reel_reps.data.DAY_MS
import com.example.reel_reps.data.targetContext
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.records.dateText
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

private const val TEST_DB = "history-test.db"

class HistoryTest {
    @get:Rule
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

    @After
    fun deleteDatabase() {
        targetContext().deleteDatabase(TEST_DB)
    }

    private fun logPushDay(daysAgo: Int = 2): Long = runBlocking {
        container.logWorkout(
            "Push day", now - daysAgo * DAY_MS,
            bench to listOf(warmup(20.0, 12), kg(45.0, 10), kg(47.5, 8)),
            plank to listOf(SetType.NORMAL to SetPerf(SetKind.TIMED, durationSec = 40)),
            minutes = 65,
        )
    }

    private fun finished() = runBlocking { container.workouts.observeFinished().first() }

    private fun openPushDay() {
        compose.showHistory(container)
        compose.waitFor(hasText("Push day"))
        compose.onNodeWithText("Push day").performClick()
        compose.waitFor(hasText("Back"))
        compose.waitFor(hasText("KG × Reps"))
    }

    @Test
    fun newestFirst() {
        runBlocking {
            container.logWorkout("Middle", now - 5 * DAY_MS, bench to listOf(kg(45.0, 10)))
            container.logWorkout("Newest", now - 1 * DAY_MS, bench to listOf(kg(193.0, 10)))
            container.logWorkout("Oldest", now - 9 * DAY_MS, bench to listOf(kg(45.0, 10)))
        }
        compose.showHistory(container)
        compose.waitFor(hasText("Newest"))
        val tops = listOf("Newest", "Middle", "Oldest").map {
            compose.onNodeWithText(it).fetchSemanticsNode().boundsInRoot.top
        }
        assertEquals(tops.sorted(), tops)
        assertEquals(3, tops.distinct().size)
        val date = dateText(now - DAY_MS - 48 * 60_000L, ZoneId.systemDefault())
        compose.onNode(hasText("Newest") and hasText(date) and hasText("48m") and hasText("1,930 kg") and hasText("1"))
            .assertExists()
    }

    @Test
    fun openShowsSets() {
        val id = logPushDay()
        runBlocking {
            container.workouts.setWorkoutNote(id, "Quiet evening")
            container.workouts.setNote(container.workouts.get(id)!!.exercises.first().entry.id, "Seat high")
        }
        openPushDay()
        compose.onNode(isHeading()).assertTextEquals("Push day")
        compose.onNodeWithText("1h 05m").assertExists()
        compose.onNodeWithText("830 kg").assertExists()
        compose.onNodeWithText("Quiet evening").assertExists()
        compose.onNodeWithText("Seat high").assertExists()
        compose.onNode(hasText("Warm-up set") and hasText("20 × 12")).assertExists()
        compose.onNode(hasText("Set 1") and hasText("45 × 10")).assertExists()
        compose.onNode(hasText("Set 2") and hasText("47.5 × 8")).assertExists()
        compose.scrollTo(hasText("Set 1") and hasText("40 s"))
        for (absent in listOf("Edit", "XP", "Done")) compose.onNodeWithText(absent, substring = true).assertDoesNotExist()
    }

    @Test
    fun deleteAsksFirstThenRemoves() {
        logPushDay()
        openPushDay()
        compose.scrollTo(hasText("Delete"))
        compose.onNodeWithText("Delete").performClick()
        compose.waitFor(hasText("Delete workout?"))
        compose.onNodeWithText("records and previous values", substring = true).assertExists()
        compose.onNodeWithText("Keep").performClick()
        compose.waitUntilGone(hasText("Delete workout?"))
        assertEquals(1, finished().size)

        compose.onNodeWithText("Delete").performClick()
        compose.waitFor(hasText("Delete workout?"))
        compose.onNodeWithText("Delete").performClick()
        compose.waitFor(hasText("Nothing logged yet"))
        compose.onNode(choice("History")).assertIsSelected()
        assertTrue(finished().isEmpty())
    }

    @Test
    fun saveAsRoutineCreatesOne() {
        logPushDay()
        openPushDay()
        compose.scrollTo(hasText("Save as routine"))
        compose.onNodeWithText("Save as routine").performClick()
        compose.waitFor(hasText("Save as routine?"))
        compose.onNodeWithText("\"Push day\"", substring = true).assertExists()
        assertTrue(runBlocking { container.routines.observeAll().first() }.isEmpty())
        compose.onNodeWithText("Save").performClick()
        compose.waitFor(hasText("Saved as routine"))
        compose.onNodeWithText("Saved as routine").assertIsNotEnabled()

        val routine = runBlocking { container.routines.observeAll().first() }.single()
        assertEquals("Push day", routine.routine.name)
        // The warm-up is not counted.
        assertEquals(listOf(bench to 2, plank to 1), routine.exercises.map { it.exercise.id to it.entry.targetSets })
    }

    @Test
    fun aRoutineNameIsShortAndNotGivenTwice() {
        runBlocking { container.logWorkout("Upper body and some arms", now - DAY_MS, bench to listOf(kg(45.0, 10))) }
        compose.showHistory(container)
        for (name in listOf("Upper body and some", "Upper body and som 2")) {
            compose.waitFor(hasText("Upper body and some arms"))
            compose.onNodeWithText("Upper body and some arms").performClick()
            compose.waitFor(hasText("Back"))
            compose.waitFor(hasText("KG × Reps"))
            compose.scrollTo(hasText("Save as routine"))
            compose.onNodeWithText("Save as routine").performClick()
            compose.waitFor(hasText("\"$name\"", substring = true))
            compose.onNodeWithText("Save").performClick()
            compose.waitFor(hasText("Saved as routine"))
            compose.onNodeWithText("Back").performClick()
            compose.waitFor(choice("History"))
        }
        val names = runBlocking { container.routines.observeAll().first() }.map { it.routine.name }
        assertEquals(listOf("Upper body and some", "Upper body and som 2"), names)
    }

    @Test
    fun aWorkoutHasAnArrowAndGoesDownWhileItIsPressed() {
        logPushDay()
        compose.showHistory(container)
        compose.waitFor(hasText("Push day"))
        compose.assertGoesDownWhilePressed("Push day", arrow = Pal.sand)
    }

    /** Through the repository: there is no screen yet that edits a finished workout. */
    @Test
    fun editedWorkoutChangesPreviousForTheNextSession() = runBlocking {
        val id = container.logWorkout("Push day", now - 2 * DAY_MS, bench to listOf(kg(45.0, 10), kg(45.0, 9)))
        val first = container.workouts.get(id)!!.exercises.single().sets.first()
        container.workoutWrites.addAndAwait { container.workouts.updateSet(first.id, 50.0, 8, null) }
        assertEquals(listOf(50.0 to 8, 45.0 to 9), nextSession())
        container.workoutWrites.addAndAwait { container.workouts.delete(id) }
        assertEquals(listOf(null to null, null to null, null to null), nextSession())
    }

    /** What the sets of a workout started now are filled in with. */
    private suspend fun nextSession(): List<Pair<Double?, Int?>> {
        val id = container.workouts.start(null, "Next", now)
        container.workouts.addExercise(id, bench, now)
        val sets = container.workouts.get(id)!!.exercises.single().sets.map { it.weightKg to it.reps }
        container.workouts.discard(id)
        return sets
    }
}
