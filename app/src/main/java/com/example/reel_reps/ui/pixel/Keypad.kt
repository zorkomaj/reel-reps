package com.example.reel_reps.ui.pixel

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.ceil

/** The box with the number being typed, for tests. */
const val KEYPAD_VALUE_TAG = "keypad value"

private const val KEY_HEIGHT = 48
private const val KEY_GAP = 14
private const val STEP_KEY_WIDTH = 100
private const val MIN_KEY_REAL_DP = 48f
private val ROWS = listOf("123", "456", "789")
private val KEY_PADDING = 4.dp

/**
 * Number entry for one hand, over the lower part of the window. Done hands over the text only if it
 * is a value of [mode] that [accepts] does not refuse; otherwise the keypad stays and marks it.
 * System back and a tap beside the keypad leave the value as it was.
 */
@Composable
fun Keypad(
    mode: KeypadMode,
    initial: String,
    onDone: (String) -> Unit,
    onDismiss: () -> Unit,
    accepts: (String) -> Boolean = { true },
) = PixelOverlay {
    ClearFocusBehind()
    var entry by remember { mutableStateOf(KeypadEntry(initial)) }
    var refused by remember { mutableStateOf(false) }
    fun change(next: KeypadEntry) {
        entry = next
        refused = false
    }
    OverlayGround("Keypad", onBack = onDismiss, contentAlignment = Alignment.BottomCenter, onTap = onDismiss) {
        Box(Modifier.navigationBarsPadding().padding(bottom = 16.dp)) {
            // A tap between two keys is not one beside the keypad.
            PixelPanel(Modifier.width(380.dp).pointerInput(Unit) { detectTapGestures {} }) {
                Column(Modifier.padding(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 20.dp)) {
                    TypedValue(entry, mode.unit, refused)
                    Keys(
                        mode = mode,
                        entry = entry,
                        onChange = ::change,
                        onDone = {
                            if (mode.parse(entry.text) != null && accepts(entry.text)) onDone(entry.text) else refused = true
                        },
                        modifier = Modifier.padding(top = 16.dp),
                    )
                }
            }
        }
    }
}

/** Like a number box of the set table. The ground is yellow while the next digit replaces the value. */
@Composable
private fun TypedValue(entry: KeypadEntry, unit: String, refused: Boolean) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(56.dp)
            .drawBehind {
                box(if (entry.untouched) Pal.yellow else Pal.white, 0, 0)
                numberFrame(marked = refused)
            }
            .testTag(KEYPAD_VALUE_TAG)
            .semantics(mergeDescendants = true) { if (refused) error("Not a number that can be saved") },
        contentAlignment = Alignment.Center,
    ) {
        PixelText(entry.text, PixelType.style(TypeToken.XL, lineHeight = 48), maxLines = 1)
        PixelText(unit, PixelType.l, Modifier.align(Alignment.CenterEnd).padding(end = 14.dp), maxLines = 1)
    }
}

@Composable
private fun Keys(
    mode: KeypadMode,
    entry: KeypadEntry,
    onChange: (KeypadEntry) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier,
) {
    val real48 = ceil(LocalPixelMetrics.current.unitsForRealDp(MIN_KEY_REAL_DP) / 2) * 2
    val keyHeight = maxOf(KEY_HEIGHT.toFloat(), real48).dp
    val step = if (mode.step % 1.0 == 0.0) "${mode.step.toInt()}" else "${mode.step}"
    val gap = Arrangement.spacedBy(KEY_GAP.dp)
    Row(modifier.fillMaxWidth(), horizontalArrangement = gap) {
        Column(Modifier.weight(1f), verticalArrangement = gap) {
            for (row in ROWS) {
                Row(horizontalArrangement = gap) {
                    for (digit in row) {
                        Key("$digit", keyHeight, Modifier.weight(1f)) { onChange(entry.digit(digit)) }
                    }
                }
            }
            Row(horizontalArrangement = gap) {
                if (mode == KeypadMode.Kg) {
                    Key(",", keyHeight, Modifier.weight(1f)) { onChange(entry.comma()) }
                } else {
                    Spacer(Modifier.weight(1f))
                }
                Key("0", keyHeight, Modifier.weight(1f)) { onChange(entry.digit('0')) }
                ButtonBox(
                    onClick = { onChange(entry.backspace()) },
                    modifier = Modifier.weight(1f).height(keyHeight).semantics { contentDescription = "Delete" },
                    sidePadding = KEY_PADDING,
                ) { color: Color -> PixelSprite(PixelIcons.icon(Icon.back, flat = true, mono = color), scale = 2) }
            }
        }
        Column(Modifier.width(STEP_KEY_WIDTH.dp), verticalArrangement = gap) {
            Key("−$step", keyHeight, Modifier.fillMaxWidth()) { onChange(entry.stepped(mode, up = false)) }
            Key("+$step", keyHeight, Modifier.fillMaxWidth()) { onChange(entry.stepped(mode, up = true)) }
            // As high as the last two rows of digits.
            Key("Done", keyHeight * 2 + KEY_GAP.dp, Modifier.fillMaxWidth(), ButtonVariant.Go, onDone)
        }
    }
}

@Composable
private fun Key(
    text: String,
    height: Dp,
    modifier: Modifier,
    variant: ButtonVariant = ButtonVariant.Default,
    onClick: () -> Unit,
) = PixelButton(text, onClick, modifier.height(height), variant, sidePadding = KEY_PADDING)
