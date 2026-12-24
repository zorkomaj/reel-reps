package com.example.reel_reps.ui.workout

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.reel_reps.ui.pixel.LocalPixelMetrics
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelText
import com.example.reel_reps.ui.pixel.PixelType
import com.example.reel_reps.ui.pixel.TypeToken
import com.example.reel_reps.ui.pixel.artColumn
import com.example.reel_reps.ui.pixel.box
import com.example.reel_reps.ui.pixel.drawPixels
import com.example.reel_reps.ui.pixel.toImageBitmap

/** The width of a digit's box in the fonts' ems: UI spec 1.5. */
private const val DIGIT_EM = 0.43f

/** The sea across the window, with a clock over it. Its first 20 units lie under the awning. */
@Composable
fun PierScene(clockLabel: String, clockText: String) {
    val metrics = LocalPixelMetrics.current
    // Not kept for the life of the process like the kit's sprites: this drawing will change.
    val image = remember(metrics) {
        PierArt.idle(PierArt.STILL_SECONDS, metrics.artColumnsLeft, metrics.artColumnsRight).toImageBitmap()
    }
    val topLeft = IntOffset(metrics.columnLeftPx - metrics.artColumnsLeft * metrics.artPx, 0)
    Box(
        Modifier
            .fillMaxWidth()
            .height((PierArt.HEIGHT * 2).dp)
            .drawBehind { drawPixels(image, topLeft, metrics.artPx) },
    ) {
        Box(Modifier.artColumn()) {
            Clock(clockLabel, clockText, Modifier.padding(start = 16.dp, top = 32.dp))
        }
    }
}

/** UI spec 2.20. The two frames lie outside the box, 8 units in all. */
@Composable
private fun Clock(label: String, text: String, modifier: Modifier) = Column(
    modifier
        .semantics(mergeDescendants = true) {}
        .drawBehind {
            for (dx in listOf(-4, 4)) for (dy in listOf(-4, 4)) box(Pal.ink, dx, dy)
            box(Pal.ink, 8, 0)
            box(Pal.ink, -8, 0)
            box(Pal.ink, 0, 8)
            box(Pal.ink, 0, -8)
            box(Pal.white, 4, 0)
            box(Pal.white, -4, 0)
            box(Pal.white, 0, 4)
            box(Pal.white, 0, -4)
            box(Pal.ink, 0, 0)
        }
        .padding(start = 10.dp, top = 6.dp, end = 10.dp, bottom = 8.dp),
) {
    PixelText(label, PixelType.style(TypeToken.S, lineHeight = 18).copy(color = Pal.white), maxLines = 1)
    TabularText(
        text,
        PixelType.style(TypeToken.XL, lineHeight = 36).copy(color = Pal.yellow),
        Modifier.padding(top = 2.dp),
    )
}

/** Every digit in a box of its own, so that the text does not move when one changes. */
@Composable
private fun TabularText(text: String, style: TextStyle, modifier: Modifier) = Row(
    modifier.clearAndSetSemantics { this.text = AnnotatedString(text) },
) {
    for (char in text) {
        if (char.isDigit()) {
            Box(Modifier.width((DIGIT_EM * style.fontSize.value).dp), Alignment.TopCenter) {
                PixelText("$char", style, maxLines = 1)
            }
        } else {
            PixelText("$char", style, maxLines = 1)
        }
    }
}
