package com.example.reel_reps.ui.workout

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.reel_reps.core.game.Water
import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.roster.Roster
import com.example.reel_reps.core.roster.Species
import com.example.reel_reps.core.sprite.Sprites
import com.example.reel_reps.ui.pixel.LocalPixelMetrics
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelGrid
import com.example.reel_reps.ui.pixel.PixelMap
import com.example.reel_reps.ui.pixel.drawPixels
import com.example.reel_reps.ui.pixel.insetFrame
import com.example.reel_reps.ui.pixel.toImageBitmap
import com.example.reel_reps.ui.reveal.logWarning
import com.example.reel_reps.ui.reveal.orNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

/** UI spec 2.10: the box that the fish is fitted to, in art pixels, and its scale. */
private const val ART_WIDTH = 20
private const val ART_HEIGHT = 14
private const val ART_SCALE = 2

/** The first animal in the journal of the water that the sets of [group] are cast into. */
internal fun thumbnailSpecies(group: MuscleGroup, roster: Roster): Species? =
    roster.of(Water.of(group)).firstOrNull { it.no == 1 }

/** Without the groups whose animal is missing or cannot be drawn. */
internal suspend fun thumbnailArt(
    roster: Roster,
    warn: (String, Throwable?) -> Unit = ::logWarning,
): Map<MuscleGroup, PixelMap> = buildMap {
    for (group in MuscleGroup.entries) {
        val species = thumbnailSpecies(group, roster) ?: continue
        val art = orNull("draw ${species.id}", warn) {
            Sprites.fit(species.sprite, ART_WIDTH, ART_HEIGHT).let { PixelMap(it.width, it.height, it.argb) }
        }
        if (art != null) put(group, art)
    }
}

/** Read and drawn off the main thread. It never fails: without a [roster] there is nothing in it. */
internal fun drawnThumbnails(roster: suspend () -> Roster): Flow<Map<MuscleGroup, ImageBitmap>> = flow {
    val drawn = orNull("draw the thumbnails") { thumbnailArt(roster()).mapValues { (_, art) -> art.toImageBitmap() } }
    emit(drawn.orEmpty())
}.flowOn(Dispatchers.Default)

/** The frame is there without a [fish] too. It says nothing to a screen reader. */
@Composable
internal fun ExerciseThumbnail(fish: ImageBitmap?) = Box(
    Modifier.size(44.dp).drawBehind {
        drawRect(Pal.aqua)
        drawRect(Pal.sea, topLeft = Offset(0f, size.height - 14.dp.toPx()))
        insetFrame(Pal.ink, 2)
    },
    contentAlignment = Alignment.Center,
) {
    if (fish == null) return@Box
    val pixelPx = PixelGrid.spritePx(ART_SCALE, LocalPixelMetrics.current.artPx)
    Spacer(
        Modifier.size(44.dp).drawBehind {
            val left = (size.width.toInt() - fish.width * pixelPx) / 2
            val top = (size.height.toInt() - fish.height * pixelPx) / 2
            drawPixels(fish, IntOffset(left, top), pixelPx)
        },
    )
}
