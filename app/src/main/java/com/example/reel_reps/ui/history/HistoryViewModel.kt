package com.example.reel_reps.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.reel_reps.AppContainer
import com.example.reel_reps.data.RoutineRepository
import com.example.reel_reps.data.WorkoutRepository
import com.example.reel_reps.data.WriteQueue
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

private const val STOP_AFTER_MS = 5_000L

/** The finished workouts, newest first. */
class HistoryViewModel(workouts: WorkoutRepository) : ViewModel() {
    /** Null until the database has answered. */
    val rows: StateFlow<List<HistoryRow>?> = workouts.observeFinished()
        .map { all -> ZoneId.systemDefault().let { zone -> all.map { historyRow(it, zone) } } }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), null)

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { HistoryViewModel(container.workouts) }
        }
    }
}

enum class RoutineSaving { NOT_SAVED, SAVING, SAVED }

/** One finished workout. Changes go through [writes] and are made even when the page is gone. */
class WorkoutDetailViewModel(
    private val workoutId: Long,
    private val workouts: WorkoutRepository,
    private val routines: RoutineRepository,
    private val writes: WriteQueue,
) : ViewModel() {
    private val _saving = MutableStateFlow(RoutineSaving.NOT_SAVED)
    val saving: StateFlow<RoutineSaving> = _saving.asStateFlow()

    /** Null until the database has answered, and once the workout is deleted. */
    val state: StateFlow<WorkoutDetailUiState?> =
        combine(workouts.observeFinished(), routines.observeAll()) { all, routines ->
            val summary = all.find { it.id == workoutId }
            val workout = summary?.let { workouts.get(workoutId) }
            val routineNames = routines.map { it.routine.name }
            if (workout == null) null else workoutDetailUiState(summary, workout, routineNames, ZoneId.systemDefault())
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), null)

    /** Once per visit: a second request while or after the first one does nothing. */
    fun saveAsRoutine(name: String) {
        if (!_saving.compareAndSet(RoutineSaving.NOT_SAVED, RoutineSaving.SAVING)) return
        writes.add {
            var saved = false
            try {
                routines.createFromWorkout(workoutId, name)
                saved = true
            } finally {
                _saving.value = if (saved) RoutineSaving.SAVED else RoutineSaving.NOT_SAVED
            }
        }
    }

    fun delete() = writes.add { workouts.delete(workoutId) }

    companion object {
        fun factory(container: AppContainer, workoutId: Long): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                WorkoutDetailViewModel(workoutId, container.workouts, container.routines, container.workoutWrites)
            }
        }
    }
}
