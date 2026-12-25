package com.example.reel_reps.core.roster

import kotlinx.serialization.json.Json

/** The roster files: a JSON array with one species per line. */
object RosterJson {
    fun decode(text: String): List<Species> = Json.decodeFromString(text)

    /** Leaves out what has its default. */
    fun encodeLines(species: List<Species>): String =
        if (species.isEmpty()) "[]\n" else species.joinToString(",\n", "[\n", "\n]\n") { Json.encodeToString(it) }
}
