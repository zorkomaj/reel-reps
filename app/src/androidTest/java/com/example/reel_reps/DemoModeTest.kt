package com.example.reel_reps

import android.app.ActivityManager
import android.app.NotificationManager
import android.content.Intent
import android.os.Looper
import android.os.SystemClock
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import com.example.reel_reps.core.game.Water
import com.example.reel_reps.data.db.WorkoutEntity
import com.example.reel_reps.data.targetContext
import com.example.reel_reps.rest.allowNotifications
import com.example.reel_reps.rest.pendingRestAlarms
import com.example.reel_reps.ui.journal.waterTitle
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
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
        return ActivityScenario.launch(intent(demo))
    }

    private fun waitForCentreButton(description: String) = compose.waitUntil(20_000) {
        compose.onAllNodes(hasContentDescription(description)).fetchSemanticsNodes().isNotEmpty()
    }

    @Test
    fun demoModeNeverTouchesTheRealDatabase() {
        val before = runBlocking { real.workouts.get(workoutId) }
        val finished = runBlocking { real.workouts.observeFinished().first() }

        launch("today").use { scenario ->
            assertWorksOn(DemoMode.DATABASE_NAME, scenario.activity())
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
        launch("today").use { scenario ->
            assertWorksOn(DemoMode.DATABASE_NAME, scenario.activity())
            waitForCentreButton("Start workout")
        }
        launch(null).use { scenario ->
            assertWorksOn(AppContainer.DATABASE_NAME, scenario.activity())
            waitForCentreButton("Workout in progress")
        }
    }

    @Test
    fun opensTheRequestedScreen() {
        launch("journal").use {
            waitForCentreButton("Start workout")
            compose.onNode(isHeading() and hasText("Journal")).assertExists()
        }
    }

    /** The launcher would bring a demo left in its task back, and the next sets would go to its file. */
    @Test
    fun aDemoActivityEndsItselfWhenStopped() {
        launch("today").use { scenario ->
            waitForCentreButton("Start workout")
            val activity = scenario.activity()
            // Not moveToState(CREATED): the activity passes that state on its way out, often unseen.
            context.startActivity(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            waitFor { activity.isDestroyed }
            assertTrue("still alive after being stopped", activity.isDestroyed)
            assertEquals("tasks left behind", 0, tasks().size)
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

    private fun assertWorksOn(database: String, activity: MainActivity) {
        compose.waitUntil(20_000) { activity.shownContainer != null }
        assertEquals(database, activity.shownDatabase())
    }

    private fun MainActivity.shownDatabase() = shownContainer?.database?.openHelper?.databaseName

    private fun ActivityScenario<MainActivity>.activity(): MainActivity {
        lateinit var found: MainActivity
        onActivity { found = it }
        return found
    }

    @Test
    fun aDemoReplacesARunningDemo() = replaces(first = intent("workout"), second = intent("journal")) {
        assertShows("Journal", "Start workout", DemoMode.DATABASE_NAME)
    }

    @Test
    fun aDemoReplacesANormalActivity() = replaces(first = intent(null), second = intent("journal")) {
        assertShows("Journal", "Start workout", DemoMode.DATABASE_NAME)
    }

    @Test
    fun aNormalLaunchReplacesARunningDemo() = replaces(first = intent("workout"), second = intent(null)) {
        assertShows("Today", "Workout in progress", AppContainer.DATABASE_NAME)
    }

    /** The launcher's intent differs from a bare one: without `singleTop`, Android stacks the two. */
    @Test
    fun aDemoReplacesAnActivityFromTheLauncher() = replaces(first = launcherIntent(), second = intent("journal")) {
        assertShows("Journal", "Start workout", DemoMode.DATABASE_NAME)
    }

    @Test
    fun theLauncherReplacesARunningDemo() = replaces(first = intent("workout"), second = launcherIntent()) {
        assertShows("Today", "Workout in progress", AppContainer.DATABASE_NAME)
    }

    @Test
    fun aNormalLaunchLeavesANormalActivityAlone() {
        ActivityScenario.launch<MainActivity>(intent(null)).use { scenario ->
            waitForCentreButton("Workout in progress")
            val activity = scenario.activity()
            compose.onNodeWithText("Records").performClick()
            startOverIt(intent(null))
            Thread.sleep(3_000)
            assertSame(activity, resumed())
            assertFalse(activity.isFinishing)
            assertShows("Records", "Workout in progress", AppContainer.DATABASE_NAME)
        }
    }

    private fun notificationTap() = intent(null).putExtra("open_workout", true)

    @Test
    fun aTapOnTheNotificationOpensTheWorkout() {
        ActivityScenario.launch<MainActivity>(notificationTap()).use {
            assertShows("Real workout", "Workout in progress", AppContainer.DATABASE_NAME)
        }
        ActivityScenario.launch<MainActivity>(intent(null)).use { scenario ->
            waitForCentreButton("Workout in progress")
            val activity = scenario.activity()
            compose.onNodeWithText("Records").performClick()
            startOverIt(notificationTap())
            compose.waitUntil(20_000) { "Real workout" in texts(isHeading()) }
            assertSame(activity, resumed())
        }
    }

    /** The page lies over the Workout screen, which stays the chosen one in the bar. */
    @Test
    fun aTapOnTheNotificationLeavesAPageOfTheWorkout() {
        ActivityScenario.launch<MainActivity>(notificationTap()).use {
            compose.waitUntil(20_000) { "Real workout" in texts(isHeading()) }
            compose.onNodeWithText("+ Add exercise").performClick()
            compose.waitUntil(20_000) { texts(isHeading()).let { it.isNotEmpty() && "Real workout" !in it } }
            startOverIt(notificationTap())
            compose.waitUntil(20_000) { "Real workout" in texts(isHeading()) }
        }
    }

    @Test
    fun aTapOnAnOldNotificationOnlyOpensTheApp() {
        runBlocking { real.workouts.delete(workoutId) }
        ActivityScenario.launch<MainActivity>(notificationTap()).use {
            assertShows("Today", "Start workout", AppContainer.DATABASE_NAME)
        }
    }

    @Test
    fun aTapOnTheNotificationReplacesARunningDemo() = replaces(intent("journal"), notificationTap()) {
        compose.waitUntil(20_000) { "Real workout" in texts(isHeading()) }
        assertShows("Real workout", "Workout in progress", AppContainer.DATABASE_NAME)
    }

    @Test
    fun theRestDemoShowsARestInsideTheAppOnly() {
        allowNotifications() // without it there would be none in any case
        launch("workout-rest").use {
            compose.waitUntil(20_000) {
                compose.onAllNodes(hasText("Reel in")).fetchSemanticsNodes().isNotEmpty()
            }
            val shown = context.getSystemService(NotificationManager::class.java).activeNotifications
            assertEquals("notifications", 0, shown.size)
            assertEquals("alarms", emptyList<String>(), pendingRestAlarms())
            assertEquals(null, real.restTimer.state.value)
        }
    }

    /** Starts [second] over [first] the way adb does without `-S`, and waits until it has settled. */
    private fun replaces(first: Intent, second: Intent, check: () -> Unit) {
        val scenario = ActivityScenario.launch<MainActivity>(first)
        try {
            compose.waitUntil(20_000) { resumed()?.shownContainer != null }
            val old = scenario.activity()
            startOverIt(second)
            waitFor { old.isDestroyed && resumed() != null }
            val now = resumed()
            assertNotEquals("nothing is on screen", null, now)
            assertNotEquals("the old activity is still in front", old, now)
            assertTrue("the old activity is still alive", old.isDestroyed)
            assertEquals("activities in the task", 1, tasks().single().taskInfo?.numActivities)
            check()
        } finally {
            onMain { resumed()?.finishAndRemoveTask() }
            scenario.close()
        }
    }

    /** The titles on the plates within Today, the Aquarium and the Journal, whichever water that shows. */
    private val sectionTitles = setOf("Pick a routine", "Your waters", "Favourites") +
        listOf(true, false).flatMap { open -> Water.entries.map { waterTitle(it, hiddenOpen = open) } }

    /** The titles on the awnings. */
    private fun signs() = texts(isHeading()) - sectionTitles

    private fun assertShows(title: String, centre: String, database: String) {
        waitForCentreButton(centre)
        compose.waitForIdle()
        assertEquals(listOf(title), signs())
        assertEquals(database, resumed()?.shownDatabase())
    }

    private fun intent(demo: String?) = Intent(context, MainActivity::class.java).apply {
        if (demo != null) putExtra("demo", demo)
    }

    private fun launcherIntent() = intent(null).setAction(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)

    private fun startOverIt(intent: Intent) = context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

    private fun tasks() = context.getSystemService(ActivityManager::class.java).appTasks

    /** Gives up quietly: the assertions that follow say what is wrong. Nothing recomposes meanwhile. */
    private fun waitFor(condition: () -> Boolean) {
        val deadline = SystemClock.uptimeMillis() + 15_000
        while (!condition() && SystemClock.uptimeMillis() < deadline) Thread.sleep(100)
    }

    private fun <T> onMain(block: () -> T): T {
        if (Looper.myLooper() == Looper.getMainLooper()) return block()
        var result: Result<T>? = null
        InstrumentationRegistry.getInstrumentation().runOnMainSync { result = runCatching(block) }
        return result!!.getOrThrow()
    }

    private fun resumed(): MainActivity? = onMain {
        ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED)
            .filterIsInstance<MainActivity>().firstOrNull()
    }

    @Test
    fun everyDemoValueOpensItsDestination() {
        val expected = listOf(
            "today" to "Today", "today-four" to "Today", "journal" to "Journal", "tank" to "Aquarium", "records" to "Records",
        )
        for ((demo, title) in expected) {
            launch(demo).use {
                waitForCentreButton("Start workout")
                compose.waitForIdle()
                assertEquals("selected for $demo", listOf(title), selectedDestinations())
                assertEquals("sign for $demo", listOf(title), signs())
            }
        }
        // These come with a workout in progress: the sign is its title, the centre button its time.
        for ((demo, title) in listOf("workout" to "Push day", "workout-rest" to "Push day", "workout-kinds" to "Mixed day")) {
            launch(demo).use {
                waitForCentreButton("Workout in progress")
                compose.waitUntil(20_000) { title in signs() }
                val time = selectedDestinations().single()
                // 24:10 when it was seeded, and running since: a slow start shows more.
                assertTrue("selected for $demo: $time", time.matches(Regex("(2[4-9]|[345]\\d):\\d\\d")))
            }
        }
    }

    @Test
    fun everyRecordsPageOpensUnderItsTab() {
        val pages = listOf(
            "exercise-records" to "Lat Pulldown (Cable)", "history" to "Records", "workout-detail" to "Full body",
        )
        for ((demo, title) in pages) {
            launch(demo).use {
                waitForCentreButton("Start workout")
                compose.waitUntil(20_000) { signs() == listOf(title) }
                assertEquals("selected for $demo", listOf("Records"), selectedDestinations())
                if (demo == "history") compose.waitUntil(20_000) { "Full body" in texts(hasClickAction()) }
            }
        }
    }

    /** Its exercises are headings too, as on the workout screen. */
    @Test
    fun theEditModeOpensUnderRecords() {
        launch("history-edit").use {
            waitForCentreButton("Start workout")
            compose.waitUntil(20_000) { "Push day" in signs() }
            compose.waitUntil(20_000) { compose.onAllNodesWithText("+ Add set").fetchSemanticsNodes().isNotEmpty() }
            assertEquals(listOf("Records"), selectedDestinations())
        }
    }

    @Test
    fun theKitIsShownInPlaceOfTheApp() {
        for ((demo, text) in listOf("kit" to "Small text on a plate", "kit-dialog" to "Discard this workout?")) {
            launch(demo).use { scenario ->
                compose.waitUntil(20_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
                assertEquals("shell for $demo", null, scenario.activity().shownContainer)
            }
        }
    }

    @Test
    fun everyPageHasADemo() {
        val expected = listOf(
            "backroom" to "Back room",
            "backup" to "Backup",
            "export" to "Export",
            "picker" to "Exercises",
            "routines" to "Routines",
            "routine-editor" to "Edit routine",
            "import" to "Which exercises are these?",
            "import-working" to "Import from Hevy",
            "import-failed" to "In this file",
            "import-result" to "Import done",
            "measurements" to "Measurements",
        )
        for ((demo, title) in expected) {
            launch(demo).use { scenario ->
                waitForCentreButton("Start workout")
                compose.waitUntil(20_000) { title in texts(isHeading()) }
                assertEquals("selected for $demo", true, "Today" in selectedDestinations())
                assertWorksOn(DemoMode.DATABASE_NAME, scenario.activity())
            }
        }
    }

    @Test
    fun theRestoreQuestionHasADemo() {
        launch("backup-restore").use { scenario ->
            compose.waitUntil(20_000) { "Replace everything?" in texts(isHeading()) }
            assertWorksOn(DemoMode.DATABASE_NAME, scenario.activity())
        }
    }

    /** The centre button counts too: it carries the same selected state as the four tabs. */
    private fun selectedDestinations(): List<String> =
        texts(SemanticsMatcher.expectValue(SemanticsProperties.Selected, true) and !isChoiceWithinAScreen)

    /** Today's chosen routine, the Records switch and its filters are selected as well, but no destinations. */
    private val isChoiceWithinAScreen = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)

    private fun texts(matcher: SemanticsMatcher): List<String> =
        compose.onAllNodes(matcher).fetchSemanticsNodes()
            .flatMap { node -> node.config[SemanticsProperties.Text].map { it.text } }
}
