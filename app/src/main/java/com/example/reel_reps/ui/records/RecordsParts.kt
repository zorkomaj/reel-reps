package com.example.reel_reps.ui.records

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.reel_reps.ui.pixel.ButtonBox
import com.example.reel_reps.ui.pixel.ButtonVariant
import com.example.reel_reps.ui.pixel.FittingText
import com.example.reel_reps.ui.pixel.Icon
import com.example.reel_reps.ui.pixel.LocalPixelMetrics
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelIcons
import com.example.reel_reps.ui.pixel.PixelMap
import com.example.reel_reps.ui.pixel.PixelPanel
import com.example.reel_reps.ui.pixel.PixelSprite
import com.example.reel_reps.ui.pixel.PixelText
import com.example.reel_reps.ui.pixel.PixelType
import com.example.reel_reps.ui.pixel.TypeToken
import com.example.reel_reps.ui.pixel.artColumn
import com.example.reel_reps.ui.pixel.drawPixels
import com.example.reel_reps.ui.pixel.toImageBitmap

// What the Records and History screens and their pages have in common.

/** UI spec 3.8: the first thing on the screen starts 30 below the screen's edge. */
internal const val LIST_TOP = 30

/** The mockup's 28 units, and as much again for the life ring, which rises over the screen's area. */
internal const val LIST_BOTTOM = 28 + 28

/** Plates are 380 wide. */
internal const val PLATE_SIDE = 16

/** What the Back button leaves of the awning. */
internal const val SIGN_BESIDE_BACK = 280

/** UI spec 2.2: the amber button of a page that was opened from another one. */
@Composable
internal fun BackButton(onClick: () -> Unit) =
    ButtonBox(onClick, Modifier.height(36.dp), ButtonVariant.Sun, restShift = 0, sidePadding = 10.dp) { color ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            PixelSprite(PixelIcons.icon(Icon.back, flat = true, mono = color), scale = 2)
            PixelText("Back", PixelType.s.copy(color = color), maxLines = 1)
        }
    }

/** The brown bar on top of a card. */
@Composable
internal fun TitleBar(title: String, trailing: @Composable RowScope.() -> Unit = {}) = Row(
    Modifier.fillMaxWidth().height(34.dp).background(Pal.brown).padding(horizontal = 10.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    FittingText(
        listOf(PixelType.m, PixelType.s).map { title to it.copy(color = Pal.white) },
        Modifier.weight(1f),
    )
    trailing()
}

/** At the end of the title bar of a plate that opens a page. */
@Composable
internal fun ForwardArrow(color: Color) {
    val arrow = remember(color) {
        val back = PixelIcons.icon(Icon.back, flat = true, mono = color)
        PixelMap(back.width, back.height, IntArray(back.argb.size) { i -> back[back.width - 1 - i % back.width, i / back.width] })
    }
    PixelSprite(arrow, scale = 2)
}

/** A brown label with a value below it. */
@Composable
internal fun Captioned(label: String, value: String, modifier: Modifier = Modifier) = Column(modifier) {
    PixelText(label, PixelType.s.copy(color = Pal.brown), maxLines = 1)
    FittingText(listOf(value to PixelType.style(TypeToken.M, 24), value to PixelType.style(TypeToken.S, 24)))
}

/** The record headline: UI spec 3.8. The number, and at last its unit, are set smaller until both fit. */
@Composable
internal fun Headline(figure: Figure, maxWidth: Int, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val sizes = HEADLINE_SIZES.map { (number, unit) ->
        PixelType.style(number, HEADLINE_LINE) to PixelType.style(unit, HEADLINE_LINE)
    }
    val maxPx = with(LocalDensity.current) { (maxWidth - UNIT_GAP).dp.toPx() }
    fun width(text: String, style: TextStyle) = measurer.measure(text, style, softWrap = false, maxLines = 1).size.width
    val (numberStyle, unitStyle) =
        sizes.firstOrNull { (number, unit) -> width(figure.number, number) + width(figure.unit, unit) <= maxPx } ?: sizes.last()
    // All on the base line of the largest.
    fun drop(style: TextStyle) = (PixelType.baselineUnits(sizes.first().first) - PixelType.baselineUnits(style)).dp
    // The line is higher than its box, and text cuts itself off where its constraints end.
    Row(modifier.height(50.dp).wrapContentHeight(Alignment.Top, unbounded = true)) {
        PixelText(figure.number, numberStyle, Modifier.offset(y = drop(numberStyle)), maxLines = 1)
        PixelText(figure.unit, unitStyle, Modifier.padding(start = UNIT_GAP.dp).offset(y = drop(unitStyle)), maxLines = 1)
    }
}

/** Of the number and of its unit. */
private val HEADLINE_SIZES = listOf(
    TypeToken.XXL to TypeToken.L,
    TypeToken.XL to TypeToken.L,
    TypeToken.L to TypeToken.L,
    TypeToken.L to TypeToken.S,
)
private const val HEADLINE_LINE = 54
private const val UNIT_GAP = 4

/** The chart and the line under it that says where it starts and ends. */
@Composable
internal fun Trend(chart: PixelMap, since: String?, modifier: Modifier = Modifier) {
    val artPx = LocalPixelMetrics.current.artPx
    val image = remember(chart) { chart.toImageBitmap() }
    Column(modifier) {
        Spacer(
            Modifier
                .size((chart.width * 2).dp, (chart.height * 2).dp)
                .drawBehind { drawPixels(image, IntOffset.Zero, artPx) },
        )
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            val style = PixelType.s.copy(color = Pal.brown)
            PixelText(since.orEmpty(), style, maxLines = 1)
            PixelText("now", style, maxLines = 1)
        }
    }
}

/** One row's share of a plate that is as long as its list, which is drawn row by row. */
internal fun Modifier.plateSlice(first: Boolean, last: Boolean): Modifier = drawBehind {
    val w = 4.dp.toPx()
    fun strip(color: Color, x: Float, y: Float, width: Float, height: Float) =
        drawRect(color, Offset(x, y), Size(width, height))
    drawRect(Pal.white)
    strip(Pal.ink, -w, 0f, w, size.height)
    strip(Pal.ink, size.width, 0f, w, size.height)
    if (first) strip(Pal.ink, 0f, -w, size.width, w)
    if (last) {
        strip(Pal.ink, 0f, size.height, size.width, w)
        strip(Pal.wood, -w, size.height, w, w)
        strip(Pal.wood, size.width, size.height, w, w)
        strip(Pal.wood, 0f, size.height + w, size.width, w)
    }
}

/** Shown while no workout has been finished. */
@Composable
internal fun NothingLogged() = Box(Modifier.artColumn().padding(horizontal = PLATE_SIDE.dp)) {
    PixelPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            PixelText("Nothing logged yet", PixelType.m.copy(textAlign = TextAlign.Center))
            PixelText("Finish a workout and it shows up here", PixelType.s.copy(textAlign = TextAlign.Center))
        }
    }
}
