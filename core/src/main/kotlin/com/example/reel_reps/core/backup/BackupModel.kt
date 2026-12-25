package com.example.reel_reps.core.backup

import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.core.logging.SetType
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.longOrNull

/** The newest format this app reads, and the one it writes. */
private const val CURRENT_FORMAT = 1

/**
 * What every file of format 1 holds, even when it is empty. A file without one of these is not whole,
 * and restoring it would delete data. Fields added later do not belong here: older files lack them.
 */
private val ALWAYS_WRITTEN =
    listOf("createdAtMs", "exercises", "exerciseSettings", "routines", "workouts", "measurements", "meta")

/**
 * Everything the owner has entered, without the bundled exercise library. Lists are in the app's
 * order, so no positions are stored.
 *
 * Old files have to stay readable: a new field needs a default value, and a change that an older
 * app would misread needs a higher [format].
 */
@Serializable
data class Backup(
    val format: Int = CURRENT_FORMAT,
    val createdAtMs: Long = 0,
    /** Custom exercises only. */
    val exercises: List<BackupExercise> = emptyList(),
    /** For bundled and custom exercises alike. */
    val exerciseSettings: List<BackupExerciseSettings> = emptyList(),
    val routines: List<BackupRoutine> = emptyList(),
    /** In the order they were added, the one in progress included. */
    val workouts: List<BackupWorkout> = emptyList(),
    val measurements: List<BackupMeasurement> = emptyList(),
    val meta: Map<String, String> = emptyMap(),
)

/** A custom exercise. [group] has no default because no group would be a fair guess. */
@Serializable
data class BackupExercise(
    val id: String,
    val name: String = "",
    val group: MuscleGroup,
    val equipment: String? = null,
    val kind: SetKind = SetKind.WEIGHT_REPS,
    val instructions: List<String> = emptyList(),
)

/** What the owner can change about any exercise. A [restSec] of 0 turns its rest timer off. */
@Serializable
data class BackupExerciseSettings(
    val exerciseId: String,
    val settingsNote: String = "",
    val restSec: Int = 180,
    val archived: Boolean = false,
)

@Serializable
data class BackupRoutine(
    /** What [BackupWorkout.routineId] refers to. */
    val id: Long,
    val name: String = "",
    val exercises: List<BackupRoutineExercise> = emptyList(),
)

@Serializable
data class BackupRoutineExercise(val exerciseId: String, val targetSets: Int = 3)

enum class BackupWorkoutStatus { IN_PROGRESS, FINISHED }

enum class BackupWorkoutSource { APP, HEVY }

@Serializable
data class BackupWorkout(
    val title: String = "",
    val startedAtMs: Long = 0,
    val endedAtMs: Long? = null,
    val note: String = "",
    val status: BackupWorkoutStatus = BackupWorkoutStatus.IN_PROGRESS,
    val routineId: Long? = null,
    val source: BackupWorkoutSource = BackupWorkoutSource.APP,
    /** Identifies an imported workout, so that importing it again after a restore adds nothing. */
    val importKey: String? = null,
    val exercises: List<BackupWorkoutExercise> = emptyList(),
)

@Serializable
data class BackupWorkoutExercise(
    val exerciseId: String,
    val note: String = "",
    val sets: List<BackupSet> = emptyList(),
)

@Serializable
data class BackupSet(
    val type: SetType = SetType.NORMAL,
    val weightKg: Double? = null,
    val reps: Int? = null,
    val durationSec: Int? = null,
    /** When the set was ticked. Null means not done. */
    val doneAtMs: Long? = null,
)

@Serializable
data class BackupMeasurement(val atMs: Long, val metric: String, val value: Double = 0.0)

/** The file cannot be restored. The message says why in words the owner can read. */
class BackupFormatException(message: String, cause: Throwable? = null) : Exception(message, cause)

object BackupJson {
    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    /** Throws [IllegalArgumentException] if a number is infinite or not a number. */
    fun encode(b: Backup): String = json.encodeToString(b)

    /** Throws [BackupFormatException], and nothing else, if [text] is not a backup this app can read. */
    fun decode(text: String): Backup {
        val root = parse(text)
        // Before the rest: a newer file may hold fields in shapes this app cannot decode.
        checkFormat(root)
        val backup = try {
            json.decodeFromJsonElement<Backup>(root)
        } catch (e: IllegalArgumentException) {
            throw BackupFormatException("This backup is damaged: part of it cannot be read.", e)
        } catch (e: StackOverflowError) {
            // Deeply nested objects do parse, but putting them in an error message overflows.
            throw tooDeep(e)
        }
        checkComplete(root)
        return backup
    }

    private fun parse(text: String): JsonObject {
        val element = try {
            json.parseToJsonElement(text)
        } catch (e: SerializationException) {
            throw BackupFormatException("This file is not a backup, or it is cut short.", e)
        } catch (e: StackOverflowError) {
            throw tooDeep(e)
        }
        return element as? JsonObject ?: throw BackupFormatException("This file is not a backup.")
    }

    private fun tooDeep(e: StackOverflowError) =
        BackupFormatException("This file is not a backup: it is nested too deeply to read.", e)

    private fun checkComplete(root: JsonObject) {
        val missing = ALWAYS_WRITTEN.filter { it !in root }
        if (missing.isNotEmpty()) {
            throw BackupFormatException("This backup is not complete: it lacks ${missing.joinToString()}.")
        }
    }

    private fun checkFormat(root: JsonObject) {
        val format = (root["format"] as? JsonPrimitive)
            ?.takeUnless { it.isString }
            ?.longOrNull
            ?.takeIf { it >= 1 }
            ?: throw BackupFormatException("This file is not a backup: it has no usable format number.")
        if (format > CURRENT_FORMAT) {
            throw BackupFormatException(
                "This backup has format $format, but this version of the app only reads up to format $CURRENT_FORMAT. " +
                    "Update the app first.",
            )
        }
    }
}
