package com.example.reel_reps.data

import androidx.room.withTransaction
import com.example.reel_reps.core.backup.Backup
import com.example.reel_reps.core.backup.BackupCast
import com.example.reel_reps.core.backup.BackupExercise
import com.example.reel_reps.core.backup.BackupExerciseSettings
import com.example.reel_reps.core.backup.BackupFish
import com.example.reel_reps.core.backup.BackupFormatException
import com.example.reel_reps.core.backup.BackupJson
import com.example.reel_reps.core.backup.BackupMeasurement
import com.example.reel_reps.core.backup.BackupRoutine
import com.example.reel_reps.core.backup.BackupRoutineExercise
import com.example.reel_reps.core.backup.BackupSet
import com.example.reel_reps.core.backup.BackupStepDay
import com.example.reel_reps.core.backup.BackupTankPlace
import com.example.reel_reps.core.backup.BackupWorkout
import com.example.reel_reps.core.backup.BackupWorkoutExercise
import com.example.reel_reps.core.backup.BackupWorkoutSource
import com.example.reel_reps.core.backup.BackupWorkoutStatus
import com.example.reel_reps.data.db.AppDatabase
import com.example.reel_reps.data.db.DEFAULT_REST_SEC
import com.example.reel_reps.data.db.ExerciseEntity
import com.example.reel_reps.data.db.FishCatchEntity
import com.example.reel_reps.data.db.GameCastEntity
import com.example.reel_reps.data.db.GameMeta
import com.example.reel_reps.data.db.MetaEntity
import com.example.reel_reps.data.db.RoutineEntity
import com.example.reel_reps.data.db.RoutineExerciseEntity
import com.example.reel_reps.data.db.SetEntryEntity
import com.example.reel_reps.data.db.StepDayEntity
import com.example.reel_reps.data.db.TankPlaceEntity
import com.example.reel_reps.data.db.WorkoutEntity
import com.example.reel_reps.data.db.WorkoutExerciseEntity
import com.example.reel_reps.data.db.WorkoutSource
import com.example.reel_reps.data.db.WorkoutStatus
import com.example.reel_reps.data.db.WorkoutWithExercises
import com.example.reel_reps.data.game.OldTicks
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
    val fish: Int,
    /** Without it, the file is from before the fishing game, and a restore keeps the game as it is. */
    val hasGame: Boolean,
)

/** What the app holds after a restore. */
data class RestoreResult(
    val customExercises: Int,
    val routines: Int,
    val workouts: Int,
    val sets: Int,
    val measurements: Int,
    val fish: Int,
    /** Whether [fish] came from the file. If not, they are the ones that were there before. */
    val hasGame: Boolean,
)

