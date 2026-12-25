package com.example.reel_reps.ui.journal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.reel_reps.AppContainer
import com.example.reel_reps.core.game.Water
import com.example.reel_reps.data.game.GameReads
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

/** The journal's answer. [page] is null for an animal that the roster does not know. */
data class FishAnswer(val page: FishPageUiState?)

/** One species of the journal. */
class FishPageViewModel(game: GameReads, speciesId: String) : ViewModel() {
    /** Null until the database has answered. */
    val state: StateFlow<FishAnswer?> =
        combine(game.fish(speciesId), game.overview) { fish, overview ->
            FishAnswer(fish?.let { fishPageUiState(it, overview.isOpen(Water.HIDDEN), LocalDate.now()) })
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), null)

    companion object {
        fun factory(container: AppContainer, speciesId: String): ViewModelProvider.Factory = viewModelFactory {
            initializer { FishPageViewModel(container.gameReads, speciesId) }
        }
    }
}
