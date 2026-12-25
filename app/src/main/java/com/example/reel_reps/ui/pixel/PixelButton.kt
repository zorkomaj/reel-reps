package com.example.reel_reps.ui.pixel

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** UI spec 2.3. */
enum class ButtonVariant(
    internal val ground: Color,
    internal val highlight: Color,
    internal val underside: Color,
    internal val text: Color,
) {
    Default(Pal.white, Pal.white, Pal.mist, Pal.ink),
    Go(Pal.wine, Pal.pink, Pal.ink, Pal.white),
    Ok(Pal.leaf, Pal.yellow, Pal.green, Pal.ink),
    Sun(Pal.amber, Pal.yellow, Pal.orange, Pal.ink),
}

/** The whole button sits 2 units higher than its box at rest and sinks 4 when pressed. */
private const val REST_SHIFT = -2

/** How far a pressed button moves down from its place at rest. Its bottom edge stays where it is. */
internal const val PRESS_DEPTH = 4

/** On the mist of a disabled button: 5.8:1 for its label, 3.4:1 for the body of a drawing. */
internal val DisabledText = Pal.dusk
internal val DisabledIcon = Pal.slate

/** [sidePadding] may be made smaller where a long label must fit a button of fixed width. */
@Composable
fun PixelButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: ButtonVariant = ButtonVariant.Default,
    enabled: Boolean = true,
    sidePadding: Dp = 14.dp,
) = ButtonBox(onClick, modifier.defaultMinSize(minHeight = 48.dp), variant, enabled, REST_SHIFT, sidePadding) {
    PixelText(text, style = PixelType.m.copy(color = it, textAlign = TextAlign.Center))
}

/** The 36 unit high button in the awning: Finish, Back. A touch may miss it by a little. */
@Composable
fun PixelHeaderButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: ButtonVariant = ButtonVariant.Ok,
    enabled: Boolean = true,
) = ButtonBox(onClick, modifier.height(36.dp), variant, enabled, restShift = 0, sidePadding = 10.dp) {
    PixelText(text, style = PixelType.s.copy(color = it), maxLines = 1)
}

/** A button around any [content], which is given the colour to draw itself in. */
@Composable
internal fun ButtonBox(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: ButtonVariant = ButtonVariant.Default,
    enabled: Boolean = true,
    restShift: Int = REST_SHIFT,
    sidePadding: Dp = 14.dp,
    content: @Composable (Color) -> Unit,
) {
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    // In touch mode a tap does not focus the button, so this is only ever true with a keyboard.
    val focused by interactions.collectIsFocusedAsState()
    val sunk = pressed && enabled
    val shift = if (sunk) restShift + PRESS_DEPTH else restShift
    Box(
        modifier
            .clickable(interactions, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .buttonFace(
                ground = if (enabled) variant.ground else Pal.mist,
                highlight = if (enabled) variant.highlight else Pal.mist,
                underside = if (enabled) variant.underside else Pal.steel,
                sunk = sunk,
                shift = shift,
                focused = focused,
            )
            .offset(y = shift.dp)
            .padding(horizontal = sidePadding),
        contentAlignment = Alignment.Center,
    ) {
        content(if (enabled) variant.text else DisabledText)
    }
}

/** UI spec 2.3: the drawing of a button, moved down by [shift] units. */
internal fun Modifier.buttonFace(
    ground: Color,
    highlight: Color,
    underside: Color,
    sunk: Boolean,
    shift: Int,
    focused: Boolean,
): Modifier = drawBehind {
    translate(top = shift.dp.toPx()) {
        if (sunk) {
            notchedOutline(Pal.ink, 4)
            face(ground, highlight)
        } else {
            raised(ground, highlight, underside)
        }
        if (focused) focusOutline()
    }
}

private fun DrawScope.raised(ground: Color, highlight: Color, underside: Color) {
    box(Pal.ink, 0, 8)
    box(Pal.ink, 4, 4)
    box(Pal.ink, -4, 4)
    box(underside, 0, 4)
    box(Pal.ink, 4, 0)
    box(Pal.ink, -4, 0)
    box(Pal.ink, 0, -4)
    face(ground, highlight)
}

private fun DrawScope.face(ground: Color, highlight: Color) {
    box(ground, 0, 0)
    drawRect(highlight, size = Size(size.width, 4.dp.toPx()))
}

/** 4 units wide, 4 away from the box, with full corners. */
internal fun DrawScope.focusOutline() {
    val w = 4.dp.toPx()
    val out = 8.dp.toPx()
    val across = Size(size.width + 2 * out, w)
    val down = Size(w, size.height + 2 * out)
    drawRect(Pal.navy, Offset(-out, -out), across)
    drawRect(Pal.navy, Offset(-out, size.height + out - w), across)
    drawRect(Pal.navy, Offset(-out, -out), down)
    drawRect(Pal.navy, Offset(size.width + out - w, -out), down)
}
