package com.example.reel_reps.ui.workout

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.reel_reps.AppContainer
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.core.logging.SetPerf
import com.example.reel_reps.core.logging.SetType
import com.example.reel_reps.data.ExerciseRepository
import com.example.reel_reps.data.WorkoutRepository
import com.example.reel_reps.data.db.SetEntryEntity
import com.example.reel_reps.data.db.WorkoutWithExercises
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.completeWith
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * The workout in progress, always as the database has it. Writes run in [writeScope], one after the
 * other in the order they were asked for, and go on when the screen and this view model are gone.
 */
class WorkoutViewModel(
    private val workouts: WorkoutRepository,
    private val exercises: ExerciseRepository,
    writeScope: CoroutineScope,
    private val clock: () -> Long,
) : ViewModel() {
    private val writes = Channel<suspend () -> Unit>(Channel.UNLIMITED)
    private val askValueSetId = MutableStateFlow<Long?>(null)

    private val _state = MutableStateFlow<WorkoutUiState?>(null)
    private val _ready = MutableStateFlow(false)

    /** Null when no workout is in progress, and until [ready]. */
    val state: StateFlow<WorkoutUiState?> = _state.asStateFlow()

    /** Whether the database has answered, so that a null [state] really means no workout. */
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    init {
        writeScope.launch { runWrites() }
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
        write { if (inProgress() == null) workouts.start(routineId, title, now) }
    }

    /** Refused when the values are incomplete: [WorkoutUiState.askValueSetId] then names the set. */
    fun tick(setId: Long) {
        val now = clock()
        writeToWorkout { workout ->
            val (set, kind) = workout.findSet(setId) ?: return@writeToWorkout
            when {
                set.doneAtMs != null -> Unit // a second tap keeps the time of the first
                !set.perf(kind).canBeTicked() -> askValueSetId.value = setId
                workouts.setDone(setId, now) -> stopAsking(setId)
            }
        }
    }

    fun untick(setId: Long) = write { workouts.setDone(setId, null) }

    /**
     * Replaces all three values. A done set stays done and must stay loggable: values that could not
     * be ticked are refused like in [tick], and the logged ones are kept.
     */
    fun edit(setId: Long, weightKg: Double?, reps: Int?, durationSec: Int?) = write {
        val found = inProgress()?.findSet(setId)
        if (found != null && found.first.doneAtMs != null &&
            !SetPerf(found.second, weightKg, reps, durationSec).canBeTicked()
        ) {
            askValueSetId.value = setId
        } else {
            workouts.updateSet(setId, weightKg, reps, durationSec)
            stopAsking(setId)
        }
    }

    fun toggleWarmup(setId: Long) = writeToWorkout { workout ->
        when (workout.findSet(setId)?.first?.type) {
            SetType.NORMAL -> workouts.setType(setId, SetType.WARMUP)
            SetType.WARMUP -> workouts.setType(setId, SetType.NORMAL)
            null -> Unit
        }
    }

    // New sets are filled in as of the start of the workout, like the previous values in [state].

    fun addSet(workoutExerciseId: Long) = writeToWorkout {
        workouts.addSet(workoutExerciseId, SetType.NORMAL, it.workout.startedAtMs)
    }

    fun addExercise(exerciseId: String) = writeToWorkout {
        workouts.addExercise(it.workout.id, exerciseId, it.workout.startedAtMs)
    }

    /** Ticked sets stay with the old exercise. */
    fun swap(workoutExerciseId: Long, exerciseId: String) = writeToWorkout {
        workouts.swapExercise(workoutExerciseId, exerciseId, it.workout.startedAtMs)
    }

    fun removeSet(setId: Long) = write { workouts.removeSet(setId) }

    fun removeExercise(workoutExerciseId: Long) = write { workouts.removeExercise(workoutExerciseId) }

    fun setNote(workoutExerciseId: Long, note: String) = write { workouts.setNote(workoutExerciseId, note) }

    /** Belongs to the exercise, so it is there again in the next workout. */
    fun setSettingsNote(exerciseId: String, note: String) = write { exercises.setSettingsNote(exerciseId, note) }

    /** Runs after every write asked for before it, and completes even if the caller is cancelled. */
    suspend fun finish(): FinishResult {
        val now = clock()
        val result = CompletableDeferred<FinishResult>()
        write { result.completeWith(runCatching { finishInProgress(now) }) }
        return result.await()
    }

    fun discard() = writeToWorkout { workouts.discard(it.workout.id) }

    /** What is already waiting is still written. */
    override fun onCleared() {
        writes.close()
    }

    private suspend fun finishInProgress(nowMs: Long): FinishResult {
        val workout = inProgress() ?: return FinishResult.NothingDone
        val doneSets = workout.exercises.flatMap { it.sets }.count { it.type == SetType.NORMAL && it.doneAtMs != null }
        val ticked = workouts.finish(workout.workout.id, nowMs)
        return if (ticked == 0) FinishResult.NothingDone else FinishResult.Finished(doneSets)
    }

    private suspend fun inProgress(): WorkoutWithExercises? = workouts.observeInProgress().first()

    private fun WorkoutWithExercises.findSet(setId: Long): Pair<SetEntryEntity, SetKind>? =
        exercises.firstNotNullOfOrNull { item ->
            item.sets.find { it.id == setId }?.let { it to item.exercise.kind }
        }

    private suspend fun historyOf(workout: WorkoutWithExercises) =
        workout.exercises.map { it.exercise.id }.distinct()
            .associateWith { workouts.history(it, excludingWorkoutId = workout.workout.id) }

    private fun stopAsking(setId: Long) {
        askValueSetId.compareAndSet(setId, null)
    }

    private fun writeToWorkout(block: suspend (WorkoutWithExercises) -> Unit) = write { inProgress()?.let { block(it) } }

    private fun write(block: suspend () -> Unit) {
        writes.trySend(block)
    }

    /** One failed write, such as one to an exercise just removed, must not stop the ones after it. */
    private suspend fun runWrites() {
        for (write in writes) {
            try {
                write()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Could not save a change to the workout", e)
            }
        }
    }

    companion object {
        private const val TAG = "ReelReps"

        fun factory(container: AppContainer, clock: () -> Long): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                WorkoutViewModel(container.workouts, container.exercises, container.applicationScope, clock)
            }
        }
    }
}
