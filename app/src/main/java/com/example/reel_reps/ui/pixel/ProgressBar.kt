package com.example.reel_reps.ui.pixel

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * UI spec 2.5: 10 units of [color] and 2 of ink, over and over, cut off at [progress], 0 to 1. The
 * width is the caller's. It says nothing to a screen reader: the number beside it does.
 */
@Composable
fun ProgressBar(progress: Float, modifier: Modifier = Modifier, color: Color = Pal.leaf) {
    val metrics = LocalPixelMetrics.current
    Spacer(
        modifier.height(12.dp).drawBehind {
            notchedOutline(Pal.ink, 2)
            drawRect(Pal.sand)
            val end = metrics.fillEndPx(size.width, progress)
            drawRect(color, size = Size(end, size.height))
            var line = 10.dp.toPx()
            while (line < end) {
                drawRect(Pal.ink, Offset(line, 0f), Size(minOf(2.dp.toPx(), end - line), size.height))
                line += 12.dp.toPx()
            }
        },
    )
}

/** Where the fill of a bar [widthPx] wide ends: on a whole unit, as in the mockup's browser. */
internal fun PixelMetrics.fillEndPx(widthPx: Float, progress: Float): Float {
    if (progress >= 1f) return widthPx
    return snappedPx(widthPx / unitPx * progress.coerceAtLeast(0f)).toFloat().coerceAtMost(widthPx)
}
