package com.example.reel_reps.ui.pixel

import android.graphics.Paint
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas

/**
 * Fills the background with a repeated tile, one of them starting at [originXPx], [originYPx].
 *
 * The tile is enlarged to device pixels first, because a shader cannot be told not to smooth. The
 * paint is a platform one because Compose's always dithers a shader, which puts colours one step
 * beside the palette's on the screen.
 */
@Composable
fun Modifier.pixelTile(tile: PixelMap, originXPx: Int, originYPx: Int): Modifier {
    val artPx = LocalPixelMetrics.current.artPx
    val paint = remember(tile, artPx) {
        Paint().apply {
            isAntiAlias = false
            isDither = false
            isFilterBitmap = false
            shader = ImageShader(tile.keptImage(enlargedBy = artPx), TileMode.Repeated, TileMode.Repeated)
        }
    }
    return drawBehind {
        val left = originXPx.toFloat()
        val top = originYPx.toFloat()
        translate(left, top) {
            drawIntoCanvas { it.nativeCanvas.drawRect(-left, -top, size.width - left, size.height - top, paint) }
        }
    }
}
