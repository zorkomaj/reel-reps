package com.example.reel_reps.ui.workout

import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.core.logging.SetPerf

/** Whether these values are complete enough to be logged as a done set. */
fun SetPerf.canBeTicked(): Boolean = SetField.entries.none(::lacks)

/** Whether [field] is what keeps these values from being logged: missing where needed, or negative. */
fun SetPerf.lacks(field: SetField): Boolean = when (field) {
    SetField.WEIGHT -> when (val weight = weightKg) {
        null -> kind == SetKind.WEIGHT_REPS || kind == SetKind.ASSISTED // else it means nothing added
        else -> weight < 0
    }
    SetField.REPS -> (reps ?: 0) < if (kind == SetKind.TIMED) 0 else 1
    SetField.SECONDS -> (durationSec ?: 0) < if (kind == SetKind.TIMED) 1 else 0
}

/**
 * Whether a logged set may get the values [edited]: none that it needs may go. One that was lacking
 * before, as an import can bring it, may go on lacking while the others are filled in.
 */
fun SetPerf.mayBecome(edited: SetPerf): Boolean = SetField.entries.none { edited.lacks(it) && !lacks(it) }
