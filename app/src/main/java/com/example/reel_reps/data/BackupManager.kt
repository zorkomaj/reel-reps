package com.example.reel_reps.data

import androidx.room.withTransaction
import com.example.reel_reps.core.backup.Backup
import com.example.reel_reps.core.backup.BackupExercise
import com.example.reel_reps.core.backup.BackupExerciseSettings
import com.example.reel_reps.core.backup.BackupFormatException
import com.example.reel_reps.core.backup.BackupJson
import com.example.reel_reps.core.backup.BackupMeasurement
import com.example.reel_reps.core.backup.BackupRoutine
import com.example.reel_reps.core.backup.BackupRoutineExercise
import com.example.reel_reps.core.backup.BackupSet
import com.example.reel_reps.core.backup.BackupWorkout
import com.example.reel_reps.core.backup.BackupWorkoutExercise
import com.example.reel_reps.core.backup.BackupWorkoutSource
import com.example.reel_reps.core.backup.BackupWorkoutStatus
import com.example.reel_reps.data.db.AppDatabase
import com.example.reel_reps.data.db.DEFAULT_REST_SEC
import com.example.reel_reps.data.db.ExerciseEntity
import com.example.reel_reps.data.db.MetaEntity
import com.example.reel_reps.data.db.RoutineEntity
import com.example.reel_reps.data.db.RoutineExerciseEntity
import com.example.reel_reps.data.db.SetEntryEntity
import com.example.reel_reps.data.db.WorkoutEntity
import com.example.reel_reps.data.db.WorkoutExerciseEntity
import com.example.reel_reps.data.db.WorkoutSource
import com.example.reel_reps.data.db.WorkoutStatus
import com.example.reel_reps.data.db.WorkoutWithExercises
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.CharacterCodingException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What a backup file holds, to be shown before it replaces everything. */
data class BackupSummary(
    val createdAtMs: Long,
    val customExercises: Int,
    val routines: Int,
    val workouts: Int,
    val sets: Int,
    val measurements: Int,
    val hasWorkoutInProgress: Boolean,
)

/** How much a restore put into the database. */
data class RestoreResult(
    val customExercises: Int,
    val routines: Int,
    val workouts: Int,
    val sets: Int,
    val measurements: Int,
)

/**
 * Writes everything the owner has entered to one file, and puts such a file back. Both take their
 * turn in [writes], after every change to the workout in progress that was asked for before them.
 */
