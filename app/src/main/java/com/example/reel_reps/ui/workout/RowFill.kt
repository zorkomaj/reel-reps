package com.example.reel_reps.ui.workout

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import com.example.reel_reps.ui.pixel.LocalReducedMotion

private const val STEP_MS = 75L
private const val STEPS = 4

/** How much of a freshly ticked row shows [elapsedMs] after the tick, from the right: UI spec 4.3. */
fun rowFillFraction(elapsedMs: Long): Float = (elapsedMs / STEP_MS).coerceIn(0, STEPS.toLong()) / STEPS.toFloat()

/**
 * Uncovers a row in steps when it becomes [done] while it is on the screen. A row that is already
 * done when it is first composed, or composed again after scrolling, shows in full.
 */
@Composable
internal fun Modifier.rowFill(done: Boolean): Modifier {
    if (LocalReducedMotion.current) return this
    // The state whose look is showing in full; behind [done] while the row fills.
    var settled by remember { mutableStateOf(done) }
    var fraction by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(done) {
        if (!done) fraction = 0f // for the next tick, whose first frame comes before this effect
        if (done && !settled) {
            val startMs = withFrameMillis { it }
            while (fraction < 1f) fraction = rowFillFraction(withFrameMillis { it } - startMs)
        }
        settled = done
    }
    if (!done || settled) return this
    return drawWithContent {
        clipRect(left = size.width * (1 - fraction)) { this@drawWithContent.drawContent() }
    }
}
