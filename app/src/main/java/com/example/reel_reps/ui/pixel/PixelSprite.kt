package com.example.reel_reps.ui.pixel

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import java.util.concurrent.ConcurrentHashMap

fun PixelMap.toImageBitmap(): ImageBitmap =
    Bitmap.createBitmap(argb, width, height, Bitmap.Config.ARGB_8888).asImageBitmap()

private data class EnlargedKey(val pixels: PixelMap, val factor: Int)

private val images = ConcurrentHashMap<EnlargedKey, ImageBitmap>()

/**
 * The drawing's bitmap, kept for the life of the process. Only for the few drawings that are
 * themselves kept that long: a [PixelMap] is its own key.
 */
internal fun PixelMap.keptImage(enlargedBy: Int = 1): ImageBitmap =
    images.getOrPut(EnlargedKey(this, enlargedBy)) { enlarged(enlargedBy).toImageBitmap() }

/** Draws one art pixel as a square of [pixelPx] device pixels, never smoothed. */
fun DrawScope.drawPixels(image: ImageBitmap, topLeft: IntOffset, pixelPx: Int) = drawImage(
    image = image,
    dstOffset = topLeft,
    dstSize = IntSize(image.width * pixelPx, image.height * pixelPx),
    filterQuality = FilterQuality.None,
)

/** [scale] is the UI spec's scale factor, 1 to 5. Decorative: it says nothing to a screen reader. */
@Composable
fun PixelSprite(pixels: PixelMap, scale: Int, modifier: Modifier = Modifier) {
    val pixelPx = PixelGrid.spritePx(scale, LocalPixelMetrics.current.artPx)
    val image = remember(pixels) { pixels.keptImage() }
    Spacer(
        modifier
            .layout { measurable, _ ->
                val size = Constraints.fixed(pixels.width * pixelPx, pixels.height * pixelPx)
                val sprite = measurable.measure(size)
                layout(sprite.width, sprite.height) { sprite.place(0, 0) }
            }
            .drawBehind { drawPixels(image, IntOffset.Zero, pixelPx) },
    )
}
