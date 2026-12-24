package com.example.reel_reps.ui.pixel

import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay

/**
 * Counts 0 until [phases] over and over, [phaseMs] each, for motion that jumps instead of easing. It
 * stands still while the screen is not visible, and always at 0 with reduced motion.
 */
@Composable
internal fun loopingPhase(phases: Int, phaseMs: Long): State<Int> {
    val phase = remember { mutableIntStateOf(0) }
    if (LocalReducedMotion.current) return phase
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle, phases, phaseMs) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            val startMs = withInfiniteAnimationFrameMillis { it }
            while (true) {
                val elapsedMs = withInfiniteAnimationFrameMillis { it } - startMs
                phase.intValue = (elapsedMs / phaseMs % phases).toInt()
                delay(phaseMs - elapsedMs % phaseMs)
            }
        }
    }
    return phase
}
