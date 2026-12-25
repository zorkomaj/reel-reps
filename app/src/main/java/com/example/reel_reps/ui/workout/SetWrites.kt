package com.example.reel_reps.ui.workout

import com.example.reel_reps.core.logging.SetPerf
import com.example.reel_reps.core.logging.SetType
import com.example.reel_reps.data.WorkoutRepository
import com.example.reel_reps.data.WriteQueue
import com.example.reel_reps.data.db.SetEntryEntity
import com.example.reel_reps.data.db.WorkoutExerciseWithSets
import com.example.reel_reps.data.db.WorkoutWithExercises
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** What the cards of a workout offer for its sets, whether it is in progress or finished. */
interface SetChanges {
    /**
     * Replaces all three values. A done set stays done and keeps what it needs: an edit that would take
     * that away is refused, and [WorkoutUiState.askValueSetId] then names the set.
     */
    fun edit(setId: Long, weightKg: Double?, reps: Int?, durationSec: Int?)

    fun toggleWarmup(setId: Long)

    fun addSet(workoutExerciseId: Long)

    /**
     * Removes a set, or with [Confirmed.Exercise] the exercise it is the last set of. Decided when its
     * turn comes, by what the database holds then: a tick made just before counts, and nothing that
     * needs a question goes unless [confirmed] is the answer to that very question.
     */
    suspend fun removeSet(setId: Long, confirmed: Confirmed? = null): Removal
}

/**
 * Changes to one workout, made in [writes] in the order they were asked for. [current] looks the workout
 * up when the turn of a change comes; what is not in it is left alone, and without it nothing changes.
 */
internal class SetWrites(
    private val workouts: WorkoutRepository,
    private val writes: WriteQueue,
    private val current: suspend () -> WorkoutWithExercises?,
) {
    private val _askValueSetId = MutableStateFlow<Long?>(null)

    /** See [WorkoutUiState.askValueSetId]. */
    val askValueSetId: StateFlow<Long?> = _askValueSetId.asStateFlow()

    fun askFor(setId: Long) {
        _askValueSetId.value = setId
    }

    fun stopAsking(setId: Long) {
        _askValueSetId.compareAndSet(setId, null)
    }

    fun edit(setId: Long, weightKg: Double?, reps: Int?, durationSec: Int?) = toSet(setId) { set, exercise ->
        val kind = exercise.exercise.kind
        if (set.doneAtMs != null && !set.perf(kind).mayBecome(SetPerf(kind, weightKg, reps, durationSec))) {
            askFor(setId)
        } else {
            workouts.updateSet(setId, weightKg, reps, durationSec)
            stopAsking(setId)
        }
    }

    fun toggleWarmup(setId: Long) = toSet(setId) { set, _ ->
        workouts.setType(setId, if (set.type == SetType.WARMUP) SetType.NORMAL else SetType.WARMUP)
    }

    /**
     * See [SetChanges.removeSet]. With [keepOne] the workout's only set stays. [afterRemoval] belongs to the
     * removal: it is run in the same turn, so it is not lost when the caller is cancelled.
     */
    suspend fun removeSet(
        setId: Long,
        confirmed: Confirmed?,
        keepOne: Boolean,
        afterRemoval: suspend (setId: Long) -> Unit = {},
    ): Removal = writes.addAndAwait {
        val workout = current()
        val exercise = workout?.exercises?.find { item -> item.sets.any { it.id == setId } }
            ?: return@addAndAwait Removal.Removed
        if (keepOne && workout.exercises.sumOf { it.sets.size } == 1) return@addAndAwait Removal.LastOfWorkout
        val loggedSets = exercise.sets.count { it.doneAtMs != null }
        val needed = when {
            exercise.sets.size == 1 -> Confirmed.Exercise(loggedSets)
            exercise.sets.first { it.id == setId }.doneAtMs != null -> Confirmed.LoggedSet
            else -> null
        }
        when {
            confirmed != needed -> when (needed) {
                null -> Removal.Changed
                Confirmed.LoggedSet -> Removal.AskAboutLoggedSet
                is Confirmed.Exercise -> Removal.AskAboutExercise
            }
            needed is Confirmed.Exercise -> {
                workouts.removeExercise(exercise.entry.id)
                afterRemoval(setId)
                Removal.Removed
            }
            else -> {
                workouts.removeSet(setId)
                afterRemoval(setId)
                Removal.Removed
            }
        }
    }

    fun toWorkout(block: suspend (WorkoutWithExercises) -> Unit) = writes.add { current()?.let { block(it) } }

    fun toExercise(workoutExerciseId: Long, block: suspend (WorkoutWithExercises) -> Unit) =
        toWorkout { workout -> if (workout.exercises.any { it.entry.id == workoutExerciseId }) block(workout) }

    fun toSet(setId: Long, block: suspend (SetEntryEntity, WorkoutExerciseWithSets) -> Unit) = toWorkout { workout ->
        val exercise = workout.exercises.find { item -> item.sets.any { it.id == setId } }
        if (exercise != null) block(exercise.sets.first { it.id == setId }, exercise)
    }
}
