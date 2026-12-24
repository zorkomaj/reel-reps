package com.example.reel_reps

import androidx.compose.runtime.Composable
import com.example.reel_reps.ui.pixel.Dest

/** What an activity shows instead of the owner's own data. Only debug builds ever make one. */
class DemoLaunch(
    val openAt: Dest,
    /** Shown in place of the whole app, if there is one. */
    val sheet: (@Composable () -> Unit)?,
    /** Creates a fresh container on the demo's own database file. */
    val prepare: suspend () -> AppContainer,
)
