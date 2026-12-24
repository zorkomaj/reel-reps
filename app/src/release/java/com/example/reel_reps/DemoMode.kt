package com.example.reel_reps

import android.content.Context
import android.content.Intent

/** Demo mode exists in debug builds only. */
object DemoMode {
    @Suppress("UNUSED_PARAMETER")
    fun launchFor(intent: Intent, context: Context): DemoLaunch? = null
}
