package com.example.reel_reps

import android.content.Intent
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ActivityScenario
import com.example.reel_reps.data.db.WorkoutEntity
import com.example.reel_reps.data.targetContext
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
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
}