/**
 * Writes everything the owner has entered and caught to one file, and puts such a file back. Both
 * take their turn in [writes], after every change to the workout in progress that was asked for
 * before them.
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
            fish = if (backup.hasGame) backup.casts.count { it.fish != null } else 0,
            hasGame = backup.hasGame,
        )
    }

    /**
     * Replaces everything the owner has entered, the workout in progress included, with what is in
     * the file. The game is replaced too, its dice included, if the file has it; a file from before
     * the game leaves it as it is, but for the casts still waiting, which are withdrawn. Sets
     * that come ticked and without a cast out of a file of either kind are never cast. Throws
     * [BackupFormatException], and changes nothing, if the file cannot be used. All restored rows get
     * new ids, so a change still under way to an old row finds nothing to change.
     */
    suspend fun restore(input: InputStream): RestoreResult = withContext(Dispatchers.IO) {
        val backup = BackupJson.decode(textOf(input))
        writes.addAndAwait {
            db.withTransaction {
                checkUsable(backup)
                clear()
                if (backup.hasGame) clearGame() else db.gameBackupDao().withdrawWaiting()
                write(backup).also { OldTicks(db).remember() }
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
        val workouts = WorkoutRepository(db).all()
        val catches = db.gameBackupDao().catches()
        val casts = db.gameBackupDao().casts()
        val serials = casts.associate { it.id to it.serial }
        val serialsOfCatches = catches.associate { it.id to serials.getValue(it.castId) }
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
            workouts = workouts.map { it.toBackup() },
            measurements = db.measurementDao().all().map { BackupMeasurement(it.atMs, it.metric, it.value) },
            casts = casts.toBackup(workouts, catches),
            stepDays = db.gameBackupDao().stepDays().map {
                BackupStepDay(it.epochDay, it.steps, it.counts, it.castsMade, it.baitEarned, it.xp)
            },
            tank = db.gameBackupDao().tank().map { BackupTankPlace(it.place, serialsOfCatches.getValue(it.catchId)) },
            meta = db.metaDao().all().associate { it.key to it.value } - GameMeta.OLD_TICKS,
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

    /** Without its dice as well: a file from before the first cast has none, and gets new ones. */
    private suspend fun clearGame() {
        db.gameBackupDao().deleteCasts()
        db.gameBackupDao().deleteStepDays()
        GAME_META_KEYS.forEach { db.metaDao().delete(it) }
    }

    private suspend fun write(backup: Backup): RestoreResult {
        db.exerciseDao().insertOrIgnore(backup.exercises.map { it.toEntity() })
        backup.exerciseSettings.forEach {
            db.exerciseDao().setSettings(it.exerciseId, it.settingsNote, it.restSec, it.archived)
        }
        val routineIds = backup.routines.withIndex().associate { (index, routine) -> routine.id to insert(routine, index) }
        val stored = backup.workouts.map { insert(it, routineIds) }
        backup.measurements.forEach { db.measurementDao().upsert(it.atMs, it.metric, it.value) }
        if (backup.hasGame) writeGame(backup, stored)
        return RestoreResult(
            customExercises = backup.exercises.size,
            routines = backup.routines.size,
            workouts = backup.workouts.size,
            sets = backup.setCount(),
            measurements = backup.measurements.size,
            fish = db.gameBackupDao().catchCount(),
            hasGame = backup.hasGame,
        )
    }

    private suspend fun writeGame(backup: Backup, workouts: List<StoredWorkout>) {
        val dao = db.gameBackupDao()
        val casts = backup.casts.sortedBy { it.serial }
        val castIds = dao.insertCasts(casts.map { it.toEntity(workouts) })
        // What counts as a first or a best goes by the order in which the fish were landed.
        val landed = casts.zip(castIds)
            .mapNotNull { (cast, castId) -> cast.fish?.let { Triple(cast.serial, castId, it) } }
            .sortedBy { (_, _, fish) -> fish.order }
        val catchIds = dao.insertCatches(landed.map { (_, castId, fish) -> fish.toEntity(castId) })
        val catchOfCast = landed.map { (serial, _, _) -> serial }.zip(catchIds).toMap()
        dao.insertStepDays(
            backup.stepDays.map { StepDayEntity(it.epochDay, it.steps, it.counts, it.castsMade, it.baitEarned, it.xp) },
        )
        dao.insertTank(backup.tank.map { TankPlaceEntity(it.place, catchOfCast.getValue(it.castSerial)) })
        // Both are whole numbers. Anything else would be of no use to the game.
        backup.meta.filter { (key, value) -> key in GAME_META_KEYS && value.toLongOrNull() != null }
            .forEach { (key, value) -> db.metaDao().put(MetaEntity(key, value)) }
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

    private suspend fun insert(workout: BackupWorkout, routineIds: Map<Long, Long>): StoredWorkout {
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
        val setIds = workout.exercises.mapIndexed { index, exercise ->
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
        return StoredWorkout(workoutId, setIds)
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
            hasGame -> gameProblem()
            else -> null
        }
    }

    /** Only what the database could not hold: an oddity in the game must never keep a backup from being saved. */
    private fun Backup.gameProblem(): String? {
        val setPlaces = casts.filter { it.setIndex != null }.map { Triple(it.workoutIndex, it.exerciseIndex, it.setIndex) }
        val landed = casts.filter { it.fish != null }.map { it.serial }.toSet()
        return when {
            repeated(casts.map { it.serial }) != null -> "two casts in it have the number ${repeated(casts.map { it.serial })}"
            casts.any { !hasPlaceOf(it) } -> "a cast belongs to a set or workout that is not in it"
            repeated(setPlaces) != null -> "two casts in it belong to the same set"
            repeated(stepDays.map { it.epochDay }) != null -> "the steps of a day are in it twice"
            tank.any { it.castSerial !in landed } -> "a place in the aquarium has no fish"
            repeated(tank.map { it.place }) != null -> "two fish have the same place in the aquarium"
            repeated(tank.map { it.castSerial }) != null -> "a fish is in the aquarium twice"
            else -> null
        }
    }

    /** Whether what the cast says it belongs to is there. It may belong to nothing, or to a workout alone. */
    private fun Backup.hasPlaceOf(cast: BackupCast): Boolean {
        val (exerciseIndex, setIndex) = cast.exerciseIndex to cast.setIndex
        val workoutIndex = cast.workoutIndex ?: return exerciseIndex == null && setIndex == null
        val workout = workouts.getOrNull(workoutIndex) ?: return false
        if (exerciseIndex == null || setIndex == null) return exerciseIndex == setIndex
        return setIndex in workout.exercises.getOrNull(exerciseIndex)?.sets.orEmpty().indices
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

    /** By serial number, as the receiver is. [catches] are in the order they were landed. */
    private fun List<GameCastEntity>.toBackup(
        workouts: List<WorkoutWithExercises>,
        catches: List<FishCatchEntity>,
    ): List<BackupCast> {
        val workoutIndices = workouts.withIndex().associate { (index, item) -> item.workout.id to index }
        val setPlaces = buildMap {
            workouts.forEachIndexed { workoutIndex, workout ->
                workout.exercises.forEachIndexed { exerciseIndex, exercise ->
                    exercise.sets.forEachIndexed { setIndex, set ->
                        put(set.id, Triple(workoutIndex, exerciseIndex, setIndex))
                    }
                }
            }
        }
        val fish = catches.withIndex().associate { (index, item) -> item.castId to item.toBackup(order = index + 1) }
        return map { cast ->
            val place = cast.setId?.let(setPlaces::getValue)
            BackupCast(
                serial = cast.serial,
                source = cast.source,
                water = cast.water,
                workoutIndex = place?.first ?: cast.workoutId?.let(workoutIndices::getValue),
                exerciseIndex = place?.second,
                setIndex = place?.third,
                exerciseId = cast.exerciseId,
                epochDay = cast.epochDay,
                atMs = cast.atMs,
                outcome = cast.outcome,
                xp = cast.xp,
                state = cast.state,
                result = cast.result,
                baited = cast.baited,
                landedWater = cast.landedWater,
                speciesId = cast.speciesId,
                sizeRoll = cast.sizeRoll,
                shiny = cast.shiny,
                fish = fish[cast.id],
            )
        }
    }

    private fun BackupCast.toEntity(workouts: List<StoredWorkout>): GameCastEntity {
        val workout = workoutIndex?.let(workouts::get)
        val sets = exerciseIndex?.let { workout?.setIds?.get(it) }
        return GameCastEntity(
            serial = serial,
            source = source,
            water = water,
            setId = setIndex?.let { sets?.get(it) },
            workoutId = workout?.id,
            exerciseId = exerciseId,
            epochDay = epochDay,
            atMs = atMs,
            outcome = outcome,
            xp = xp,
            state = state,
            result = result,
            baited = baited,
            landedWater = landedWater,
            speciesId = speciesId,
            sizeRoll = sizeRoll,
            shiny = shiny,
        )
    }

    private fun FishCatchEntity.toBackup(order: Int) = BackupFish(
        order = order,
        speciesId = speciesId,
        water = water,
        source = source,
        exerciseId = exerciseId,
        lengthMm = lengthMm,
        shiny = shiny,
        trophy = trophy,
        fullRest = fullRest,
        atMs = atMs,
        epochDay = epochDay,
        bestBeforeMm = bestBeforeMm,
        seen = seen,
    )

    private fun BackupFish.toEntity(castId: Long) = FishCatchEntity(
        castId = castId,
        speciesId = speciesId,
        water = water,
        source = source,
        exerciseId = exerciseId,
        lengthMm = lengthMm,
        shiny = shiny,
        trophy = trophy,
        fullRest = fullRest,
        atMs = atMs,
        epochDay = epochDay,
        bestBeforeMm = bestBeforeMm,
        seen = seen,
    )

    /** The new ids of a restored workout, and of the sets of each of its exercises. */
    private class StoredWorkout(val id: Long, val setIds: List<List<Long>>)

    private companion object {
        /**
         * The meta entries that belong to the game, and the only ones a restore puts back: the library
         * version belongs to the installed app, and a running rest timer points at a row whose id the
         * restore changes.
         */
        val GAME_META_KEYS = setOf(GameMeta.SEED, GameMeta.STEPS_SINCE)
    }
}
