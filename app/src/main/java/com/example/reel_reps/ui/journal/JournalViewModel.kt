package com.example.reel_reps.ui.journal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.reel_reps.AppContainer
import com.example.reel_reps.core.game.Water
import com.example.reel_reps.data.game.GameReads

/** The journal, opened at [startWith]. */
class JournalViewModel(private val game: GameReads, private val startWith: Water) : ViewModel() {
    companion object {
        fun factory(container: AppContainer, startWith: Water = Water.COAST): ViewModelProvider.Factory = viewModelFactory {
            initializer { JournalViewModel(container.gameReads, startWith) }
        }
    }
}
