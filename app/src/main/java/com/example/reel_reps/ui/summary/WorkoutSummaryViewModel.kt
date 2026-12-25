package com.example.reel_reps.ui.summary

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.reel_reps.AppContainer
import com.example.reel_reps.data.WorkoutRepository
import com.example.reel_reps.data.game.GameReads

/** What a workout that has just been finished brought. */
class WorkoutSummaryViewModel(private val workouts: WorkoutRepository, private val game: GameReads, private val workoutId: Long) : ViewModel() {
    companion object {
        fun factory(container: AppContainer, workoutId: Long): ViewModelProvider.Factory = viewModelFactory {
            initializer { WorkoutSummaryViewModel(container.workouts, container.gameReads, workoutId) }
        }
    }
}
