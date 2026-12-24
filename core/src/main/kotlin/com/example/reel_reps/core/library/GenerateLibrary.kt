package com.example.reel_reps.core.library

import com.example.reel_reps.core.logging.SetKind
import java.io.File
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** The fields the library needs from an entry of free-exercise-db.json. */
@Serializable
private data class SourceExercise(
    val id: String,
    val name: String,
    val equipment: String?,
    val primaryMuscles: List<String>,
    val instructions: List<String>,
    val category: String,
)

private val sourceJson = Json { ignoreUnknownKeys = true }
private val keptCategories = setOf("strength", "powerlifting", "olympic weightlifting", "strongman")

/** Run by the generateExerciseLibrary task. Arguments: the exercise-source folder, the asset to write. */
fun main(args: Array<String>) {
    val (sourceDir, output) = args.map(::File)
    val source = sourceJson.decodeFromString<List<SourceExercise>>(sourceDir.resolve("free-exercise-db.json").readText())
    val extras = LibraryJson.decodeLibrary(sourceDir.resolve("extras.json").readText())
    val overridesFile = sourceDir.resolve("kind-overrides.json")
    val overrides: Map<String, SetKind> =
        if (overridesFile.exists()) Json.decodeFromString(overridesFile.readText()) else emptyMap()

    val kept = source.filter { it.category in keptCategories }
    val unknownOverrides = overrides.keys - kept.map { it.id }.toSet()
    require(unknownOverrides.isEmpty()) { "Kind overrides for unknown exercises: $unknownOverrides" }
    require(extras.all { it.id.startsWith("rr_") }) { "Every extra needs an id starting with rr_" }

    val (mapped, dropped) = kept.map { it to it.toLibrary(overrides[it.id]) }.partition { it.second != null }
    val library = (mapped.mapNotNull { it.second } + extras).sortedWith(compareBy({ it.name }, { it.id }))
    require(library.distinctBy { it.id }.size == library.size) { "Two exercises share an id" }

    // One exercise per line keeps the file small and its changes readable.
    output.parentFile.mkdirs()
    output.writeText(library.joinToString(",\n", "[\n", "\n]\n") { Json.encodeToString(it) })

    println("Source ${source.size}, kept ${kept.size}, extras ${extras.size}, written ${library.size}")
    println("Dropped for an unknown muscle: ${dropped.map { it.first.id }}")
    println("Per group: ${library.groupingBy { it.group }.eachCount().toSortedMap()}")
    println("Per kind: ${library.groupingBy { it.kind }.eachCount().toSortedMap()}")
}

private fun SourceExercise.toLibrary(kindOverride: SetKind?): LibraryExercise? {
    val group = primaryMuscles.firstOrNull()?.let(MuscleMapping::groupFor) ?: return null
    val kind = kindOverride ?: KindRules.kindFor(name, equipment)
    return LibraryExercise(id.lowercase(), name, group, equipment, kind, instructions)
}
