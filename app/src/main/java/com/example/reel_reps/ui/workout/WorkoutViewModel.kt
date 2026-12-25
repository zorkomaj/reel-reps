package com.example.reel_reps.ui.workout

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.reel_reps.AppContainer
import com.example.reel_reps.core.logging.SetPerf
import com.example.reel_reps.core.logging.SetType
import com.example.reel_reps.core.rest.RestState
import com.example.reel_reps.data.ExerciseRepository
import com.example.reel_reps.data.WorkoutRepository
import com.example.reel_reps.data.WriteQueue
import com.example.reel_reps.data.db.SetEntryEntity
import com.example.reel_reps.data.db.WorkoutExerciseWithSets
import com.example.reel_reps.data.db.WorkoutWithExercises
import com.example.reel_reps.rest.RestTimer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * The workout in progress, always as the database has it. Changes go through [writes] in the order
 * they were asked for, and are made even when the screen and this view model are gone. Except for
 * [start], they touch only what is in the workout in progress when their turn comes: after a finish,
 * a late tap must not reach a logged set.
 */
class WorkoutViewModel(
    private val workouts: WorkoutRepository,
    private val exercises: ExerciseRepository,
    private val writes: WriteQueue,
    private val restTimer: RestTimer,
    private val clock: () -> Long,
) : ViewModel() {
    private val askValueSetId = MutableStateFlow<Long?>(null)

    private val _state = MutableStateFlow<WorkoutUiState?>(null)
    private val _ready = MutableStateFlow(false)

    /** Null when no workout is in progress, and until [ready]. */
    val state: StateFlow<WorkoutUiState?> = _state.asStateFlow()

    /** Whether the database has answered, so that a null [state] really means no workout. */
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    /** The rest that is running, or is over and not yet [restSeen]. */
    val rest: StateFlow<RestState?> = restTimer.state

    /** Whether to ask the owner to allow notifications, until [notificationsAnswered]. */
    val askAboutNotifications: StateFlow<Boolean> = restTimer.askAboutNotifications

    private val _restStarts = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** Says so when a tick has started a rest, to whoever is listening at that moment. */
    val restStarts: SharedFlow<Unit> = _restStarts.asSharedFlow()

    init {
        // The query runs again after any change to the workout tables, finished workouts included,
        // so the history read with it is never out of date.
        val withHistory = workouts.observeInProgress().map { workout -> workout?.let { it to historyOf(it) } }
        viewModelScope.launch {
            combine(withHistory, askValueSetId) { current, asked ->
                current?.let { (workout, history) -> workoutUiState(workout, history, asked) }
            }.flowOn(Dispatchers.Default).collect {
                _state.value = it
                _ready.value = true
            }
        }
    }

    /** Does nothing while a workout is in progress. */
    fun start(routineId: Long?, title: String) {
        val now = clock()
        writes.add { if (inProgress() == null) workouts.start(routineId, title, now) }
    }

    /**
     * Starts the rest of the exercise, from the time of the tap. Refused when the values are
     * incomplete: [WorkoutUiState.askValueSetId] then names the set.
     */
    fun tick(setId: Long) {
        val now = clock()
        writeToSet(setId) { set, exercise ->
            when {
                set.doneAtMs != null -> Unit // a second tap keeps the time of the first
                !set.perf(exercise.exercise.kind).canBeTicked() -> askValueSetId.value = setId
                workouts.setDone(setId, now) -> {
                    stopAsking(setId)
                    if (restTimer.start(exercise.exercise.restSec, exercise.entry.id, setId, now)) _restStarts.tryEmit(Unit)
                }
            }
        }
    }

    /** Ends the rest that the set's tick started. A rest after another set goes on. */
    fun untick(setId: Long) = writeToSet(setId) { _, _ ->
        workouts.setDone(setId, null)
        restTimer.cancelAfter(setId)
    }

    /**
     * Replaces all three values. A done set stays done and must stay loggable: values that could not
     * be ticked are refused like in [tick], and the logged ones are kept.
     */
    fun edit(setId: Long, weightKg: Double?, reps: Int?, durationSec: Int?) = writeToSet(setId) { set, exercise ->
        if (set.doneAtMs != null && !SetPerf(exercise.exercise.kind, weightKg, reps, durationSec).canBeTicked()) {
            askValueSetId.value = setId
        } else {
            workouts.updateSet(setId, weightKg, reps, durationSec)
            stopAsking(setId)
        }
    }

    fun toggleWarmup(setId: Long) = writeToSet(setId) { set, _ ->
        workouts.setType(setId, if (set.type == SetType.WARMUP) SetType.NORMAL else SetType.WARMUP)
    }

    // New sets are filled in as of the start of the workout, like the previous values in [state].

    fun addSet(workoutExerciseId: Long) = writeToExercise(workoutExerciseId) {
        workouts.addSet(workoutExerciseId, SetType.NORMAL, it.workout.startedAtMs)
    }

    fun addExercise(exerciseId: String) = writeToWorkout {
        workouts.addExercise(it.workout.id, exerciseId, it.workout.startedAtMs)
    }

    /** Ticked sets stay with the old exercise. */
    fun swap(workoutExerciseId: Long, exerciseId: String) = writeToExercise(workoutExerciseId) {
        workouts.swapExercise(workoutExerciseId, exerciseId, it.workout.startedAtMs)
    }

    /**
     * Removes a set, or with [Confirmed.Exercise] the exercise it is the last set of. Decided when its
     * turn comes, by what the database holds then: a tick made just before counts, and nothing that
     * needs a question goes unless [confirmed] is the answer to that very question. Ends the rest
     * that the set's tick started.
     */
    suspend fun removeSet(setId: Long, confirmed: Confirmed? = null): Removal = writes.addAndAwait {
        val exercise = inProgress()?.exercises?.find { item -> item.sets.any { it.id == setId } }
            ?: return@addAndAwait Removal.Removed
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
                restTimer.cancelAfter(setId)
                Removal.Removed
            }
            else -> {
                workouts.removeSet(setId)
                restTimer.cancelAfter(setId)
                Removal.Removed
            }
        }
    }

    fun setNote(workoutExerciseId: Long, note: String) = writeToExercise(workoutExerciseId) {
        workouts.setNote(workoutExerciseId, note)
    }

    fun nowMs(): Long = clock()

    fun skipRest() = restTimer.skip()

    /** The screen has seen a time before the rest began. */
    fun clockSetBack() = restTimer.clockSetBack()

    /** The screen has shown for a while that [rest] is over. */
    fun restSeen(rest: RestState) = restTimer.seen(rest)

    fun notificationsAnswered() = restTimer.notificationsAnswered()

    /** Belongs to the exercise, so it is there again in the next workout. */
    fun setSettingsNote(exerciseId: String, note: String) = writeToWorkout { workout ->
        if (workout.exercises.any { it.exercise.id == exerciseId }) exercises.setSettingsNote(exerciseId, note)
    }

    /** Ends the rest too. Runs after every write asked for before it, and completes even if the caller is cancelled. */
    suspend fun finish(): FinishResult {
        val now = clock()
        return writes.addAndAwait { finishInProgress(now) }
    }

    /**
     * Deletes the workout in its turn, like [finish]. False if a set is ticked by then: nothing is
     * deleted, because a logged set is never thrown away with a workout that looked empty.
     */
    suspend fun discard(): Boolean = writes.addAndAwait {
        val workout = inProgress()
        val empty = workout == null || workout.exercises.all { exercise -> exercise.sets.all { it.doneAtMs == null } }
        if (empty && workout != null) {
            workouts.discard(workout.workout.id)
            restTimer.cancel()
        }
        empty
    }

    private suspend fun finishInProgress(nowMs: Long): FinishResult {
        val workout = inProgress() ?: return FinishResult.NothingDone
        val doneSets = workout.exercises.flatMap { it.sets }.count { it.type == SetType.NORMAL && it.doneAtMs != null }
        val ticked = workouts.finish(workout.workout.id, nowMs)
        if (ticked == 0) return FinishResult.NothingDone
        restTimer.cancel()
        return FinishResult.Finished(doneSets)
    }

    private suspend fun inProgress(): WorkoutWithExercises? = workouts.observeInProgress().first()

    private suspend fun historyOf(workout: WorkoutWithExercises) =
        workout.exercises.map { it.exercise.id }.distinct()
            .associateWith { workouts.history(it, excludingWorkoutId = workout.workout.id) }

    private fun stopAsking(setId: Long) {
        askValueSetId.compareAndSet(setId, null)
    }

    private fun writeToWorkout(block: suspend (WorkoutWithExercises) -> Unit) =
        writes.add { inProgress()?.let { block(it) } }

    private fun writeToExercise(workoutExerciseId: Long, block: suspend (WorkoutWithExercises) -> Unit) =
        writeToWorkout { workout -> if (workout.exercises.any { it.entry.id == workoutExerciseId }) block(workout) }

    private fun writeToSet(setId: Long, block: suspend (SetEntryEntity, WorkoutExerciseWithSets) -> Unit) =
        writeToWorkout { workout ->
            val exercise = workout.exercises.find { item -> item.sets.any { it.id == setId } }
            if (exercise != null) block(exercise.sets.first { it.id == setId }, exercise)
        }

    companion object {
        fun factory(container: AppContainer, clock: () -> Long): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                WorkoutViewModel(container.workouts, container.exercises, container.workoutWrites, container.restTimer, clock)
            }
        }
    }
}
