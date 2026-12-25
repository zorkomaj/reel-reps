package com.example.reel_reps.ui.today

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.reel_reps.AppContainer
import com.example.reel_reps.data.RoutineRepository
import com.example.reel_reps.data.WorkoutRepository
import com.example.reel_reps.data.game.GameOverview
import com.example.reel_reps.data.game.GameReads
import com.example.reel_reps.ui.reveal.triedAgain
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** The routines to choose from, and which one is chosen. The choice outlives the screen. */
class TodayViewModel(
    routines: RoutineRepository,
    workouts: WorkoutRepository,
    gameReads: GameReads,
    private val saved: SavedStateHandle,
) : ViewModel() {
    /** Null until the database has answered. */
    val state: StateFlow<TodayUiState?> = combine(
        routines.observeAll(),
        saved.getStateFlow(CHOICE, NOT_CHOSEN),
        workouts.observeInProgress().map { it?.workout?.title }.distinctUntilChanged(),
    ) { all, chosen, workoutTitle ->
        todayUiState(all, choiceOf(chosen), workoutTitle)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /**
     * Null until the database has answered. Apart from [state], so that starting a workout never waits
     * for the game, nor fails with it. Followed only while Today is shown.
     */
    val game: StateFlow<GameOverview?> =
        gameReads.overview.triedAgain("the game for Today")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(GAME_KEPT_MS), null)

    /** Null chooses the empty workout. */
    fun select(routineId: Long?) {
        saved[CHOICE] = routineId ?: EMPTY
    }

    /** What a workout started with [routineId] is called. */
    fun titleFor(routineId: Long?): String =
        state.value?.routines?.find { it.id == routineId }?.name ?: "Workout"

    private fun choiceOf(stored: Long): Choice = when (stored) {
        NOT_CHOSEN -> Choice.None
        EMPTY -> Choice.Empty
        else -> Choice.Routine(stored)
    }

    companion object {
        private const val CHOICE = "choice"
        private const val GAME_KEPT_MS = 5_000L

        // The database numbers its rows from 1.
        private const val NOT_CHOSEN = -1L
        private const val EMPTY = 0L

        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                TodayViewModel(container.routines, container.workouts, container.gameReads, createSavedStateHandle())
            }
        }
    }
}
