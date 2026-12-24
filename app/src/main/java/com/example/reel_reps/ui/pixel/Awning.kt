package com.example.reel_reps.ui.pixel

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp

/** Leaves room for a button like Finish at the right, whatever the owner calls a routine. */
const val SIGN_MAX_WIDTH = 300
private const val SIGN_PADDING = 22

/**
 * UI spec 2.2: the striped roof across the whole window, 68 units high, with the screen's name on a
 * sign and room for one 36 unit high item at the right. The sign's two hooks are not drawn: they
 * fall on the ink status area, in ink. A title too long for [signMaxWidth] units is set smaller.
 */
@Composable
fun Awning(
    title: String,
    stripe: AwningStripe,
    signMaxWidth: Int = SIGN_MAX_WIDTH,
    trailing: @Composable () -> Unit = {},
) {
    val metrics = LocalPixelMetrics.current
    val columnsLeft = metrics.artColumnsLeft
    val columnsRight = metrics.artColumnsRight
    val image = remember(stripe, columnsLeft, columnsRight) {
        AwningArt.awning(stripe, columnsLeft, columnsRight).keptImage()
    }
    val topLeft = IntOffset(metrics.columnLeftPx - columnsLeft * metrics.artPx, 0)
    Box(
        Modifier
            .fillMaxWidth()
            .height(68.dp)
            .drawBehind { drawPixels(image, topLeft, metrics.artPx) },
    ) {
        Box(Modifier.artColumn()) {
            Box(
                Modifier
                    .padding(start = 14.dp, top = 4.dp)
                    .widthIn(max = signMaxWidth.dp)
                    .height(36.dp)
                    .plate()
                    .padding(start = 10.dp, end = 12.dp),
            ) {
                PixelText(title, signStyle(title, signMaxWidth - SIGN_PADDING), Modifier.semantics { heading() }, maxLines = 1)
            }
            Box(Modifier.align(Alignment.TopEnd).padding(top = 4.dp, end = 14.dp)) { trailing() }
        }
    }
}

/** The largest of the sizes in which [title] fits, or else the smallest. */
@Composable
private fun signStyle(title: String, maxWidth: Int): TextStyle {
    val measurer = rememberTextMeasurer()
    val maxPx = with(LocalDensity.current) { maxWidth.dp.roundToPx() }
    val styles = listOf(PixelType.sign, PixelType.style(TypeToken.M, 36), PixelType.style(TypeToken.S, 36))
    return styles.firstOrNull { measurer.measure(title, it, softWrap = false, maxLines = 1).size.width <= maxPx }
        ?: styles.last()
}
