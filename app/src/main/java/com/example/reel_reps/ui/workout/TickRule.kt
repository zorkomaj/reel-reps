package com.example.reel_reps.ui.workout

import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.core.logging.SetPerf

/** Whether these values are complete enough to be logged as a done set. */
fun SetPerf.canBeTicked(): Boolean {
    val hasReps = (reps ?: 0) >= 1
    val complete = when (kind) {
        SetKind.WEIGHT_REPS, SetKind.ASSISTED -> weightKg != null && hasReps
        SetKind.BODYWEIGHT_REPS -> hasReps // no added weight means zero
        SetKind.TIMED -> (durationSec ?: 0) >= 1
    }
    return complete && (weightKg ?: 0.0) >= 0 && (reps ?: 0) >= 0 && (durationSec ?: 0) >= 0
}
