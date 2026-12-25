package com.example.reel_reps.ui.exercises

import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.SetKind

const val MAX_EXERCISE_NAME_LENGTH = 40

/** `Chest`. */
val MuscleGroup.label: String
    get() = name.lowercase().replaceFirstChar { it.uppercase() }

/** What one set of this kind is made of, in plain words. */
val SetKind.label: String
    get() = when (this) {
        SetKind.WEIGHT_REPS -> "Weight and reps"
        SetKind.BODYWEIGHT_REPS -> "Bodyweight reps"
        SetKind.TIMED -> "Timed hold"
        SetKind.ASSISTED -> "Assisted reps"
    }

/** Whether every word of [query] is somewhere in [name], in any order and in any case. */
fun matchesSearch(name: String, query: String): Boolean =
    query.split(' ').all { name.contains(it, ignoreCase = true) }

/** Why an exercise cannot be called [name] when [taken] exist already, or null if it can. */
fun nameProblem(name: String, taken: List<String>): String? {
    val wanted = name.trim()
    return when {
        wanted.isEmpty() -> "Give it a name."
        taken.any { it.trim().equals(wanted, ignoreCase = true) } -> "You already have one with this name."
        else -> null
    }
}
