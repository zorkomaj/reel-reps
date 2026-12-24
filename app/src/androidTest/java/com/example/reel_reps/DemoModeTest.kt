package com.example.reel_reps

import android.content.Intent
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import com.example.reel_reps.data.db.WorkoutEntity
import com.example.reel_reps.data.targetContext
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class DemoModeTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val context = targetContext()
    private val real = (context.applicationContext as ReelRepsApplication).container
    private var workoutId = 0L

    /** A workout in progress is a row that also shows on screen: in the centre button. */
    @Before
    fun putAWorkoutInTheRealDatabase() = runBlocking {
        workoutId = real.database.workoutDao().insert(WorkoutEntity(title = "Real workout", startedAtMs = 1_234L))
    }

    @After
    fun removeIt() = runBlocking { real.workouts.delete(workoutId) }

    private fun launch(demo: String?): ActivityScenario<MainActivity> {
        val intent = Intent(context, MainActivity::class.java)
        if (demo != null) intent.putExtra("demo", demo)
        return ActivityScenario.launch(intent)
    }

    private fun waitForCentreButton(description: String) = compose.waitUntil(20_000) {
        compose.onAllNodes(hasContentDescription(description)).fetchSemanticsNodes().isNotEmpty()
    }

    @Test
    fun demoModeNeverTouchesTheRealDatabase() {
        val before = runBlocking { real.workouts.get(workoutId) }
        val finished = runBlocking { real.workouts.observeFinished().first() }

        launch("today").use {
            waitForCentreButton("Start workout")
            assertEquals(before, runBlocking { real.workouts.get(workoutId) })
            assertEquals(finished, runBlocking { real.workouts.observeFinished().first() })
        }

        val realFile = File(real.database.openHelper.writableDatabase.path!!)
        val demoFile = context.getDatabasePath(DemoMode.DATABASE_NAME)
        assertTrue(realFile.exists())
        assertTrue(demoFile.exists())
        assertNotEquals(realFile.canonicalFile, demoFile.canonicalFile)
    }

    @Test
    fun aLaunchAfterADemoUsesTheRealDatabase() {
        launch("today").use { waitForCentreButton("Start workout") }
        launch(null).use { waitForCentreButton("Workout in progress") }
    }

    @Test
    fun opensTheRequestedScreen() {
        launch("journal").use {
            waitForCentreButton("Start workout")
            compose.onNodeWithText("Opens when the fish arrive").assertExists()
        }
    }

    /** The launcher would bring a demo left in its task back, and the next sets would go to its file. */
    @Test
    fun aDemoActivityEndsItselfWhenStopped() {
        launch("today").use { scenario ->
            waitForCentreButton("Start workout")
            val activity = scenario.activity()
            scenario.moveToState(Lifecycle.State.CREATED)
            assertTrue("still alive after being stopped", activity.isFinishing || activity.isDestroyed)
        }
    }

    @Test
    fun aNormalActivitySurvivesBeingStopped() {
        launch(null).use { scenario ->
            waitForCentreButton("Workout in progress")
            val activity = scenario.activity()
            scenario.moveToState(Lifecycle.State.CREATED)
            assertFalse(activity.isFinishing || activity.isDestroyed)
            // Closing a scenario that is still stopped waits for a 45 s timeout.
            scenario.moveToState(Lifecycle.State.RESUMED)
        }
    }

    private fun ActivityScenario<MainActivity>.activity(): MainActivity {
        lateinit var found: MainActivity
        onActivity { found = it }
        return found
    }

    @Test
    fun everyDemoValueOpensItsDestination() {
        val expected = listOf(
            "today" to "Today",
            "workout" to "Workout",
            "workout-rest" to "Workout",
            "journal" to "Journal",
            "tank" to "Aquarium",
            "records" to "Records",
        )
        for ((demo, title) in expected) {
            launch(demo).use {
                waitForCentreButton("Start workout")
                compose.waitForIdle()
                assertEquals("selected for $demo", listOf(title), selectedDestinations())
                assertEquals("sign for $demo", listOf(title), texts(isHeading()))
            }
        }
    }

    /** The centre button counts too: it carries the same selected state as the four tabs. */
    private fun selectedDestinations(): List<String> =
        texts(SemanticsMatcher.expectValue(SemanticsProperties.Selected, true))

    private fun texts(matcher: SemanticsMatcher): List<String> =
        compose.onAllNodes(matcher).fetchSemanticsNodes()
            .flatMap { node -> node.config[SemanticsProperties.Text].map { it.text } }
}
