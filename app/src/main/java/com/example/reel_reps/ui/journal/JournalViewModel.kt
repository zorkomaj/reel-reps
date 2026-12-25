package com.example.reel_reps.ui.journal

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.reel_reps.AppContainer
import com.example.reel_reps.core.game.Water
import com.example.reel_reps.data.game.GameReads
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

/** Not "water": the handle also holds the arguments of the route, and there that is null unless a water was asked for. */
private const val CHOSEN_WATER = "chosenWater"
internal const val STOP_AFTER_MS = 5_000L

/** The journal, opened at [startWith]. The water chosen since then outlives a visit to a fish, and the process. */
class JournalViewModel(
    private val game: GameReads,
    startWith: Water,
    private val saved: SavedStateHandle = SavedStateHandle(),
) : ViewModel() {
    /** Null until the database has answered. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<JournalUiState?> = saved.getStateFlow<String?>(CHOSEN_WATER, startWith.name)
        .flatMapLatest { name ->
            val water = Water.entries.find { it.name == name } ?: firstOpenWater()
            combine(game.overview, game.journal(water)) { overview, slots -> journalUiState(overview, water, slots) }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), null)

    fun show(water: Water) {
        saved[CHOSEN_WATER] = water.name
    }

    /** For when the kept name is none that this version of the app knows. */
    private suspend fun firstOpenWater(): Water =
        game.overview.first().waters.firstOrNull { it.open }?.water ?: Water.COAST

    companion object {
        fun factory(container: AppContainer, startWith: Water = Water.COAST): ViewModelProvider.Factory = viewModelFactory {
            initializer { JournalViewModel(container.gameReads, startWith, createSavedStateHandle()) }
        }
    }
}
