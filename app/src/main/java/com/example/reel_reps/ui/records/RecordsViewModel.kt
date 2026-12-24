package com.example.reel_reps.ui.records

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.reel_reps.AppContainer
import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.data.ExerciseRepository
import com.example.reel_reps.data.WorkoutRepository
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

private const val STOP_AFTER_MS = 5_000L

/**
 * The records of every exercise, computed from the stored sets each time a finished workout, one of
 * its sets or an exercise changes. Nothing is kept from one time to the next.
 */
class RecordsViewModel(
    private val workouts: WorkoutRepository,
    private val exercises: ExerciseRepository,
    private val clock: () -> Long,
) : ViewModel() {
    private val filter = MutableStateFlow<MuscleGroup?>(null)

    /** Null until the database has answered. */
    val state: StateFlow<RecordsUiState?> =
        combine(workouts.observeFinished().map { cards() }, filter, ::recordsUiState)
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), null)

    /** Null shows all groups. */
    fun show(group: MuscleGroup?) {
        filter.value = group
    }

    private suspend fun cards(): List<RecordCard> {
        val history = workouts.exercisesWithHistory().mapNotNull { id ->
            exercises.get(id)?.let { it to workouts.datedSets(id) }
        }
        return recordCards(history, clock(), ZoneId.systemDefault())
    }

    companion object {
        fun factory(container: AppContainer, clock: () -> Long): ViewModelProvider.Factory = viewModelFactory {
            initializer { RecordsViewModel(container.workouts, container.exercises, clock) }
        }
    }
}

/** Everything on record for one exercise, as fresh as in [RecordsViewModel]. */
class ExerciseRecordsViewModel(
    exerciseId: String,
    workouts: WorkoutRepository,
    exercises: ExerciseRepository,
    clock: () -> Long,
) : ViewModel() {
    /** Null until the database has answered. */
    val state: StateFlow<ExerciseRecordsUiState?> = workouts.observeFinished()
        .map {
            exercises.get(exerciseId)?.let { exercise ->
                exerciseRecordsUiState(exercise, workouts.datedSets(exerciseId), clock(), ZoneId.systemDefault())
            }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), null)

    companion object {
        fun factory(container: AppContainer, exerciseId: String, clock: () -> Long): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { ExerciseRecordsViewModel(exerciseId, container.workouts, container.exercises, clock) }
            }
    }
}
