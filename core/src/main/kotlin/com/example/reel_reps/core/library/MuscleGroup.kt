package com.example.reel_reps.core.library

enum class MuscleGroup { LEGS, BACK, CHEST, SHOULDERS, ARMS, CORE }

object MuscleMapping {
    /** The group for one of the source file's muscle names, or null when the name is unknown. */
    fun groupFor(primaryMuscle: String): MuscleGroup? = when (primaryMuscle) {
        "quadriceps", "hamstrings", "glutes", "calves", "adductors", "abductors" -> MuscleGroup.LEGS
        "lats", "middle back", "lower back", "traps" -> MuscleGroup.BACK
        "chest" -> MuscleGroup.CHEST
        "shoulders", "neck" -> MuscleGroup.SHOULDERS
        "biceps", "triceps", "forearms" -> MuscleGroup.ARMS
        "abdominals" -> MuscleGroup.CORE
        else -> null
    }
}
