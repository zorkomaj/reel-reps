package com.example.reel_reps.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import com.example.reel_reps.AppContainer
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.core.logging.SetPerf
import com.example.reel_reps.core.logging.SetType
import com.example.reel_reps.data.setsOf
import com.example.reel_reps.data.targetContext
import com.example.reel_reps.data.testContainer
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelGrid
import com.example.reel_reps.ui.pixel.PixelGridProvider
import com.example.reel_reps.ui.pixel.PixelOverlayHost
import com.example.reel_reps.ui.shell.AppShell
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

typealias ShellRule = AndroidComposeTestRule<*, ComponentActivity>

fun kg(weightKg: Double, reps: Int) = SetType.NORMAL to SetPerf(SetKind.WEIGHT_REPS, weightKg, reps)

fun warmup(weightKg: Double, reps: Int) = SetType.WARMUP to SetPerf(SetKind.WEIGHT_REPS, weightKg, reps)

/** An empty database file of its own. */
fun freshContainer(database: String): AppContainer {
    targetContext().deleteDatabase(database)
    return testContainer(database)
}

/** Logs and finishes a workout that lasted [minutes]. */
suspend fun AppContainer.logWorkout(
    title: String,
    endedAtMs: Long,
    vararg exercises: Pair<String, List<Pair<SetType, SetPerf>>>,
    minutes: Int = 48,
): Long {
    val workoutId = workouts.start(null, title, endedAtMs - minutes * 60_000L)
    for ((exerciseId, sets) in exercises) {
        val entryId = workouts.addExercise(workoutId, exerciseId, endedAtMs)
        workouts.setsOf(workoutId, entryId).forEach { workouts.removeSet(it.id) }
        for ((type, perf) in sets) {
            val setId = workouts.addSet(entryId, type, endedAtMs)
            workouts.updateSet(setId, perf.weightKg, perf.reps, perf.durationSec)
            workouts.setDone(setId, endedAtMs)
        }
    }
    workouts.finish(workoutId, endedAtMs)
    return workoutId
}

/** The whole app on [container], with the Records screen open. */
fun ShellRule.showRecords(container: AppContainer) {
    setContent { PixelGridProvider { PixelOverlayHost { AppShell(container) } } }
    waitFor(hasText("Records"))
    onNode(hasText("Records")).performClick()
    waitFor(choice("History"))
}

fun ShellRule.showHistory(container: AppContainer) {
    showRecords(container)
    onNode(choice("History")).performClick()
}

fun ShellRule.count(matcher: SemanticsMatcher) = onAllNodes(matcher).fetchSemanticsNodes().size

fun ShellRule.waitFor(matcher: SemanticsMatcher) = waitUntil(10_000) { count(matcher) > 0 }

fun ShellRule.waitUntilGone(matcher: SemanticsMatcher) = waitUntil(10_000) { count(matcher) == 0 }

/** The page's own list, not the filters, which scroll as well. */
fun ShellRule.scrollTo(matcher: SemanticsMatcher) =
    onNode(hasScrollToNodeAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
        .performScrollToNode(matcher)

/** A button of the switch or of the filters. */
fun choice(text: String) = SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected) and hasText(text) and
    SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)

/** Looks at the drawn plate with [title]: the arrow in its title bar, and UI spec 2.3 for the whole plate. */
fun ShellRule.assertGoesDownWhilePressed(title: String, arrow: Color) {
    val unit = PixelGrid.unitPx(targetContext().resources.displayMetrics.widthPixels)
    val plate = onNode(button(title))
    val box = plate.fetchSemanticsNode().boundsInRoot
    fun titleTop() = onNode(hasText(title) and hasAnyAncestor(hasClickAction()), useUnmergedTree = true)
        .fetchSemanticsNode().positionInRoot.y
    // Units from the plate's right edge and from its top or bottom edge, in the middle of an art pixel.
    fun color(left: Int, fromTop: Int = 0, fromBottom: Int? = null): Color {
        val y = if (fromBottom == null) box.top + (fromTop + 1) * unit else box.bottom + (fromBottom + 1) * unit
        return onRoot().captureToImage().toPixelMap()[(box.right - (left - 1) * unit).toInt(), y.toInt()]
    }
    val restingTop = titleTop()
    assertEquals("the arrow's point", arrow, color(left = 12, fromTop = 16))
    assertEquals("the shadow", Pal.wood, color(left = 40, fromBottom = 4))
    plate.performTouchInput { down(center) }
    // A list waits a moment before it takes a touch for a press.
    waitUntil(5_000) { titleTop() > restingTop }
    assertEquals(4 * unit, titleTop() - restingTop, 1f)
    assertEquals("the outline, where the shadow was", Pal.ink, color(left = 40, fromBottom = 4))
    assertEquals("the arrow's point, 4 lower", arrow, color(left = 12, fromTop = 20))
    plate.performTouchInput { cancel() }
    waitUntil(5_000) { titleTop() == restingTop }
}

fun button(text: String) = hasText(text) and hasClickAction()

fun ShellRule.assertAtLeast48dp(matcher: SemanticsMatcher) {
    val atLeast = 48 * targetContext().resources.displayMetrics.density - .5f
    val bounds = onNode(matcher).fetchSemanticsNode().touchBoundsInRoot
    assertTrue("$bounds is smaller than $atLeast", bounds.width >= atLeast && bounds.height >= atLeast)
}
