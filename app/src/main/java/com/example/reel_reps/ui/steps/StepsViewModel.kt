package com.example.reel_reps.ui.steps

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.reel_reps.AppContainer
import com.example.reel_reps.data.game.GameController
import com.example.reel_reps.data.game.GameReads
import com.example.reel_reps.steps.StepSource

/** Access to the steps, and what they bring. */
class StepsViewModel(private val steps: StepSource, private val game: GameReads, private val controller: GameController) : ViewModel() {
    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { StepsViewModel(container.stepSource, container.gameReads, container.gameController) }
        }
    }
}
