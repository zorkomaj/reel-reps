package com.example.reel_reps.data

import androidx.room.withTransaction
import com.example.reel_reps.core.logging.DatedSet
import com.example.reel_reps.core.logging.LoggedSet
import com.example.reel_reps.core.logging.Reference
import com.example.reel_reps.core.logging.Session
import com.example.reel_reps.core.logging.SetPerf
import com.example.reel_reps.core.logging.SetType
import com.example.reel_reps.data.db.AppDatabase
import com.example.reel_reps.data.db.DoneSetRow
import com.example.reel_reps.data.db.SetEntryEntity
import com.example.reel_reps.data.db.WorkoutEntity
import com.example.reel_reps.data.db.WorkoutExerciseEntity
import com.example.reel_reps.data.db.WorkoutStatus
import com.example.reel_reps.data.db.WorkoutSummary
import com.example.reel_reps.data.db.WorkoutWithExercises
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Workouts, the one in progress included. Every write is committed before its function returns, and
 * a write of several rows happens completely or not at all, so the app can be killed at any moment.
 */
class WorkoutRepository(private val db: AppDatabase) {
    private val dao = db.workoutDao()

    fun observeInProgress(): Flow<WorkoutWithExercises?> = dao.observeInProgress().map { it?.sorted() }

    /** Newest first. */
    fun observeFinished(): Flow<List<WorkoutSummary>> = dao.observeFinished()

    suspend fun get(workoutId: Long): WorkoutWithExercises? = dao.get(workoutId)?.sorted()

    /** Null once the workout is deleted. */
    fun observe(workoutId: Long): Flow<WorkoutWithExercises?> = dao.observe(workoutId).map { it?.sorted() }

    /** Every workout, the one in progress included, in the order they were added. */
    suspend fun all(): List<WorkoutWithExercises> = dao.all().map { it.sorted() }

    /** Throws [IllegalStateException] if a workout is already in progress. */
    suspend fun start(routineId: Long?, title: String, nowMs: Long): Long = db.withTransaction {
        check(!dao.hasInProgress()) { "A workout is already in progress" }
        val workoutId = dao.insert(WorkoutEntity(title = title, startedAtMs = nowMs, routineId = routineId))
        val planned = routineId?.let { db.routineDao().exercises(it) }.orEmpty()
        planned.forEachIndexed { index, item ->
            insertExercise(workoutId, item.exerciseId, index, item.targetSets, nowMs)
        }
        workoutId
    }

    suspend fun addExercise(workoutId: Long, exerciseId: String, nowMs: Long): Long = db.withTransaction {
        insertExercise(workoutId, exerciseId, dao.nextExercisePosition(workoutId), targetSets = null, nowMs)
    }

    /**
     * Replaces an exercise in its place. If some of its sets are ticked, they stay with it and the
     * new exercise goes directly after it.
     */
    suspend fun swapExercise(workoutExerciseId: Long, newExerciseId: String, nowMs: Long) = db.withTransaction {
        val old = requireExercise(workoutExerciseId)
        dao.deleteUntickedSets(old.id)
        if (dao.sets(old.id).isEmpty()) {
            dao.setExerciseId(old.id, newExerciseId)
            prefill(old.copy(exerciseId = newExerciseId), targetSets = null, nowMs)
        } else {
            dao.shiftExercises(old.workoutId, from = old.position + 1)
            insertExercise(old.workoutId, newExerciseId, old.position + 1, targetSets = null, nowMs)
        }
    }

    suspend fun removeExercise(workoutExerciseId: Long) = dao.deleteExercise(workoutExerciseId)

    /**
     * A normal set goes last and copies the values of the last normal set, or takes the previous
     * ones when there is none: a warm-up weight is not a working weight. A warm-up goes before the
     * first normal set and takes the values of the previous warm-up.
     */
    suspend fun addSet(workoutExerciseId: Long, type: SetType, nowMs: Long): Long = db.withTransaction {
        val entry = requireExercise(workoutExerciseId)
        val sets = dao.sets(entry.id)
        val end = (sets.lastOrNull()?.position ?: -1) + 1
        val set = when (type) {
            SetType.NORMAL -> sets.lastOrNull { it.type == SetType.NORMAL }
                ?.copy(id = 0, position = end, doneAtMs = null)
                ?: newSet(entry.id, end, type, Reference.referenceFor(1, historyBefore(entry), nowMs))
            SetType.WARMUP -> {
                val position = sets.firstOrNull { it.type == SetType.NORMAL }?.position ?: end
                dao.shiftSets(entry.id, from = position)
                newSet(entry.id, position, type, Reference.warmupReference(historyBefore(entry), nowMs))
            }
        }
        dao.insertSets(listOf(set)).single()
    }

    /**
     * For a finished workout: adds a done copy of the exercise's last normal set, or of its last warm-up
     * as a normal set. It is dated like the set it copies, because it was done in that workout, not now.
     */
    suspend fun addDoneSet(workoutExerciseId: Long) = db.withTransaction {
        val sets = dao.sets(workoutExerciseId)
        val copied = sets.lastOrNull { it.type == SetType.NORMAL } ?: sets.lastOrNull()
        if (copied != null) {
            dao.insertSets(listOf(copied.copy(id = 0, position = sets.last().position + 1, type = SetType.NORMAL)))
        }
    }

