package com.example.reel_reps.ui.pixel

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/** A box of the element's own size, moved by [dx] and [dy] units: the CSS box shadow without blur. */
internal fun DrawScope.box(color: Color, dx: Int, dy: Int) =
    drawRect(color, topLeft = Offset(dx.dp.toPx(), dy.dp.toPx()), size = size)

/** The four strips of a notched outline, lying outside the box. The corners stay empty. */
internal fun DrawScope.notchedOutline(color: Color, width: Int) {
    val w = width.dp.toPx()
    drawRect(color, Offset(0f, -w), Size(size.width, w))
    drawRect(color, Offset(0f, size.height), Size(size.width, w))
    drawRect(color, Offset(-w, 0f), Size(w, size.height))
    drawRect(color, Offset(size.width, 0f), Size(w, size.height))
}

/** A frame lying inside the box, with full corners. */
internal fun DrawScope.insetFrame(color: Color, width: Int) {
    val w = width.dp.toPx()
    drawRect(color, Offset.Zero, Size(size.width, w))
    drawRect(color, Offset(0f, size.height - w), Size(size.width, w))
    drawRect(color, Offset.Zero, Size(w, size.height))
    drawRect(color, Offset(size.width - w, 0f), Size(w, size.height))
}

/** UI spec 2.8: the frame of a number box, all red if its value is [marked] as not usable. */
internal fun DrawScope.numberFrame(marked: Boolean) {
    if (marked) return insetFrame(Pal.red, 4)
    insetFrame(Pal.ink, 2)
    drawRect(Pal.tan, size = Size(size.width, 4.dp.toPx()))
}

/** A number box as wide as the outlines of the plates and buttons above and below it. */
internal fun DrawScope.fieldFrame(ground: Color, marked: Boolean) = inset(-4.dp.toPx(), 0f) {
    drawRect(ground)
    numberFrame(marked)
}

/** UI spec 2.1. Outline and shadow lie outside the box: 4 units around it, 8 below. */
fun Modifier.plate(): Modifier = drawBehind { drawPlate() }

private fun DrawScope.drawPlate() {
    box(Pal.wood, 4, 4)
    box(Pal.wood, -4, 4)
    box(Pal.wood, 0, 8)
    box(Pal.ink, 4, 0)
    box(Pal.ink, -4, 0)
    box(Pal.ink, 0, 4)
    box(Pal.ink, 0, -4)
    box(Pal.white, 0, 0)
}

/** The white plate everything sits on. Padding is the content's own business. */
@Composable
fun PixelPanel(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier.plate()) { content() }
}

/** A plate that is one button. Pressed, it goes down onto its shadow, like the buttons of UI spec 2.3. */
@Composable
fun PixelPanelButton(
    onClick: () -> Unit,
    onClickLabel: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val focused by interactions.collectIsFocusedAsState()
    val shift = if (pressed) PRESS_DEPTH else 0
    Box(
        modifier
            .clickable(interactions, indication = null, onClickLabel = onClickLabel, role = Role.Button, onClick = onClick)
            .drawBehind {
                translate(top = shift.dp.toPx()) {
                    if (pressed) {
                        notchedOutline(Pal.ink, 4)
                        box(Pal.white, 0, 0)
                    } else {
                        drawPlate()
                    }
                    if (focused) focusOutline()
                }
            }
            .offset(y = shift.dp),
    ) { content() }
}
