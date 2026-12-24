package com.example.reel_reps.ui.pixel

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer

/**
 * One line of text in the first of [options] that fits the width, or else in the last. The type
 * sizes only come in whole pixels, so on some screens the text is wider than in the mockup.
 */
@Composable
fun FittingText(
    options: List<Pair<String, TextStyle>>,
    modifier: Modifier = Modifier,
    contentAlignment: Alignment = Alignment.CenterStart,
) {
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier, contentAlignment) {
        val (text, style) = options.firstOrNull { (text, style) ->
            measurer.measure(text, style, softWrap = false, maxLines = 1).size.width <= constraints.maxWidth
        } ?: options.last()
        PixelText(text, style, maxLines = 1)
    }
}
