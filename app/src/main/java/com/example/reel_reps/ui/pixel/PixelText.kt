package com.example.reel_reps.ui.pixel

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.constrainHeight

/**
 * Text in one of the [PixelType] styles, exactly as high as its line height says, with the baseline
 * of UI spec 1.5. Compose on its own adds the space back that a line height smaller than the font
 * takes away, which would push the awning's sign 2 units down. See [jerseyText] for characters that
 * the fonts lack.
 */
@Composable
fun PixelText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
) {
    val metrics = LocalPixelMetrics.current
    BasicText(
        text = remember(text) { jerseyText(text) },
        modifier = modifier.layout { measurable, constraints ->
            val line = measurable.measure(constraints.copy(minHeight = 0))
            val lineHeight = style.lineHeight.value
            val baseline = metrics.snappedPx(PixelType.baselineUnits(style))
            val height = metrics.snappedPx(lineHeight) + line[LastBaseline] - line[FirstBaseline]
            layout(line.width, constraints.constrainHeight(height)) {
                line.place(0, baseline - line[FirstBaseline])
            }
        },
        style = style,
        overflow = overflow,
        maxLines = maxLines,
    )
}
