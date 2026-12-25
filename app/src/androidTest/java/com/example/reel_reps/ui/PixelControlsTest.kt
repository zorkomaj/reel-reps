package com.example.reel_reps.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.example.reel_reps.ui.pixel.LocalPixelMetrics
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelButton
import com.example.reel_reps.ui.pixel.PixelDialog
import com.example.reel_reps.ui.pixel.PixelGridProvider
import com.example.reel_reps.ui.pixel.PixelMenu
import com.example.reel_reps.ui.pixel.PixelOverlayHost
import com.example.reel_reps.ui.pixel.PixelPanel
import com.example.reel_reps.ui.pixel.PixelText
import com.example.reel_reps.ui.pixel.PixelTextField
import com.example.reel_reps.ui.pixel.PixelType
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class PixelControlsTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var behind by mutableIntStateOf(0)
    private var confirmed by mutableIntStateOf(0)
    private var dismissed by mutableIntStateOf(0)
    private var open by mutableStateOf(false)

    /** A button in the window's top left corner, and a dialog that can open over it. */
    private fun showDialogOverButton() {
        compose.setContent {
            PixelGridProvider {
                PixelOverlayHost {
                    Box(Modifier.fillMaxSize(), Alignment.TopStart) {
                        PixelButton("Behind", onClick = { behind++ })
                        if (open) {
                            PixelDialog(
                                title = "Discard workout?",
                                message = "Every ticked set is lost.",
                                confirmText = "Discard",
                                onConfirm = { confirmed++ },
                                dismissText = "Keep",
                                onDismiss = { dismissed++ },
                            )
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    private fun touchTopLeft() =
        compose.onNode(isRoot()).performTouchInput { click(Offset(60f, 60f)) }

    @Test
    fun touchesDoNotPassThroughADialog() {
        showDialogOverButton()
        touchTopLeft()
        compose.runOnIdle { assertEquals(1, behind) }
        open = true
        compose.waitForIdle()
        touchTopLeft()
        compose.runOnIdle {
            assertEquals(1, behind)
            assertEquals(0, dismissed)
            assertEquals(0, confirmed)
        }
    }

    @Test
    fun dialogButtonsAndBackAnswer() {
        open = true
        showDialogOverButton()
        compose.onNodeWithText("Discard").performClick()
        compose.runOnIdle { assertEquals(1 to 0, confirmed to dismissed) }
        compose.onNodeWithText("Keep").performClick()
        compose.runOnIdle { assertEquals(1 to 1, confirmed to dismissed) }
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.runOnIdle { assertEquals(1 to 2, confirmed to dismissed) }
    }

    /** So that the second tap of a double tap cannot answer a question that has just come up. */
    @Test
    fun aQuestionTakesNoTapInItsFirstMoments() {
        open = true
        showDialogOverButton()
        val spots = listOf("Discard", "Keep").map { compose.onNodeWithText(it).fetchSemanticsNode().boundsInRoot.center }
        open = false
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        open = true
        repeat(3) { compose.mainClock.advanceTimeByFrame() }
        for (spot in spots) tap(spot)
        compose.mainClock.advanceTimeBy(200)
        for (spot in spots) tap(spot)
        // A finger that is still down when the time is over does not count either.
        compose.onNode(isRoot()).performTouchInput { down(spots[0]) }
        compose.mainClock.advanceTimeBy(200)
        compose.onNode(isRoot()).performTouchInput { up() }
        compose.mainClock.advanceTimeByFrame()
        assertEquals(Triple(0, 0, 0), Triple(confirmed, dismissed, behind))
        for (spot in spots) tap(spot)
        assertEquals(Triple(1, 1, 0), Triple(confirmed, dismissed, behind))
    }

    private fun tap(spot: Offset) {
        compose.onNode(isRoot()).performTouchInput { click(spot) }
        compose.mainClock.advanceTimeByFrame()
    }

    @Test
    fun closingADialogGivesTheScreenBack() {
        open = true
        showDialogOverButton()
        open = false
        compose.onNodeWithText("Discard").assertDoesNotExist()
        touchTopLeft()
        compose.runOnIdle { assertEquals(1, behind) }
    }

    /** So that the second tap of a double tap on an answer cannot reach the screen behind it. */
    @Test
    fun theScreenTakesNoTapJustAfterADialogHasClosed() {
        open = true
        showDialogOverButton()
        compose.mainClock.autoAdvance = false
        open = false
        repeat(3) { compose.mainClock.advanceTimeByFrame() }
        compose.onNodeWithText("Discard").assertDoesNotExist()
        val spot = Offset(60f, 60f)
        tap(spot)
        compose.mainClock.advanceTimeBy(200)
        tap(spot)
        // A finger that is still down when the time is over does not count either.
        compose.onNode(isRoot()).performTouchInput { down(spot) }
        compose.mainClock.advanceTimeBy(200)
        compose.onNode(isRoot()).performTouchInput { up() }
        compose.mainClock.advanceTimeByFrame()
        assertEquals(0, behind)
        tap(spot)
        assertEquals(1, behind)
    }

    @Test
    fun aQuestionHidesTheKeyboard() = hidesTheKeyboard {
        PixelDialog("Discard workout?", "Every ticked set is lost.", "Discard", {}, "Keep", {})
    }

    @Test
    fun aMenuHidesTheKeyboard() = hidesTheKeyboard { PixelMenu("Push day", listOf("Rename" to {}), "Cancel", {}) }

    private fun hidesTheKeyboard(overlay: @Composable () -> Unit) {
        compose.setContent {
            PixelGridProvider {
                PixelOverlayHost {
                    Box(Modifier.padding(60.dp)) { PixelTextField(TextFieldState(), "Search exercises", 20) }
                    if (open) overlay()
                }
            }
        }
        compose.onNode(hasSetTextAction()).performClick().assertIsFocused()
        compose.waitUntil(20_000) { compose.activity.keyboardIsOpen() }
        open = true
        compose.waitUntil(10_000) { !compose.activity.keyboardIsOpen() }
        open = false
        compose.onNode(hasSetTextAction()).assertIsNotFocused()
    }

    @Test
    fun disabledButtonDoesNothing() {
        var clicks = 0
        var enabled by mutableStateOf(false)
        compose.setContent {
            PixelGridProvider { PixelButton("Save", onClick = { clicks++ }, enabled = enabled) }
        }
        compose.onNodeWithText("Save").assertIsNotEnabled().performClick()
        compose.runOnIdle { assertEquals(0, clicks) }
        enabled = true
        compose.onNodeWithText("Save").assertIsEnabled().performClick()
        compose.runOnIdle { assertEquals(1, clicks) }
    }

    /** The outline and shadow of UI spec 2.1, on every side, with the corners left empty. */
    @Test
    fun plateHasItsOutlineAndShadow() {
        var art = 0
        compose.setContent {
            PixelGridProvider {
                art = LocalPixelMetrics.current.artPx
                Box(Modifier.testTag("around").background(Pal.sand).padding(20.dp)) {
                    PixelPanel(Modifier.size(40.dp)) {}
                }
            }
        }
        val pixels = compose.onNodeWithTag("around").captureToImage().toPixelMap()
        // In art pixels: the plate covers 10 to 29.
        fun assertColor(expected: Color, x: Int, y: Int) =
            assertEquals("$x, $y", expected, pixels[x * art + art / 2, y * art + art / 2])
        assertColor(Pal.white, 10, 10)
        assertColor(Pal.white, 29, 29)
        for (side in listOf(8, 9, 30, 31)) {
            assertColor(Pal.ink, side, 20)
            assertColor(Pal.ink, 20, side)
        }
        assertColor(Pal.sand, 9, 9)
        assertColor(Pal.sand, 30, 9)
        assertColor(Pal.wood, 9, 30)
        assertColor(Pal.wood, 30, 30)
        assertColor(Pal.wood, 20, 33)
        assertColor(Pal.sand, 20, 34)
    }

    @Test
    fun textIsAsHighAsItsLines() {
        var unit = 0f
        compose.setContent {
            PixelGridProvider {
                unit = LocalPixelMetrics.current.unitPx
                Column {
                    Box(Modifier.testTag("one line")) { PixelText("Sign", PixelType.sign) }
                    Box(Modifier.testTag("two lines")) { PixelText("One\nTwo", PixelType.s) }
                }
            }
        }
        fun height(tag: String) = compose.onNodeWithTag(tag).fetchSemanticsNode().size.height
        assertEquals((36 * unit).roundToInt(), height("one line"))
        assertEquals((40 * unit).roundToInt(), height("two lines"))
    }
}
