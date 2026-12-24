package com.example.reel_reps.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import com.example.reel_reps.AppContainer
import com.example.reel_reps.data.targetContext
import com.example.reel_reps.ui.pixel.PixelGridProvider
import com.example.reel_reps.ui.shell.AppShell
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

private const val TEST_DB = "shell-test.db"
private const val CLOSED = "Opens when the fish arrive"

class ShellTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private lateinit var container: AppContainer

    @Before
    fun showShell() {
        targetContext().deleteDatabase(TEST_DB)
        container = AppContainer(targetContext(), TEST_DB)
        compose.setContent { PixelGridProvider { AppShell(container) } }
        compose.waitUntil(5_000) { centreTexts("Start workout").isNotEmpty() }
    }

    @After
    fun deleteDatabase() {
        targetContext().deleteDatabase(TEST_DB)
    }

    private val isTab = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)

    private fun tab(label: String) = compose.onNode(isTab and hasText(label))

    private fun assertSign(title: String) = compose.onNode(isHeading()).assertTextEquals(title)

    private fun pressBack() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    @Test
    fun showsFourLabelledDestinationsAndCentreButton() {
        compose.onAllNodes(isTab).assertCountEquals(4)
        for (label in listOf("Today", "Journal", "Aquarium", "Records")) tab(label).assertIsDisplayed()
        compose.onNodeWithContentDescription("Start workout").assertIsDisplayed().assert(hasText("Workout"))
    }

    @Test
    fun everyBottomBarTargetIsAtLeast48dp() {
        val atLeast = 48 * targetContext().resources.displayMetrics.density
        val targets = listOf("Today", "Journal", "Aquarium", "Records").map(::tab) +
            compose.onNodeWithContentDescription("Start workout")
        for (target in targets) {
            val bounds = target.fetchSemanticsNode().boundsInRoot
            assertTrue("$bounds is smaller than $atLeast", bounds.width >= atLeast && bounds.height >= atLeast)
        }
    }

    @Test
    fun journalAndAquariumShowClosedKiosk() {
        for (label in listOf("Journal", "Aquarium")) {
            tab(label).performClick()
            assertSign(label)
            compose.onNodeWithText(CLOSED).assertIsDisplayed()
        }
        for (label in listOf("Today", "Records")) {
            tab(label).performClick()
            assertSign(label)
            compose.onNodeWithText(CLOSED).assertDoesNotExist()
        }
    }

    @Test
    fun centreButtonShowsElapsedTimeWhileAWorkoutRuns() {
        val startedAt = System.currentTimeMillis() - (3_600 + 2 * 60) * 1_000L
        val workoutId = runBlocking { container.workouts.start(null, "Test", startedAt) }
        compose.waitUntil(5_000) { centreTexts("Workout in progress").isNotEmpty() }
        val first = centreTexts("Workout in progress").single()
        assertTrue(first, first.matches(Regex("1:02:\\d\\d")))
        compose.waitUntil(5_000) { centreTexts("Workout in progress").single() != first }

        runBlocking { container.workouts.discard(workoutId) }
        compose.waitUntil(5_000) { centreTexts("Start workout") == listOf("Workout") }
    }

    private fun centreTexts(description: String): List<String> =
        compose.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf(description)))
            .fetchSemanticsNodes()
            .flatMap { node -> node.config[SemanticsProperties.Text].map { it.text } }

    @Test
    fun onlyTheOpenTabIsSelected() {
        tab("Today").assertIsSelected()
        tab("Records").performClick()
        tab("Records").assertIsSelected()
        for (label in listOf("Today", "Journal", "Aquarium")) tab(label).assertIsNotSelected()
        compose.onNodeWithContentDescription("Start workout").performClick()
        assertSign("Workout")
        compose.onAllNodes(isTab and SemanticsMatcher.expectValue(SemanticsProperties.Selected, true))
            .assertCountEquals(0)
    }

    @Test
    fun backReturnsToTodayThenLeavesTheApp() {
        tab("Journal").performClick()
        tab("Records").performClick()
        pressBack()
        assertSign("Today")
        pressBack()
        compose.waitUntil(5_000) { compose.activityRule.scenario.state < Lifecycle.State.RESUMED }
    }
}
