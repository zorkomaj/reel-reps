package com.example.reel_reps.ui.journal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.reel_reps.AppContainer
import com.example.reel_reps.data.game.GameReads

/** One species of the journal. */
class FishPageViewModel(private val game: GameReads, private val speciesId: String) : ViewModel() {
    companion object {
        fun factory(container: AppContainer, speciesId: String): ViewModelProvider.Factory = viewModelFactory {
            initializer { FishPageViewModel(container.gameReads, speciesId) }
        }
    }
}
