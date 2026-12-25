package com.example.reel_reps.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.reel_reps.ui.pixel.LocalPixelMetrics
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelGridProvider
import com.example.reel_reps.ui.pixel.PixelPanel
import com.example.reel_reps.ui.pixel.PixelTextField
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class PixelTextFieldTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val field get() = compose.onNode(hasSetTextAction())

    private var done = 0

    private fun show(state: TextFieldState, max: Int) = compose.setContent {
        PixelGridProvider {
            Box(Modifier.padding(60.dp)) { PixelTextField(state, "Name", max, onImeAction = { done++ }) }
        }
    }

    @Test
    fun anOverLongTextCanOnlyGetShorter() {
        val state = TextFieldState("abcdefgh")
        show(state, max = 5)
        field.performTextInput("i")
        compose.runOnIdle { assertEquals("abcdefgh", state.text.toString()) }
        field.performTextReplacement("abcdefg")
        compose.runOnIdle { assertEquals("abcdefg", state.text.toString()) }
        field.performTextReplacement("abc")
        field.performTextInput("de")
        field.performTextInput("f")
        compose.runOnIdle { assertEquals("abcde", state.text.toString()) }
    }

    @Test
    fun lineBreaksAndTabsBecomeSpaces() {
        val state = TextFieldState()
        show(state, max = 30)
        field.performTextInput("Seat 4\nPin 7\r\nGrip\t2\rLow\u00a0bar")
        compose.runOnIdle { assertEquals("Seat 4 Pin 7 Grip 2 Low bar", state.text.toString()) }
    }

    @Test
    fun whatTheFontCannotDrawIsLeftOut() {
        val state = TextFieldState()
        show(state, max = 20)
        field.performTextInput("Leg \uD83D\uDC1Fday \u2764\uFE0F\u65E5!\u200B")
        compose.runOnIdle { assertEquals("Leg day !", state.text.toString()) }
        field.performTextInput(" \u00C9t\u00E9")
        compose.runOnIdle { assertEquals("Leg day ! \u00C9t\u00E9", state.text.toString()) }
    }

    @Test
    fun anOverLongPasteIsCutAtTheLimit() {
        val state = TextFieldState("Push day")
        show(state, max = 12)
        // In the middle: what was there before stays whole.
        field.performTextInputSelection(TextRange(4))
        field.performTextInput(" and pull")
        compose.runOnIdle { assertEquals("Push and day", state.text.toString()) }
        field.performTextReplacement("Shoulders and arms")
        compose.runOnIdle { assertEquals("Shoulders an", state.text.toString()) }
    }

    /** As on the owner's phone, where 48 units are fewer than 48 real dp. */
    @Test
    fun aFingerHas48RealDpToHit() {
        var height = 0f
        var artPx = 1
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(2.75f)) {
                PixelGridProvider {
                    height = with(LocalDensity.current) { 48.dp.toPx() }
                    artPx = LocalPixelMetrics.current.artPx
                    Box(Modifier.padding(60.dp)) { PixelTextField(TextFieldState(), "Name", 20) }
                }
            }
        }
        val node = field.fetchSemanticsNode()
        assertTrue("this window does not show the difference", height < 48 * 2.75f)
        assertTrue("${node.size}", node.size.height >= 48 * 2.75f - .5f)
        assertEquals("off the pixel grid", 0, (node.size.height - height.roundToInt()) % (2 * artPx))
    }

    /** The frame ends where the outlines of the plates and buttons around it do. */
    @Test
    fun theFrameIsAsWideAsAPlate() {
        compose.setContent {
            PixelGridProvider {
                Column(Modifier.testTag("around").background(Pal.sand).padding(20.dp)) {
                    PixelTextField(TextFieldState(), "Name", 20)
                    PixelPanel(Modifier.padding(top = 20.dp).fillMaxWidth().height(48.dp)) {}
                }
            }
        }
        val image = compose.onNodeWithTag("around").captureToImage().toPixelMap()
        fun inkAt(y: Int) = (0 until image.width).filter { image[it, y] == Pal.ink }.let { it.first() to it.last() }
        assertEquals(inkAt(image.height * 3 / 4), inkAt(image.height / 4))
    }

    @Test
    fun theKeyboardsButtonIsHeard() {
        show(TextFieldState("Push"), max = 20)
        field.performClick()
        field.performImeAction()
        compose.runOnIdle { assertEquals(1, done) }
    }

    /** Selected text lies on the kit's amber, and Android's menu with Copy and Paste stays away. */
    @Test
    fun aSelectionHasNoSystemLook() {
        val state = TextFieldState("Pushday")
        show(state, max = 20)
        field.performTouchInput { longClick(centerLeft.copy(x = 60f)) }
        compose.waitForIdle()
        compose.runOnIdle { assertFalse("nothing selected", state.selection.collapsed) }
        val image = field.captureToImage().toPixelMap()
        val colours = buildSet {
            for (y in 0 until image.height) for (x in 0 until image.width) add(image[x, y].toArgb())
        }
        assertTrue("no amber behind the selection", Pal.amber.toArgb() in colours)
        assertFalse("system popup", popupIsOpen())
    }

    /** The floating toolbar is a window of its own beside the activity's. */
    private fun popupIsOpen(): Boolean {
        val instrumentation = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
        instrumentation.uiAutomation.serviceInfo = instrumentation.uiAutomation.serviceInfo.apply {
            flags = flags or android.accessibilityservice.AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
        }
        val copy = instrumentation.targetContext.getString(android.R.string.copy)
        return instrumentation.uiAutomation.windows.any {
            it.root?.findAccessibilityNodeInfosByText(copy)?.isNotEmpty() == true
        }
    }
}
