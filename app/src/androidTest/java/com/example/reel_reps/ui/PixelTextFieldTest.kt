package com.example.reel_reps.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelGridProvider
import com.example.reel_reps.ui.pixel.PixelTextField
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
    fun aLineBreakBecomesASpace() {
        val state = TextFieldState()
        show(state, max = 20)
        field.performTextInput("Seat 4\nPin 7")
        compose.runOnIdle { assertEquals("Seat 4 Pin 7", state.text.toString()) }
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
