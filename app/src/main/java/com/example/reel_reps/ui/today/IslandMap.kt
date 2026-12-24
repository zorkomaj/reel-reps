package com.example.reel_reps.ui.today

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.library.waterName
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

/** Where the label furthest to the right ends in the mockup. */
private const val RIGHTMOST = 372

/** One label of UI spec 3.1. [left] and [top] are its place on the plate. */
private class Water(
    val name: String,
    val group: String,
    val left: Int,
    val top: Int,
    val color: Color,
    val levelColor: Color = Pal.ink,
)

/** Pine for the Mangrove, not the mockup's green: small text of no colour is legible on that. */
private val WATERS = listOf(
    Water(MuscleGroup.ARMS.waterName, "Arms", 10, 62, Pal.leaf),
    Water(MuscleGroup.BACK.waterName, "Back", 150, 104, Pal.aqua),
    Water(MuscleGroup.LEGS.waterName, "Legs", 256, 178, Pal.amber),
    Water(MuscleGroup.CORE.waterName, "Core", 8, 198, Pal.pine, levelColor = Pal.white),
    Water(MuscleGroup.CHEST.waterName, "Chest", 112, 262, Pal.yellow),
    Water("Open sea", "Walking", 90, 336, Pal.mist),
    Water(MuscleGroup.SHOULDERS.waterName, "Shoulders", 266, 254, Pal.pink),
)

/** The island with the names of its waters. There are no skill levels yet, so each says so. */
@Composable
internal fun IslandMap(modifier: Modifier = Modifier) {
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
        for (water in WATERS) WaterLabel(water)
        UnchartedLabel(left = 264, top = 28)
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
private fun WaterLabel(water: Water) = MapLabel(water.left, water.top, width = 106, water.color, hasStrip = true) {
    PixelText(SOON, PixelType.style(TypeToken.S, lineHeight = 38).copy(color = water.levelColor), maxLines = 1)
    val line = PixelType.style(TypeToken.S, lineHeight = 16)
    PixelText(water.name, line, maxLines = 1)
    PixelText(water.group, line.copy(color = Pal.brown), maxLines = 1)
}

@Composable
private fun UnchartedLabel(left: Int, top: Int) = MapLabel(left, top, width = 72, Pal.ink, hasStrip = false) {
    PixelText("?", PixelType.style(TypeToken.L, lineHeight = 38).copy(color = Pal.yellow), maxLines = 1)
    PixelText("???", PixelType.style(TypeToken.S, lineHeight = 32), maxLines = 1)
}

/**
 * UI spec 2.13. The first text of [content] goes on the coloured block, the others beside it, one
 * below the other. Where the type comes out wider than in the mockup, the block and the label grow
 * with it, and the label moves left if it would come too near the plate's right edge.
 */
@Composable
private fun MapLabel(
    left: Int,
    top: Int,
    width: Int,
    color: Color,
    hasStrip: Boolean,
    content: @Composable () -> Unit,
) {
    val artPx = LocalPixelMetrics.current.artPx
    fun wholeArtPx(px: Int): Int = (px + artPx - 1) / artPx * artPx
    Layout(
        content = {
            Spacer(
                Modifier.drawBehind {
                    box(Pal.ink, 0, 4)
                    notchedOutline(Pal.ink, 2)
                    box(Pal.white, 0, 0)
                },
            )
            Spacer(Modifier.background(color))
            Spacer(if (hasStrip) Modifier.background(Pal.sand) else Modifier)
            content()
        },
        modifier = Modifier
            .layout { measurable, _ ->
                val label = measurable.measure(Constraints())
                layout(label.width, label.height) {
                    label.place(minOf(left.dp.roundToPx(), RIGHTMOST.dp.roundToPx() - label.width), top.dp.roundToPx())
                }
            }
            .semantics(mergeDescendants = true) {},
    ) { measurables, _ ->
        val texts = measurables.drop(3).map { it.measure(Constraints()) }
        val level = texts.first()
        val names = texts.drop(1)
        val usualBlock = BLOCK_WIDTH.dp.roundToPx()
        val block = if (level.width <= usualBlock) usualBlock else wholeArtPx(level.width + 4.dp.roundToPx())
        val namesLeft = block + 6.dp.roundToPx()
        val total = maxOf(
            width.dp.roundToPx() + block - usualBlock,
            wholeArtPx(namesLeft + names.maxOf { it.width } + 2.dp.roundToPx()),
        )
        val height = LABEL_HEIGHT.dp.roundToPx()
        val strip = STRIP_HEIGHT.dp.roundToPx()
        val ground = measurables[0].measure(Constraints.fixed(total, height))
        val blockGround = measurables[1].measure(Constraints.fixed(block, height))
        val stripGround = measurables[2].measure(Constraints.fixed(total - block, strip))
        layout(total, height) {
            ground.place(0, 0)
            blockGround.place(0, 0)
            stripGround.place(block, height - strip)
            level.place(((block - level.width) / 2f).roundToInt(), 0)
            var y = 3.dp.roundToPx()
            for (name in names) {
                name.place(namesLeft, y)
                y += name.height
            }
        }
    }
}
