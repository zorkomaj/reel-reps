package com.example.reel_reps.core.library

import com.example.reel_reps.core.logging.SetKind
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** One exercise of the bundled library. [equipment] is the source file's own wording. */
@Serializable
data class LibraryExercise(
    val id: String,
    val name: String,
    val group: MuscleGroup,
    val equipment: String?,
    val kind: SetKind,
    val instructions: List<String>,
)

object KindRules {
    // A bare "hang" is left out: it names cleans, snatches and leg raises, never a hold.
    private val timedNames = listOf("plank", "hold", "dead hang", "l-sit", "wall sit")

    /** How sets of an exercise are counted, judged by its name and equipment. */
    fun kindFor(name: String, equipment: String?): SetKind = when {
        name.contains("assisted", ignoreCase = true) -> SetKind.ASSISTED
        timedNames.any { name.contains(it, ignoreCase = true) } -> SetKind.TIMED
        equipment.equals("body only", ignoreCase = true) -> SetKind.BODYWEIGHT_REPS
        else -> SetKind.WEIGHT_REPS
    }
}

object LibraryJson {
    fun decodeLibrary(text: String): List<LibraryExercise> = Json.decodeFromString(text)

    /** Hevy exercise title -> library id. */
    fun decodeAliases(text: String): Map<String, String> = Json.decodeFromString(text)
}