class BackupManager(
    private val db: AppDatabase,
    private val writes: WriteQueue,
    private val clock: () -> Long,
) {
    /** Leaves [out] open. */
    suspend fun export(out: OutputStream) = withContext(Dispatchers.IO) {
        val backup = writes.addAndAwait { db.withTransaction { read() } }
        out.write(BackupJson.encode(backup).encodeToByteArray())
        out.flush()
    }

    /** Writes nothing. Throws [BackupFormatException] for every file that [restore] would refuse. */
    suspend fun inspect(input: InputStream): BackupSummary = withContext(Dispatchers.IO) {
        val backup = BackupJson.decode(textOf(input))
        checkUsable(backup)
        BackupSummary(
            createdAtMs = backup.createdAtMs,
            customExercises = backup.exercises.size,
            routines = backup.routines.size,
            workouts = backup.workouts.size,
            sets = backup.setCount(),
            measurements = backup.measurements.size,
            hasWorkoutInProgress = backup.workouts.any { it.status == BackupWorkoutStatus.IN_PROGRESS },
        )
    }

    /**
     * Replaces everything the owner has entered, the workout in progress included, with what is in
     * the file. Throws [BackupFormatException], and changes nothing, if the file cannot be used. All
     * restored rows get new ids, so a change still under way to an old row finds nothing to change.
     */
    suspend fun restore(input: InputStream): RestoreResult = withContext(Dispatchers.IO) {
        val backup = BackupJson.decode(textOf(input))
        writes.addAndAwait {
            db.withTransaction {
                checkUsable(backup)
                clear()
                write(backup)
            }
        }
    }

    private suspend fun checkUsable(backup: Backup) {
        val bundledIds = db.exerciseDao().all().filterNot { it.isCustom }.map { it.id }.toSet()
        backup.problem(bundledIds)?.let { throw BackupFormatException("This backup cannot be restored: $it.") }
    }

    private fun textOf(input: InputStream): String = try {
        input.readBytes().decodeToString(throwOnInvalidSequence = true)
    } catch (e: CharacterCodingException) {
        throw BackupFormatException("This file is not a backup: it is not text.", e)
    }

    private suspend fun read(): Backup {
        val exercises = db.exerciseDao().all()
        return Backup(
            createdAtMs = clock(),
            exercises = exercises.filter { it.isCustom }.map { it.toBackup() },
            exerciseSettings = exercises.filter { it.hasSettings() }.map {
                BackupExerciseSettings(it.id, it.settingsNote, it.restSec, it.archived)
            },
            routines = db.routineDao().all().map { routine ->
                val items = db.routineDao().exercises(routine.id)
                BackupRoutine(routine.id, routine.name, items.map { BackupRoutineExercise(it.exerciseId, it.targetSets) })
            },
            workouts = WorkoutRepository(db).all().map { it.toBackup() },
            measurements = db.measurementDao().all().map { BackupMeasurement(it.atMs, it.metric, it.value) },
            meta = db.metaDao().all().associate { it.key to it.value },
        )
    }

    /** Workouts and routines first, because they point at exercises. */
    private suspend fun clear() {
        db.workoutDao().deleteAll()
        db.routineDao().deleteAll()
        db.exerciseDao().deleteCustom()
        db.exerciseDao().resetSettings()
        db.measurementDao().deleteAll()
    }

    private suspend fun write(backup: Backup): RestoreResult {
        db.exerciseDao().insertOrIgnore(backup.exercises.map { it.toEntity() })
        backup.exerciseSettings.forEach {
            db.exerciseDao().setSettings(it.exerciseId, it.settingsNote, it.restSec, it.archived)
        }
        val routineIds = backup.routines.withIndex().associate { (index, routine) -> routine.id to insert(routine, index) }
        backup.workouts.forEach { insert(it, routineIds) }
        backup.measurements.forEach { db.measurementDao().upsert(it.atMs, it.metric, it.value) }
        backup.meta.filterKeys { it in RESTORED_META_KEYS }
            .forEach { (key, value) -> db.metaDao().put(MetaEntity(key, value)) }
        return RestoreResult(
            customExercises = backup.exercises.size,
            routines = backup.routines.size,
            workouts = backup.workouts.size,
            sets = backup.setCount(),
            measurements = backup.measurements.size,
        )
    }

    private suspend fun insert(routine: BackupRoutine, position: Int): Long {
        val id = db.routineDao().insert(RoutineEntity(name = routine.name, position = position))
        db.routineDao().insertExercises(
            routine.exercises.mapIndexed { index, item ->
                RoutineExerciseEntity(
                    routineId = id,
                    exerciseId = item.exerciseId,
                    position = index,
                    targetSets = item.targetSets,
                )
            },
        )
        return id
    }

    private suspend fun insert(workout: BackupWorkout, routineIds: Map<Long, Long>) {
        val workoutId = db.workoutDao().insert(
            WorkoutEntity(
                title = workout.title,
                startedAtMs = workout.startedAtMs,
                endedAtMs = workout.endedAtMs,
                note = workout.note,
                status = WorkoutStatus.valueOf(workout.status.name),
                routineId = workout.routineId?.let(routineIds::getValue),
                source = WorkoutSource.valueOf(workout.source.name),
                importKey = workout.importKey,
            ),
        )
        workout.exercises.forEachIndexed { index, exercise ->
            val entryId = db.workoutDao().insertExercise(
                WorkoutExerciseEntity(
                    workoutId = workoutId,
                    exerciseId = exercise.exerciseId,
                    position = index,
                    note = exercise.note,
                ),
            )
            db.workoutDao().insertSets(exercise.sets.mapIndexed { setIndex, set -> set.toEntity(entryId, setIndex) })
        }
    }

    /** Why the database could not hold this backup, or null if it can. */
    private fun Backup.problem(bundledIds: Set<String>): String? {
        val customIds = exercises.map { it.id }
        val knownIds = bundledIds + customIds
        val routineIds = routines.map { it.id }
        val usedIds = exerciseSettings.map { it.exerciseId } +
            routines.flatMap { it.exercises }.map { it.exerciseId } +
            workouts.flatMap { it.exercises }.map { it.exerciseId }
        val unknownIds = usedIds.toSet() - knownIds
        val bundledTwice = customIds.filter { it in bundledIds }
        val unknownRoutine = workouts.firstNotNullOfOrNull { workout -> workout.routineId?.takeIf { it !in routineIds } }
        return when {
            unknownIds.isNotEmpty() -> "it uses exercises that this app does not have: ${unknownIds.joinToString()}"
            bundledTwice.isNotEmpty() -> "its own exercises are also in the app's library: ${bundledTwice.joinToString()}"
            repeated(customIds) != null -> "the exercise ${repeated(customIds)} is in it more than once"
            repeated(routineIds) != null -> "two routines in it have the number ${repeated(routineIds)}"
            unknownRoutine != null -> "a workout belongs to routine $unknownRoutine, which is not in it"
            workouts.any { it.status == BackupWorkoutStatus.FINISHED && it.endedAtMs == null } ->
                "a finished workout has no end time"
            workouts.count { it.status == BackupWorkoutStatus.IN_PROGRESS } > 1 ->
                "more than one workout is in progress"
            repeated(workouts.mapNotNull { it.importKey }) != null -> "the same import from Hevy is in it twice"
            repeated(measurements.map { it.metric to it.atMs }) != null ->
                "two measurements of the same kind have the same time"
            else -> null
        }
    }

    private fun Backup.setCount() = workouts.sumOf { workout -> workout.exercises.sumOf { it.sets.size } }

    private fun <T> repeated(items: List<T>): T? =
        items.groupingBy { it }.eachCount().entries.firstOrNull { it.value > 1 }?.key

    private fun ExerciseEntity.hasSettings() = settingsNote.isNotEmpty() || restSec != DEFAULT_REST_SEC || archived

    private fun ExerciseEntity.toBackup() = BackupExercise(id, name, grp, equipment, kind, instructions)

    private fun BackupExercise.toEntity() =
        ExerciseEntity(id, name, group, equipment, kind, instructions, isCustom = true)

    private fun WorkoutWithExercises.toBackup() = BackupWorkout(
        title = workout.title,
        startedAtMs = workout.startedAtMs,
        endedAtMs = workout.endedAtMs,
        note = workout.note,
        status = BackupWorkoutStatus.valueOf(workout.status.name),
        routineId = workout.routineId,
        source = BackupWorkoutSource.valueOf(workout.source.name),
        importKey = workout.importKey,
        exercises = exercises.map { exercise ->
            BackupWorkoutExercise(exercise.entry.exerciseId, exercise.entry.note, exercise.sets.map { it.toBackup() })
        },
    )

    private fun SetEntryEntity.toBackup() = BackupSet(type, weightKg, reps, durationSec, doneAtMs)

    private fun BackupSet.toEntity(entryId: Long, position: Int) = SetEntryEntity(
        workoutExerciseId = entryId,
        position = position,
        type = type,
        weightKg = weightKg,
        reps = reps,
        durationSec = durationSec,
        doneAtMs = doneAtMs,
    )

    private companion object {
        /**
         * The meta entries a restore puts back. None so far: the library version belongs to the
         * installed app, and a running rest timer points at a row whose id the restore changes.
         */
        val RESTORED_META_KEYS = emptySet<String>()
    }
}
