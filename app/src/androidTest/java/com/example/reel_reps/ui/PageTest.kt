package com.example.reel_reps.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.platform.app.InstrumentationRegistry
import com.example.reel_reps.AppContainer
import com.example.reel_reps.data.targetContext
import com.example.reel_reps.data.testContainer
import com.example.reel_reps.ui.pixel.Dest
import com.example.reel_reps.ui.pixel.PixelGridProvider
import com.example.reel_reps.ui.pixel.PixelOverlayHost
import com.example.reel_reps.ui.shell.AppShell
import com.example.reel_reps.ui.shell.SubPage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.rules.ExternalResource

private const val TEST_DB = "page-test.db"

/** The real shell on a database of the test's own, without the library in it. */
abstract class PageTest {
    protected lateinit var container: AppContainer
        private set

    protected open fun newContainer(database: String) = testContainer(database)

    /** Around the other rule, so that the file goes only after the screens that read it. */
    @get:Rule(order = 0)
    val database = object : ExternalResource() {
        override fun before() {
            targetContext().deleteDatabase(TEST_DB)
            container = newContainer(TEST_DB)
        }

        override fun after() {
            targetContext().deleteDatabase(TEST_DB)
        }
    }

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    protected fun show(page: SubPage?, openAt: Dest = Dest.TODAY) {
        val openPage: (suspend (AppContainer) -> Any)? = if (page == null) null else ({ page })
        compose.setContent { PixelGridProvider { PixelOverlayHost { AppShell(container, openAt, openPage) } } }
    }

    protected fun count(matcher: SemanticsMatcher) = compose.onAllNodes(matcher).fetchSemanticsNodes().size

    protected fun waitUntil(condition: () -> Boolean) = compose.waitUntil(20_000, condition)

    protected fun waitFor(matcher: SemanticsMatcher) = waitUntil { count(matcher) > 0 }

    protected fun waitForSign(title: String) = waitFor(isHeading() and hasText(title))

    protected fun button(text: String): SemanticsNodeInteraction =
        compose.onNode((hasText(text) or hasContentDescription(text)) and hasClickAction() and !hasSetTextAction())

    protected fun tap(text: String) {
        button(text).performClick()
    }

    /** The awning's button; the muscle group has the same name. */
    protected fun goBack() {
        compose.onNode(hasText("Back") and hasClickAction() and !isSelectable()).performClick()
    }

    protected fun field(label: String) = compose.onNode(hasSetTextAction() and hasContentDescription(label))

    protected fun scrollTo(matcher: SemanticsMatcher) {
        compose.onNode(hasScrollToNodeAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
            .performScrollToNode(matcher)
    }

    protected fun pressBack() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    /** Until everything asked for so far has been written. */
    protected fun drainWrites() = runBlocking { container.workoutWrites.addAndAwait {} }

    /** Two taps so close together that nothing is drawn between them. */
    protected fun doubleTap(text: String) {
        val click = button(text).fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
        compose.runOnUiThread { repeat(2) { click() } }
    }

    protected fun keyboardIsOpen(): Boolean = compose.activity.keyboardIsOpen()

    /** What a keyboard sends goes to whatever has the focus. */
    protected fun typeOnKeyboard(text: String) {
        InstrumentationRegistry.getInstrumentation().sendStringSync(text)
        compose.waitForIdle()
    }

    protected fun assertMarked(label: String) =
        field(label).assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Error))

    protected fun assertAtLeast48dp(node: SemanticsNodeInteraction) {
        val atLeast = 48 * targetContext().resources.displayMetrics.density
        val bounds = node.fetchSemanticsNode().touchBoundsInRoot
        // Half a pixel, because the area is laid out in whole ones.
        assertTrue("$bounds is smaller than $atLeast", bounds.width >= atLeast - .5f && bounds.height >= atLeast - .5f)
    }
}

/** Whether Android shows its keyboard. Not to be called on the main thread. */
internal fun ComponentActivity.keyboardIsOpen(): Boolean {
    var open = false
    InstrumentationRegistry.getInstrumentation().runOnMainSync {
        open = ViewCompat.getRootWindowInsets(window.decorView)!!.isVisible(WindowInsetsCompat.Type.ime())
    }
    return open
}
