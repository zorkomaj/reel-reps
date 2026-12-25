package com.example.reel_reps.core.rest

import kotlinx.serialization.Serializable

/** The mockup's cast and its ending last as long as in its 5-second rest, however long the real one is. */
private const val CAST_MS = 450L
private const val ENDING_MS = 1_100L

enum class RestPhase { CASTING, RESTING, SETTLING, OVER }

/**
 * A rest between two sets. It is only a time at which it ends, so nothing is lost and nothing starts
 * again when the app is closed meanwhile. Every question about it takes the time now.
 */
@Serializable
data class RestState(
    val endsAtMs: Long,
    val totalSec: Int,
    val workoutExerciseId: Long,
    /** The set whose tick started it. */
    val setId: Long,
) {
    private val totalMs get() = totalSec * 1_000L

    /** Within the rest, also after the phone's clock was set back. */
    private fun elapsedMs(nowMs: Long): Long = (totalMs - (endsAtMs - nowMs)).coerceIn(0, totalMs)

    /** False before the rest began, which only a phone's clock that was set back can show. */
    fun hasBegun(nowMs: Long): Boolean = endsAtMs - nowMs <= totalMs

    fun isOver(nowMs: Long): Boolean = nowMs >= endsAtMs

    /** Rounded up, so that it is 0 only at the end. */
    fun remainingSec(nowMs: Long): Int = ((totalMs - elapsedMs(nowMs) + 999) / 1_000).toInt()

    /** From 0 to 1. */
    fun progress(nowMs: Long): Double = elapsedMs(nowMs) / totalMs.toDouble()

    /** How far the float has flown, from 0 to 1. */
    fun castProgress(nowMs: Long): Double = (elapsedMs(nowMs) / CAST_MS.toDouble()).coerceAtMost(1.0)

    /** A rest shorter than the cast and the ending together has nothing in between. */
    fun phase(nowMs: Long): RestPhase = when {
        isOver(nowMs) -> RestPhase.OVER
        elapsedMs(nowMs) < CAST_MS -> RestPhase.CASTING
        elapsedMs(nowMs) < totalMs - ENDING_MS -> RestPhase.RESTING
        else -> RestPhase.SETTLING
    }

    companion object {
        /** Null without any seconds: such an exercise has no rest timer. */
        fun startingAt(nowMs: Long, totalSec: Int, workoutExerciseId: Long, setId: Long): RestState? =
            if (totalSec <= 0) null else RestState(nowMs + totalSec * 1_000L, totalSec, workoutExerciseId, setId)
    }
}
