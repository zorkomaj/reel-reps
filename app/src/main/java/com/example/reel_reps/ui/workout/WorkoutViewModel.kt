package com.example.reel_reps.ui.workout

import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.reel_reps.AppContainer
import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.SetPerf
import com.example.reel_reps.core.logging.SetType
import com.example.reel_reps.core.rest.RestState
import com.example.reel_reps.core.roster.Roster
import com.example.reel_reps.data.ExerciseRepository
import com.example.reel_reps.data.WorkoutRepository
import com.example.reel_reps.data.WriteQueue
import com.example.reel_reps.data.db.GameCastEntity
import com.example.reel_reps.data.db.SetEntryEntity
import com.example.reel_reps.data.db.WorkoutWithExercises
import com.example.reel_reps.rest.RestTimer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * The workout in progress, always as the database has it. Changes go through [writes] in the order
 * they were asked for, and are made even when the screen and this view model are gone. Except for
 * [start], they touch only what is in the workout in progress when their turn comes: after a finish,
 * a late tap must not reach a logged set.
 *
 * The game follows these changes in their own turns of the queue, after they are committed. Nothing that
 * goes wrong there can undo or stop one.
 */
class WorkoutViewModel(
    private val workouts: WorkoutRepository,
    private val exercises: ExerciseRepository,
    private val writes: WriteQueue,
    private val restTimer: RestTimer,
    private val casts: WorkoutCasts = NoCasts,
    roster: suspend () -> Roster = { Roster(emptyList()) },
    private val clock: () -> Long,
) : ViewModel(), SetChanges {
    private val sets = SetWrites(workouts, writes, ::inProgress)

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

    /** By the group of an exercise. Empty until they are drawn. */
    val thumbnails: StateFlow<Map<MuscleGroup, ImageBitmap>> =
        drawnThumbnails(roster).stateIn(viewModelScope, SharingStarted.Lazily, emptyMap())

    private val _restStarts = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** Says so when a tick has started a rest, to whoever is listening at that moment. */
    val restStarts: SharedFlow<Unit> = _restStarts.asSharedFlow()

    init {
        // The query runs again after any change to the workout tables, finished workouts included,
        // so the history read with it is never out of date.
        val withHistory = workouts.observeInProgress().map { workout -> workout?.let { it to historyOf(it) } }
        viewModelScope.launch {
            combine(withHistory, castsInProgress(), sets.askValueSetId) { current, rolled, asked ->
                current?.let { (workout, history) -> workoutUiState(workout, history, asked, rolled) }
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
     * incomplete: [WorkoutUiState.askValueSetId] then names the set. Once the tick is committed nothing
     * that follows from it can fail it.
     */
    fun tick(setId: Long) {
        val now = clock()
        sets.toSet(setId) { set, exercise ->
            when {
                set.doneAtMs != null -> Unit // a second tap keeps the time of the first
                !set.perf(exercise.exercise.kind).canBeTicked() -> sets.askFor(setId)
                workouts.setDone(setId, now) -> {
                    sets.stopAsking(setId)
                    // Of the rest before this one, which the new one takes the place of.
                    val restWasOver = restTimer.state.value?.isOver(now) == true
                    val rests = afterwards("start the rest") {
                        restTimer.start(exercise.exercise.restSec, exercise.entry.id, setId, now)
                    } ?: false
                    if (rests) _restStarts.tryEmit(Unit)
                    cast(set, rests, restWasOver)
                }
            }
        }
    }

    /** Without a rest of its own to wait for, the cast of a set lands at once. A warm-up is no cast. */
    private suspend fun cast(set: SetEntryEntity, rests: Boolean, restWasOver: Boolean) {
        if (set.type == SetType.NORMAL) {
            afterwards("cast") { casts.onTicked(set.id, restWasOver) }
            if (!rests) afterwards("land a cast") { casts.landWaiting(fullRest = false) }
        } else if (rests) {
            // The rest that the cast before was waiting for is no more.
            afterwards("land a cast") { casts.landWaiting(restWasOver) }
        }
    }

    /** Ends the rest that the set's tick started. A rest after another set goes on. */
    fun untick(setId: Long) = sets.toSet(setId) { _, _ ->
        workouts.setDone(setId, null)
        takeBack(setId)
    }

    /** After an un-tick or a removal. The cast goes first: the end of the rest would land it. */
    private suspend fun takeBack(setId: Long) {
        afterwards("take back a cast") { casts.reconcile() }
        afterwards("end the rest") { restTimer.cancelAfter(setId) }
    }

    override val notSaved: StateFlow<Boolean> = sets.notSaved

    override fun notSavedSeen() = sets.notSavedSeen()

    override fun edit(setId: Long, change: (SetPerf) -> SetPerf) = sets.edit(setId, change)

    override fun toggleWarmup(setId: Long) = sets.toggleWarmup(setId) { set ->
        afterwards("take back a cast") { casts.reconcile() }
        // A ticked warm-up had no cast until now.
        if (set.type == SetType.NORMAL && set.doneAtMs != null) afterwards("cast") { casts.rollMissing() }
    }

    // New sets are filled in as of the start of the workout, like the previous values in [state].

    override fun addSet(workoutExerciseId: Long) = sets.toExercise(workoutExerciseId) {
        workouts.addSet(workoutExerciseId, SetType.NORMAL, it.workout.startedAtMs)
    }

    fun addExercise(exerciseId: String) = sets.toWorkout {
        workouts.addExercise(it.workout.id, exerciseId, it.workout.startedAtMs)
    }

    /** Ticked sets stay with the old exercise. */
    fun swap(workoutExerciseId: Long, exerciseId: String) = sets.toExercise(workoutExerciseId) {
        workouts.swapExercise(workoutExerciseId, exerciseId, it.workout.startedAtMs)
    }

    /** Ends the rest that the set's tick started, in the same turn of the queue. */
    override suspend fun removeSet(setId: Long, confirmed: Confirmed?): Removal =
        sets.removeSet(setId, confirmed, keepOne = false, afterRemoval = ::takeBack)

    fun setNote(workoutExerciseId: Long, note: String) = sets.toExercise(workoutExerciseId) {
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
    fun setSettingsNote(exerciseId: String, note: String) = sets.toWorkout { workout ->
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
        afterwards("cast") { casts.rollMissing() }
        afterwards("land a cast") { casts.landWaiting(fullRest = false) }
        val doneSets = workout.exercises.flatMap { it.sets }.count { it.type == SetType.NORMAL && it.doneAtMs != null }
        val ticked = workouts.finish(workout.workout.id, nowMs)
        if (ticked == 0) return FinishResult.NothingDone
        restTimer.cancel()
        return FinishResult.Finished(doneSets, workout.workout.id)
    }

    /** For what follows from a change that is committed: a failure is logged, returns null and goes no further. */
    private suspend fun <T> afterwards(what: String, block: suspend () -> T): T? = try {
        block()
    } catch (e: Exception) {
        currentCoroutineContext().ensureActive()
        Log.e(TAG, "Could not $what", e)
        null
    }

    /** Empty when they cannot be read: the workout is shown without the game then. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun castsInProgress(): Flow<List<GameCastEntity>> =
        workouts.observeInProgress().map { it?.workout?.id }.distinctUntilChanged().flatMapLatest { id ->
            if (id == null) {
                flowOf(emptyList())
            } else {
                casts.of(id).catch {
                    Log.e(TAG, "Could not read the casts", it)
                    emit(emptyList())
                }
            }
        }

    private suspend fun inProgress(): WorkoutWithExercises? = workouts.observeInProgress().first()

    private suspend fun historyOf(workout: WorkoutWithExercises) =
        workout.exercises.map { it.exercise.id }.distinct()
            .associateWith { workouts.history(it, excludingWorkoutId = workout.workout.id) }

    companion object {
        fun factory(container: AppContainer, clock: () -> Long): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                WorkoutViewModel(
                    container.workouts,
                    container.exercises,
                    container.workoutWrites,
                    container.restTimer,
                    GameCasts(container.gameWriter, container.gameReads),
                    container.rosterAssets::roster,
                    clock,
                )
            }
        }
    }
}
