package com.example.reel_reps.ui.pixel

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp

/**
 * UI spec 2.2: the striped roof across the whole window, 68 units high, with the screen's name on a
 * sign and room for one 36 unit high item at the right. The sign's two hooks are not drawn: they
 * fall on the ink status area, in ink.
 */
@Composable
fun Awning(title: String, stripe: AwningStripe, trailing: @Composable () -> Unit = {}) {
    val metrics = LocalPixelMetrics.current
    val columnsLeft = columnsToCover(metrics.columnLeftPx, metrics.artPx)
    val columnsRight = columnsToCover(
        metrics.windowWidthPx - metrics.columnLeftPx - PixelGrid.COLUMN_ART * metrics.artPx,
        metrics.artPx,
    )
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
                    .height(36.dp)
                    .plate()
                    .padding(start = 10.dp, end = 12.dp),
            ) {
                PixelText(title, PixelType.sign, Modifier.semantics { heading() }, maxLines = 1)
            }
            Box(Modifier.align(Alignment.TopEnd).padding(top = 4.dp, end = 14.dp)) { trailing() }
        }
    }
}

private fun columnsToCover(px: Int, artPx: Int): Int = (px + artPx - 1) / artPx
