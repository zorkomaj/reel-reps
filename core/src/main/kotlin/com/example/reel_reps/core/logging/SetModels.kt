package com.example.reel_reps.core.logging

enum class SetKind { WEIGHT_REPS, BODYWEIGHT_REPS, TIMED, ASSISTED }

/** Warm-up sets earn nothing and are not numbered. */
enum class SetType { NORMAL, WARMUP }

enum class Outcome { BELOW, MATCHED, BEAT, RECORD }

/** What was done in one set. For [SetKind.ASSISTED], [weightKg] is the assistance. */
data class SetPerf(
    val kind: SetKind,
    val weightKg: Double? = null,
    val reps: Int? = null,
    val durationSec: Int? = null,
)
