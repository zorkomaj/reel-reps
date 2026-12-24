package com.example.reel_reps.ui.pixel

import android.animation.ValueAnimator
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Whether the phone is set to do without animations: UI spec 4.7. Read once, when the app's window
 * is first composed.
 */
val LocalReducedMotion = staticCompositionLocalOf { !ValueAnimator.areAnimatorsEnabled() }
