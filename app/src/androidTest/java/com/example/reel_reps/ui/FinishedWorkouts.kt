package com.example.reel_reps.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.example.reel_reps.AppContainer
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.core.logging.SetPerf
import com.example.reel_reps.core.logging.SetType
import com.example.reel_reps.data.setsOf
import com.example.reel_reps.data.targetContext
import com.example.reel_reps.ui.pixel.PixelGridProvider
import com.example.reel_reps.ui.pixel.PixelOverlayHost
import com.example.reel_reps.ui.shell.AppShell
import org.junit.Assert.assertTrue

typealias ShellRule = AndroidComposeTestRule<*, ComponentActivity>

fun kg(weightKg: Double, reps: Int) = SetType.NORMAL to SetPerf(SetKind.WEIGHT_REPS, weightKg, reps)

fun warmup(weightKg: Double, reps: Int) = SetType.WARMUP to SetPerf(SetKind.WEIGHT_REPS, weightKg, reps)

/** An empty database file of its own. */
fun freshContainer(database: String): AppContainer {
    targetContext().deleteDatabase(database)
    return AppContainer(targetContext(), database)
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

fun button(text: String) = hasText(text) and hasClickAction()

fun ShellRule.assertAtLeast48dp(matcher: SemanticsMatcher) {
    val atLeast = 48 * targetContext().resources.displayMetrics.density - .5f
    val bounds = onNode(matcher).fetchSemanticsNode().touchBoundsInRoot
    assertTrue("$bounds is smaller than $atLeast", bounds.width >= atLeast && bounds.height >= atLeast)
}
