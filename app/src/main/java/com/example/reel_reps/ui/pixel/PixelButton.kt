package com.example.reel_reps.ui.pixel

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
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
private const val PRESSED_SHIFT = 2

@Composable
fun PixelButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: ButtonVariant = ButtonVariant.Default,
    enabled: Boolean = true,
) {
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    // In touch mode a tap does not focus the button, so this is only ever true with a keyboard.
    val focused by interactions.collectIsFocusedAsState()
    val shift = if (pressed && enabled) PRESSED_SHIFT else REST_SHIFT
    Box(
        modifier
            .clickable(interactions, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .defaultMinSize(minHeight = 48.dp)
            .drawBehind {
                translate(top = shift.dp.toPx()) {
                    if (!enabled) {
                        raised(Pal.mist, Pal.mist, Pal.steel)
                    } else if (pressed) {
                        notchedOutline(Pal.ink, 4)
                        face(variant.ground, variant.highlight)
                    } else {
                        raised(variant.ground, variant.highlight, variant.underside)
                    }
                    if (focused) focusOutline()
                }
            }
            .offset(y = shift.dp)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        val color = if (enabled) variant.text else Pal.slate
        PixelText(text, style = PixelType.m.copy(color = color, textAlign = TextAlign.Center))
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
private fun DrawScope.focusOutline() {
    val w = 4.dp.toPx()
    val out = 8.dp.toPx()
    val across = Size(size.width + 2 * out, w)
    val down = Size(w, size.height + 2 * out)
    drawRect(Pal.navy, Offset(-out, -out), across)
    drawRect(Pal.navy, Offset(-out, size.height + out - w), across)
    drawRect(Pal.navy, Offset(-out, -out), down)
    drawRect(Pal.navy, Offset(size.width + out - w, -out), down)
}
