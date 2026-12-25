package com.example.reel_reps.ui.today

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.reel_reps.core.game.Water
import com.example.reel_reps.data.game.WaterOverview
import com.example.reel_reps.ui.pixel.LocalPixelMetrics
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelText
import com.example.reel_reps.ui.pixel.PixelType
import com.example.reel_reps.ui.pixel.TypeToken
import com.example.reel_reps.ui.pixel.box
import com.example.reel_reps.ui.pixel.drawPixels
import com.example.reel_reps.ui.pixel.notchedOutline
import com.example.reel_reps.ui.pixel.plate
import com.example.reel_reps.ui.pixel.toImageBitmap
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val MAP_HEIGHT = 392

/** The art is 16 units wider than the plate and centred on it. */
private const val ART_LEFT = -8

private const val LABEL_HEIGHT = 42
private const val BLOCK_WIDTH = 32
private const val STRIP_HEIGHT = 4

/** Between a name and the right edge of a label that has grown to it. */
private const val LABEL_INSET = 2

/** Where the label furthest to the right ends in the mockup. */
private const val RIGHTMOST = 372

/** The label of one water, UI spec 3.1. [left] and [top] are its place on the plate. */
private class Place(val water: Water, val left: Int, val top: Int, val color: Color)

private val PLACES = listOf(
    Place(Water.STREAM, 10, 62, Pal.leaf),
    Place(Water.LAKE, 150, 104, Pal.aqua),
    Place(Water.RIVER, 256, 178, Pal.amber),
    Place(Water.MANGROVE, 8, 198, Pal.green),
    Place(Water.COAST, 112, 262, Pal.yellow),
    Place(Water.OPEN_SEA, 90, 336, Pal.mist),
    Place(Water.REEF, 266, 254, Pal.pink),
)

/**
 * The island with the names of its waters, their skill levels and how far each is to the next. A water
 * that is not in [waters], as before the database has answered, has neither.
 */
@Composable
internal fun IslandMap(waters: List<WaterOverview>, modifier: Modifier = Modifier) {
    val artPx = LocalPixelMetrics.current.artPx
    val island by islandImage()
    Box(
        modifier
            .fillMaxWidth()
            .height(MAP_HEIGHT.dp)
            .plate()
            .drawBehind {
                clipRect {
                    val image = island
                    if (image == null) {
                        drawRect(Pal.sea)
                    } else {
                        drawPixels(image, IntOffset(ART_LEFT.dp.roundToPx(), 0), artPx)
                    }
                }
            },
    ) {
        for (place in PLACES) WaterLabel(place, waters.find { it.water == place.water })
        HiddenLabel(left = 264, top = 28, isOpen = waters.any { it.water == Water.HIDDEN && it.open })
    }
}

/** Null while the island is drawn for the first time. */
@Composable
private fun islandImage(): State<ImageBitmap?> {
    val drawnBefore = remember { IslandArt.mapIfDrawn?.toImageBitmap() }
    return produceState(drawnBefore) {
        if (value == null) value = withContext(Dispatchers.Default) { IslandArt.map.toImageBitmap() }
    }
}

@Composable
private fun WaterLabel(place: Place, overview: WaterOverview?) = MapLabel(
    place.left,
    place.top,
    width = 106,
    color = place.color,
    mark = overview?.skill?.toString().orEmpty(),
    markColor = Pal.ink,
    progress = overview?.progress ?: 0f,
    spoken = waterSpoken(place.water, overview),
) {
    val line = PixelType.style(TypeToken.S, lineHeight = 16)
    PixelText(place.water.title, line, maxLines = 1)
    PixelText(place.water.feeder, line.copy(color = Pal.brown), maxLines = 1)
}

/** It has no skill of its own, so there is a question mark on its block, also when it has its name. */
@Composable
private fun HiddenLabel(left: Int, top: Int, isOpen: Boolean) = MapLabel(
    left,
    top,
    width = 72,
    color = Pal.ink,
    mark = "?",
    markColor = Pal.yellow,
    progress = null,
    spoken = hiddenSpoken(isOpen),
) {
    PixelText(hiddenName(isOpen), PixelType.style(TypeToken.S, lineHeight = 32), maxLines = 1)
}

/** The mockup's [ownPx] as long as the name, which ends at [nameEndPx], fits; else whole art pixels with [insetPx] beside it. */
internal fun labelWidthPx(ownPx: Int, nameEndPx: Int, insetPx: Int, artPx: Int): Int =
    if (nameEndPx <= ownPx) ownPx else (nameEndPx + insetPx + artPx - 1) / artPx * artPx

/**
 * UI spec 2.13. [mark] goes on the coloured block, the texts of [names] beside it, one below the
 * other. The strip at the bottom is filled up to [progress], 0 to 1; null leaves it out. Where the type comes out larger than in the mockup, a label too narrow for its own name
 * grows to it, and moves left if it would come nearer to the plate's right edge than any does there.
 */
@Composable
private fun MapLabel(
    left: Int,
    top: Int,
    width: Int,
    color: Color,
    mark: String,
    markColor: Color,
    progress: Float?,
    spoken: String,
    names: @Composable () -> Unit,
) {
    val artPx = LocalPixelMetrics.current.artPx
    Layout(
        content = {
            Spacer(
                Modifier.drawBehind {
                    box(Pal.ink, 0, 4)
                    notchedOutline(Pal.ink, 2)
                    box(Pal.white, 0, 0)
                },
            )
            Box(Modifier.background(color), contentAlignment = Alignment.TopCenter) {
                if (mark.isNotEmpty()) {
                    // Two digits are exactly as wide as the block, and rounding must not cut one off.
                    PixelText(
                        mark,
                        PixelType.style(TypeToken.L, lineHeight = 38).copy(color = markColor),
                        Modifier.wrapContentWidth(unbounded = true),
                        maxLines = 1,
                    )
                }
            }
            Spacer(
                if (progress == null) Modifier else Modifier.drawBehind {
                    drawRect(Pal.sand)
                    drawRect(color, size = Size((size.width * progress.coerceIn(0f, 1f)).roundToInt().toFloat(), size.height))
                },
            )
            names()
        },
        modifier = Modifier
            .layout { measurable, _ ->
                val label = measurable.measure(Constraints())
                layout(label.width, label.height) {
                    label.place(minOf(left.dp.roundToPx(), RIGHTMOST.dp.roundToPx() - label.width), top.dp.roundToPx())
                }
            }
            .semantics(mergeDescendants = true) { contentDescription = spoken },
    ) { measurables, _ ->
        val lines = measurables.drop(3).map { it.measure(Constraints()) }
        val block = BLOCK_WIDTH.dp.roundToPx()
        val linesLeft = block + 6.dp.roundToPx()
        val total = labelWidthPx(width.dp.roundToPx(), linesLeft + lines.maxOf { it.width }, LABEL_INSET.dp.roundToPx(), artPx)
        val height = LABEL_HEIGHT.dp.roundToPx()
        val strip = STRIP_HEIGHT.dp.roundToPx()
        val ground = measurables[0].measure(Constraints.fixed(total, height))
        val blockGround = measurables[1].measure(Constraints.fixed(block, height))
        val stripGround = measurables[2].measure(Constraints.fixed(total - block, strip))
        layout(total, height) {
            ground.place(0, 0)
            blockGround.place(0, 0)
            stripGround.place(block, height - strip)
            var y = 3.dp.roundToPx()
            for (line in lines) {
                line.place(linesLeft, y)
                y += line.height
            }
        }
    }
}
