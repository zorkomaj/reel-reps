package com.example.reel_reps.ui.workout

import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.reel_reps.AppContainer
import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.SetPerf
import com.example.reel_reps.core.roster.Roster
import com.example.reel_reps.data.WorkoutRepository
import com.example.reel_reps.data.WriteQueue
import com.example.reel_reps.data.db.WorkoutStatus
import com.example.reel_reps.data.db.WorkoutWithExercises
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

private const val STOP_AFTER_MS = 5_000L

/** [workout] and when it ended. */
data class EditWorkoutUiState(val workout: WorkoutUiState, val endedAtMs: Long)

/**
 * The edit mode of one finished workout. Every change is saved at once through [writes], and is made even
 * when the page is gone. It knows no rest and no other workout, so one in progress is out of its reach.
 */
class EditWorkoutViewModel(
    private val workoutId: Long,
    private val workouts: WorkoutRepository,
    writes: WriteQueue,
    roster: suspend () -> Roster = { Roster(emptyList()) },
) : ViewModel(), SetChanges {
    private val sets = SetWrites(workouts, writes) { workouts.get(workoutId)?.takeIf(::isFinished) }

    /** Null until the database has answered, and once the workout is deleted. */
    val state: StateFlow<EditWorkoutUiState?> = combine(
        workouts.observe(workoutId).map { workout -> workout?.takeIf(::isFinished)?.let { it to historyOf(it) } },
        sets.askValueSetId,
    ) { current, asked ->
        current?.let { (workout, history) ->
            val endedAtMs = workout.workout.endedAtMs ?: workout.workout.startedAtMs
            EditWorkoutUiState(finishedWorkoutUiState(workout, history, asked), endedAtMs)
        }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), null)

    /** By the group of an exercise. Empty until they are drawn. */
    val thumbnails: StateFlow<Map<MuscleGroup, ImageBitmap>> =
        drawnThumbnails(roster).stateIn(viewModelScope, SharingStarted.Lazily, emptyMap())

    override val notSaved: StateFlow<Boolean> = sets.notSaved

    override fun notSavedSeen() = sets.notSavedSeen()

    override fun edit(setId: Long, change: (SetPerf) -> SetPerf) = sets.edit(setId, change)

    override fun toggleWarmup(setId: Long) = sets.toggleWarmup(setId)

    override fun addSet(workoutExerciseId: Long) =
        sets.toExercise(workoutExerciseId) { workouts.addDoneSet(workoutExerciseId) }

    override suspend fun removeSet(setId: Long, confirmed: Confirmed?): Removal =
        sets.removeSet(setId, confirmed, keepOne = true)

    private fun isFinished(workout: WorkoutWithExercises) = workout.workout.status == WorkoutStatus.FINISHED

    private suspend fun historyOf(workout: WorkoutWithExercises) =
        workout.exercises.map { it.exercise.id }.distinct()
            .associateWith { workouts.history(it, excludingWorkoutId = workoutId) }

    companion object {
        fun factory(container: AppContainer, workoutId: Long): ViewModelProvider.Factory = viewModelFactory {
            initializer { EditWorkoutViewModel(workoutId, container.workouts, container.workoutWrites, container.rosterAssets::roster) }
        }
    }
}
