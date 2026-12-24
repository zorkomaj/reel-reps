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

/** One set of a [Session], which keeps its sets in logged order. */
data class LoggedSet(val type: SetType, val perf: SetPerf)

/** What was logged for one exercise in one workout. */
data class Session(val workoutId: Long, val endedAtMs: Long, val sets: List<LoggedSet>)

/** One set of one exercise, with the workout and time it belongs to. */
data class DatedSet(val workoutId: Long, val atMs: Long, val type: SetType, val perf: SetPerf)