    /** Returns whether the set still exists. */
    suspend fun updateSet(setId: Long, weightKg: Double?, reps: Int?, durationSec: Int?): Boolean =
        dao.setValues(setId, weightKg, reps, durationSec) > 0

    suspend fun setType(setId: Long, type: SetType) = dao.setType(setId, type)

    /** Null un-ticks the set. Returns whether the set still exists. */
    suspend fun setDone(setId: Long, doneAtMs: Long?): Boolean = dao.setDone(setId, doneAtMs) > 0

    suspend fun removeSet(setId: Long) = dao.deleteSet(setId)

    suspend fun setNote(workoutExerciseId: Long, note: String) = dao.setExerciseNote(workoutExerciseId, note)

    suspend fun setWorkoutNote(workoutId: Long, note: String) = dao.setNote(workoutId, note)

    /**
     * Ends the workout, dropping un-ticked sets and exercises left without sets, and returns the
     * number of done sets, warm-ups included. With none it returns 0 and changes nothing. A workout
     * that is already finished is left as it is.
     */
    suspend fun finish(workoutId: Long, nowMs: Long): Int = db.withTransaction {
        val doneSets = dao.doneSetCount(workoutId)
        if (doneSets > 0 && dao.get(workoutId)?.workout?.status == WorkoutStatus.IN_PROGRESS) {
            dao.deleteUntickedSetsOfWorkout(workoutId)
            dao.deleteEmptyExercises(workoutId)
            renumber(workoutId)
            dao.markFinished(workoutId, nowMs)
        }
        doneSets
    }

    /** Deletes the workout in progress. A finished workout is only removed by [delete]. */
    suspend fun discard(workoutId: Long) = dao.deleteInProgress(workoutId)

    suspend fun delete(workoutId: Long) = dao.delete(workoutId)

    /** The done sets of an exercise, one session per finished workout, newest first. */
    suspend fun history(exerciseId: String, excludingWorkoutId: Long?): List<Session> =
        dao.doneSets(exerciseId, excludingWorkoutId)
            .groupBy { it.workoutId }
            .map { (workoutId, rows) ->
                Session(workoutId, rows.first().endedAtMs, rows.map { LoggedSet(it.type, it.perf()) })
            }

    /** The same sets as [history], each with the time it was ticked. */
    suspend fun datedSets(exerciseId: String): List<DatedSet> =
        dao.doneSets(exerciseId, excludingWorkoutId = null)
            .map { DatedSet(it.workoutId, it.doneAtMs, it.type, it.perf()) }

    suspend fun exercisesWithHistory(): List<String> = dao.exercisesWithHistory()

    private suspend fun requireExercise(id: Long): WorkoutExerciseEntity =
        requireNotNull(dao.getExercise(id)) { "No workout exercise $id" }

    private suspend fun historyBefore(entry: WorkoutExerciseEntity): List<Session> =
        history(entry.exerciseId, excludingWorkoutId = entry.workoutId)

    private suspend fun insertExercise(
        workoutId: Long,
        exerciseId: String,
        position: Int,
        targetSets: Int?,
        nowMs: Long,
    ): Long {
        val entry = WorkoutExerciseEntity(workoutId = workoutId, exerciseId = exerciseId, position = position)
        val id = dao.insertExercise(entry)
        prefill(entry.copy(id = id), targetSets, nowMs)
        return id
    }

    /** Creates the sets of an exercise that has none, with the previous values already filled in. */
    private suspend fun prefill(entry: WorkoutExerciseEntity, targetSets: Int?, nowMs: Long) {
        val history = historyBefore(entry)
        val count = targetSets ?: lastNormalSetCount(history) ?: DEFAULT_SETS
        dao.insertSets(
            List(count) { index ->
                newSet(entry.id, index, SetType.NORMAL, Reference.referenceFor(index + 1, history, nowMs))
            },
        )
    }

    /** From the newest session that has a normal set: one with only warm-ups says nothing. */
    private fun lastNormalSetCount(history: List<Session>): Int? =
        history.map { session -> session.sets.count { it.type == SetType.NORMAL } }.firstOrNull { it > 0 }

    private suspend fun renumber(workoutId: Long) {
        val exercises = dao.get(workoutId)?.sorted()?.exercises.orEmpty()
        exercises.forEachIndexed { exerciseIndex, exercise ->
            dao.setExercisePosition(exercise.entry.id, exerciseIndex)
            exercise.sets.forEachIndexed { setIndex, set -> dao.setSetPosition(set.id, setIndex) }
        }
    }

    private fun newSet(entryId: Long, position: Int, type: SetType, values: SetPerf?) = SetEntryEntity(
        workoutExerciseId = entryId,
        position = position,
        type = type,
        weightKg = values?.weightKg,
        reps = values?.reps,
        durationSec = values?.durationSec,
    )

    private fun DoneSetRow.perf() = SetPerf(kind, weightKg, reps, durationSec)

    private fun WorkoutWithExercises.sorted() = copy(
        exercises = exercises.sortedBy { it.entry.position }
            .map { exercise -> exercise.copy(sets = exercise.sets.sortedBy { it.position }) },
    )

    private companion object {
        const val DEFAULT_SETS = 3
    }
}
