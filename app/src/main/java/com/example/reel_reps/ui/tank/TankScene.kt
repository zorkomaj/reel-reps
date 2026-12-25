package com.example.reel_reps.ui.tank

import android.os.Process
import android.os.SystemClock
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.reel_reps.ui.pixel.LocalPixelMetrics
import com.example.reel_reps.ui.pixel.LocalReducedMotion
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.drawPixels
import com.example.reel_reps.ui.pixel.toImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** The mockup redraws its art about 12 times a second: UI spec 4.1. */
private const val FRAME_MS = 83L

/** The one moment of the art that is shown under reduced motion: UI spec 4.7. */
private const val STILL_SECONDS = 1.3

/** Art pixels that the plate cuts off at the left of the canvas, and as many at the right. */
private const val CUT_OFF = 2

/**
 * The tank of UI spec 3.7, drawn off the main thread and only while the screen is at least STARTED.
 * Its clock is that of all moving art, so that the fish swim on while the owner is on another screen.
 * Nothing but water is shown until the [fish] are there.
 */
@Composable
internal fun TankScene(fish: List<Swimmer>?) {
    val artPx = LocalPixelMetrics.current.artPx
    val still = LocalReducedMotion.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val frame by produceState<ImageBitmap?>(null, fish, still, lifecycle) {
        if (fish == null) return@produceState
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            do {
                val seconds = (SystemClock.uptimeMillis() - Process.getStartUptimeMillis()) / 1_000.0
                value = withContext(Dispatchers.Default) {
                    val scene = if (still) {
                        ReefArt.scene(STILL_SECONDS, fish, stillTurn = (seconds / 60).toInt())
                    } else {
                        ReefArt.scene(seconds, fish)
                    }
                    scene.toImageBitmap()
                }
                delay(FRAME_MS)
            } while (!still)
        }
    }
    Spacer(
        Modifier
            .size(380.dp, (ReefArt.HEIGHT * 2).dp)
            .clipToBounds()
            .drawBehind {
                // Read here, so that a new frame is drawn without composing anything again.
                val image = frame
                if (image == null) drawRect(Pal.sea) else drawPixels(image, IntOffset(-CUT_OFF * artPx, 0), artPx)
            },
    )
}
