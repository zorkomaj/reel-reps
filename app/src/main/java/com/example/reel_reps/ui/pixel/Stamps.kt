package com.example.reel_reps.ui.pixel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/** The three stamps of a species. */
enum class Stamp(val title: String, internal val icon: Icon) {
    CAUGHT("Caught", Icon.fishS),
    SHINY("Shiny", Icon.starS),
    TROPHY("Trophy", Icon.cupS),
}

/** UI spec 2.16: the row at the bottom of a journal tile. It says nothing to a screen reader: the tile does. */
@Composable
fun SmallStamps(caught: Boolean, shiny: Boolean, trophy: Boolean, modifier: Modifier = Modifier) = Row(
    modifier.height(20.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    for ((stamp, earned) in listOf(Stamp.CAUGHT to caught, Stamp.SHINY to shiny, Stamp.TROPHY to trophy)) {
        val pixels = when {
            earned -> PixelIcons.icon(stamp.icon)
            caught -> PixelIcons.icon(stamp.icon, mono = Pal.mist, line = Pal.steel)
            else -> PixelIcons.icon(stamp.icon, mono = Pal.clay, line = Pal.clay)
        }
        PixelSprite(pixels, scale = 2)
    }
}

/** UI spec 2.17: a stamp on the fish page. [detail] is its second line, such as `× 4`, or null if it is not earned. */
@Composable
fun LargeStamp(stamp: Stamp, detail: String?, modifier: Modifier = Modifier) = Column(
    modifier
        .size(116.dp, 112.dp)
        .then(if (detail != null) Modifier.plate() else Modifier.drawBehind { emptyStamp() })
        .padding(top = 8.dp, bottom = 6.dp)
        .semantics(mergeDescendants = true) {},
    verticalArrangement = Arrangement.SpaceBetween,
    horizontalAlignment = Alignment.CenterHorizontally,
) {
    val earned = detail != null
    PixelSprite(
        if (earned) PixelIcons.icon(stamp.icon) else PixelIcons.icon(stamp.icon, mono = Pal.tan, line = Pal.clay),
        scale = 5,
    )
    val style = PixelType.style(TypeToken.S, 17).copy(color = if (earned) Pal.ink else Pal.brown, textAlign = TextAlign.Center)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        PixelText(stamp.title, style, maxLines = 1)
        PixelText(detail ?: "not yet", style, maxLines = 1)
    }
}

private fun DrawScope.emptyStamp() {
    drawRect(Pal.sand)
    val w = 4.dp.toPx()
    dashes(size.width) { start, length ->
        drawRect(Pal.clay, Offset(start, 0f), Size(length, w))
        drawRect(Pal.clay, Offset(start, size.height - w), Size(length, w))
    }
    dashes(size.height) { start, length ->
        drawRect(Pal.clay, Offset(0f, start), Size(w, length))
        drawRect(Pal.clay, Offset(size.width - w, start), Size(w, length))
    }
}

/** 8 units long, and about 4 apart: as near to it as lets a side of [side] pixels begin and end with one. */
private fun DrawScope.dashes(side: Float, draw: (start: Float, length: Float) -> Unit) {
    val dash = 8.dp.toPx()
    val gap = 4.dp.toPx()
    fun gapWith(count: Int) = (side - count * dash) / (count - 1)
    val fewer = ((side + gap) / (dash + gap)).toInt()
    val count = if (abs(gapWith(fewer) - gap) < abs(gapWith(fewer + 1) - gap)) fewer else fewer + 1
    repeat(count) { draw(it * (dash + gapWith(count)), dash) }
}
