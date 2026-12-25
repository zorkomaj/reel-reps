package com.example.reel_reps.ui.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

/** Keeps a reveal from coming up over an open dialog. [AppShell] has one for all its screens. */
class RevealHold {
    private var holders by mutableIntStateOf(0)

    /** Whether a reveal has to wait. */
    val held: Boolean get() = holders > 0

    internal fun hold() {
        holders++
    }

    internal fun release() {
        holders--
    }
}

/** Without an [AppShell] around it, a screen holds back nothing. */
val LocalRevealHold = staticCompositionLocalOf { RevealHold() }

/** Makes reveals wait for as long as this stays composed. Every overlay of the kit does so by itself. */
@Composable
fun HoldReveals() {
    val hold = LocalRevealHold.current
    DisposableEffect(hold) {
        hold.hold()
        onDispose { hold.release() }
    }
}
