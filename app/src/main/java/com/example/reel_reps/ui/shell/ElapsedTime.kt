package com.example.reel_reps.ui.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import java.util.Locale
import kotlinx.coroutines.delay

/** `24:10` below one hour, `1:02:33` from one hour. Never negative. */
fun formatElapsed(elapsedMs: Long): String {
    val seconds = maxOf(0, elapsedMs) / 1_000
    val minutes = seconds / 60
    return if (minutes < 60) {
        "%d:%02d".format(Locale.ROOT, minutes, seconds % 60)
    } else {
        "%d:%02d:%02d".format(Locale.ROOT, minutes / 60, minutes % 60, seconds % 60)
    }
}

/** How long until [formatElapsed] can say something else. */
fun msToNextSecond(elapsedMs: Long): Long = 1_000 - elapsedMs.mod(1_000L)

/**
 * The time since [startedAtMs], read from the wall clock every second while the screen is at least
 * STARTED, so nothing drifts and nothing is lost while the app is away.
 */
@Composable
fun elapsedTextSince(startedAtMs: Long): State<String> {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    fun elapsed() = System.currentTimeMillis() - startedAtMs
    return produceState(formatElapsed(elapsed()), startedAtMs, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val now = elapsed()
                value = formatElapsed(now)
                delay(msToNextSecond(now))
            }
        }
    }
}
