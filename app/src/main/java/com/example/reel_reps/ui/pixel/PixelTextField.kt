package com.example.reel_reps.ui.pixel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.contextmenu.provider.LocalTextContextMenuDropdownProvider
import androidx.compose.foundation.text.contextmenu.provider.LocalTextContextMenuToolbarProvider
import androidx.compose.foundation.text.contextmenu.provider.TextContextMenuDataProvider
import androidx.compose.foundation.text.contextmenu.provider.TextContextMenuProvider
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.delete
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import kotlin.math.ceil

/** What is drawn, in units. The touch area is higher where that is less than 48 real dp. */
private const val FIELD_HEIGHT = 48f

/** Opaque, so that every pixel stays one of the palette's. Ink on amber reads at more than 7:1. */
private val SelectionColors = TextSelectionColors(handleColor = Pal.wine, backgroundColor = Pal.amber)

/**
 * One line of typed text in the frame of a number box. [label] is what a screen reader calls it. The
 * keyboard's action button closes the keyboard, after [onImeAction]. [problem] marks the box in red.
 */
@Composable
fun PixelTextField(
    state: TextFieldState,
    label: String,
    maxLength: Int,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    problem: String? = null,
    icon: Icon? = null,
    imeAction: ImeAction = ImeAction.Done,
    onImeAction: () -> Unit = {},
) {
    val focus = LocalFocusManager.current
    val missing = LocalPixelMetrics.current.unitsForRealDp(MIN_TOUCH_REAL_DP) - FIELD_HEIGHT
    // Whole art pixels above and below, so that nothing leaves the grid.
    val touchHeight = (FIELD_HEIGHT + 4 * ceil(missing.coerceAtLeast(0f) / 4)).dp
    WithoutSystemLook {
        BasicTextField(
            state = state,
            modifier = modifier
                .fillMaxWidth()
                .height(touchHeight)
                .semantics {
                    contentDescription = label
                    if (problem != null) error(problem)
                },
            inputTransformation = remember(maxLength) { OneShortLine(maxLength) },
            textStyle = PixelType.s,
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = imeAction),
            onKeyboardAction = {
                focus.clearFocus()
                onImeAction()
            },
            lineLimits = TextFieldLineLimits.SingleLine,
            cursorBrush = SolidColor(Pal.ink),
            decorator = { field ->
                Box(contentAlignment = Alignment.Center) {
                    Row(
                        Modifier
                            .height(FIELD_HEIGHT.dp)
                            .drawBehind { fieldFrame(Pal.white, marked = problem != null) }
                            .padding(start = 6.dp, top = 4.dp, end = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (icon != null) PixelSprite(PixelIcons.icon(icon, flat = true, mono = Pal.brown), scale = 2)
                        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (state.text.isEmpty()) {
                                PixelText(placeholder, PixelType.s.copy(color = Pal.brown), maxLines = 1)
                            }
                            field()
                        }
                    }
                }
            },
        )
    }
}

/**
 * Keeps the text to one line of characters the fonts have, and to [max] of them. A stored text that
 * is longer already can only get shorter.
 */
private class OneShortLine(private val max: Int) : InputTransformation {
    override fun TextFieldBuffer.transformInput() {
        for (i in length - 1 downTo 0) {
            val char = charAt(i)
            when {
                char == '\n' && i > 0 && charAt(i - 1) == '\r' -> delete(i, i + 1)
                char.isWhitespace() -> if (char != ' ') replace(i, i + 1, " ")
                !jerseyCanDraw(char) -> delete(i, i + 1)
            }
        }
        val tooMany = length - maxOf(max, originalText.length)
        if (tooMany <= 0) return
        // What was typed or pasted lies between the parts that are still as they were. Its end goes.
        val now = asCharSequence()
        val before = now.commonPrefixWith(originalText).length
        val after = now.commonSuffixWith(originalText).length.coerceAtMost(originalText.length - before)
        delete(length - after - tooMany, length - after)
    }
}

/**
 * Palette colours for selected text, and no system popup with copy and paste, which could not be
 * drawn in the app's look. Compose shows it through the two menu providers, and through
 * [LocalTextToolbar] where its new context menu is switched off.
 */
@Composable
private fun WithoutSystemLook(content: @Composable () -> Unit) = CompositionLocalProvider(
    LocalTextSelectionColors provides SelectionColors,
    LocalTextToolbar provides NoToolbar,
    LocalTextContextMenuToolbarProvider provides NoMenu,
    LocalTextContextMenuDropdownProvider provides NoMenu,
    content = content,
)

private object NoMenu : TextContextMenuProvider {
    override suspend fun showTextContextMenu(dataProvider: TextContextMenuDataProvider) = Unit
}

private object NoToolbar : TextToolbar {
    override val status = TextToolbarStatus.Hidden

    override fun hide() = Unit

    override fun showMenu(
        rect: Rect,
        onCopyRequested: (() -> Unit)?,
        onPasteRequested: (() -> Unit)?,
        onCutRequested: (() -> Unit)?,
        onSelectAllRequested: (() -> Unit)?,
    ) = Unit
}
