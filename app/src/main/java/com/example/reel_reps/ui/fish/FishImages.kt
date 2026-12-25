package com.example.reel_reps.ui.fish

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import com.example.reel_reps.core.roster.Species
import com.example.reel_reps.core.sprite.Sprite
import com.example.reel_reps.core.sprite.SpriteLook
import com.example.reel_reps.core.sprite.SpriteSpec
import com.example.reel_reps.core.sprite.Sprites
import com.example.reel_reps.ui.pixel.LocalPixelMetrics
import com.example.reel_reps.ui.pixel.PixelGrid
import com.example.reel_reps.ui.pixel.PixelMap
import com.example.reel_reps.ui.pixel.drawPixels
import com.example.reel_reps.ui.pixel.toImageBitmap
import com.example.reel_reps.ui.reveal.logWarning
import com.example.reel_reps.ui.reveal.orNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The boxes that animals are fitted to, in art pixels, and the sprite scale they are shown at. */
enum class FishBox(val w: Int, val h: Int, val scale: Int) {
    CREEL(22, 14, 1),
    FAVOURITE(40, 21, 2),
    JOURNAL(52, 31, 2),
    PAGE(82, 46, 4),
    CATCH(80, 46, 4),
}

/** The drawings of the roster's animals. They are made off the main thread, and the last [KEPT] are kept. */
object FishImages {
    private const val KEPT = 400

    /** Either [box], or [length] for a drawing of that length. */
    private data class Key(val spec: SpriteSpec, val box: FishBox?, val length: Int, val look: SpriteLook)

    internal class Drawing(val pixels: PixelMap) {
        val image: ImageBitmap by lazy { pixels.toImageBitmap() }
    }

    private val drawn = object : LinkedHashMap<Key, Drawing>(KEPT, .75f, true) {
        override fun removeEldestEntry(eldest: Map.Entry<Key, Drawing>) = size > KEPT
    }

    private val failed = HashSet<Key>()

    /** The largest drawing that fits [box]. */
    suspend fun fit(species: Species, box: FishBox, look: SpriteLook = SpriteLook()): PixelMap =
        fitted(species, box, look).pixels

    /** At [length] art pixels, for places where the size says something. */
    suspend fun raster(species: Species, length: Int, look: SpriteLook = SpriteLook()): PixelMap =
        drawing(Key(species.sprite, null, length, look)) { Sprites.raster(species.sprite, length, look) }.pixels

    internal suspend fun fitted(species: Species, box: FishBox, look: SpriteLook): Drawing =
        drawing(Key(species.sprite, box, 0, look)) { Sprites.fit(species.sprite, box.w, box.h, look) }

    /** Null if it cannot be drawn, which is logged once and not tried again. */
    suspend fun fitOrNull(species: Species, box: FishBox, look: SpriteLook = SpriteLook()): PixelMap? =
        fittedOrNull(species, box, look)?.pixels

    internal suspend fun fittedOrNull(
        species: Species,
        box: FishBox,
        look: SpriteLook,
        warn: (String, Throwable?) -> Unit = ::logWarning,
        draw: suspend () -> Drawing = { fitted(species, box, look) },
    ): Drawing? {
        val key = Key(species.sprite, box, 0, look)
        if (synchronized(failed) { key in failed }) return null
        val warnOnce = { message: String, cause: Throwable? ->
            if (synchronized(failed) { failed.add(key) }) warn(message, cause)
        }
        return orNull("draw ${species.id}", warnOnce) { draw() }
    }

    /** Null if it has yet to be drawn. */
    internal fun ready(species: Species, box: FishBox, look: SpriteLook): Drawing? = kept(Key(species.sprite, box, 0, look))

    private fun kept(key: Key): Drawing? = synchronized(drawn) { drawn[key] }

    private suspend fun drawing(key: Key, draw: () -> Sprite): Drawing = kept(key) ?: withContext(Dispatchers.Default) {
        val sprite = draw()
        val new = Drawing(PixelMap(sprite.width, sprite.height, sprite.argb)).also { it.image }
        synchronized(drawn) { drawn.getOrPut(key) { new } }
    }
}

/**
 * The animal in the middle of its [box], which stays empty until it is drawn, and for good if it cannot be.
 * It says nothing to a screen reader.
 */
@Composable
fun FishSprite(species: Species, box: FishBox, look: SpriteLook = SpriteLook(), modifier: Modifier = Modifier) {
    val pixelPx = PixelGrid.spritePx(box.scale, LocalPixelMetrics.current.artPx)
    val image = key(species.sprite, box, look) {
        val drawing by produceState(FishImages.ready(species, box, look)) {
            if (value == null) value = FishImages.fittedOrNull(species, box, look)
        }
        drawing?.image
    }
    val (width, height) = with(LocalDensity.current) { (box.w * pixelPx).toDp() to (box.h * pixelPx).toDp() }
    Spacer(
        modifier.size(width, height).drawBehind {
            if (image != null) {
                val left = (box.w - image.width) * pixelPx / 2
                val top = (box.h - image.height) * pixelPx / 2
                drawPixels(image, IntOffset(left, top), pixelPx)
            }
        },
    )
}
