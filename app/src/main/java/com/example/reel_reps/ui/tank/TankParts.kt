package com.example.reel_reps.ui.tank

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.reel_reps.core.roster.Species
import com.example.reel_reps.core.sprite.SpriteLook
import com.example.reel_reps.ui.fish.FishBox
import com.example.reel_reps.ui.fish.FishImages
import com.example.reel_reps.ui.pixel.LocalPixelMetrics
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.drawPixels
import com.example.reel_reps.ui.pixel.insetFrame

/**
 * The animal at twice its art, in the middle of its [box] or [atBottom] of it. The kit's `FishSprite`
 * knows only the middle, and only the box's own scale. An animal that cannot be drawn leaves its box empty.
 */
@Composable
internal fun FittedFish(species: Species, box: FishBox, shiny: Boolean, atBottom: Boolean = false) {
    val look = SpriteLook(shiny = shiny)
    val pixelPx = LocalPixelMetrics.current.artPx
    val image = key(species.sprite, box, look) {
        val drawing by produceState(FishImages.ready(species, box, look)) {
            if (value == null) value = FishImages.fittedOrNull(species, box, look)
        }
        drawing?.image
    }
    val (width, height) = with(LocalDensity.current) { (box.w * pixelPx).toDp() to (box.h * pixelPx).toDp() }
    Spacer(
        Modifier.size(width, height).drawBehind {
            if (image != null) {
                val above = box.h - image.height
                val top = if (atBottom) above * pixelPx else above * pixelPx / 2
                drawPixels(image, IntOffset((box.w - image.width) * pixelPx / 2, top), pixelPx)
            }
        },
    )
}

/** UI spec 2.10, the kind with water, but 8 wider: the smallest box for fish does not fit into 44. */
@Composable
internal fun FishThumbnail(species: Species, shiny: Boolean) = Box(
    Modifier.size(52.dp, 44.dp).drawBehind {
        drawRect(Pal.aqua)
        val sea = 14.dp.toPx()
        drawRect(Pal.sea, Offset(0f, size.height - sea), Size(size.width, sea))
        insetFrame(Pal.ink, 2)
    },
    contentAlignment = Alignment.Center,
) {
    FittedFish(species, FishBox.CREEL, shiny)
}
