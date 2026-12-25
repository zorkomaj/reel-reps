package com.example.reel_reps.ui.tank

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.reel_reps.AppContainer
import com.example.reel_reps.core.game.TankRules
import com.example.reel_reps.core.sprite.SpriteLook
import com.example.reel_reps.data.game.TankFish
import com.example.reel_reps.data.game.TankRepository
import com.example.reel_reps.data.game.TankState
import com.example.reel_reps.ui.fish.FishImages
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

internal const val STOP_AFTER_MS = 5_000L

/** The aquarium. */
class TankViewModel(tank: TankRepository) : ViewModel() {
    /** Null until the database has answered. */
    val state: StateFlow<TankState?> =
        tank.tank.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), null)

    /** The favourites as they swim, in the order of their places. Null until they are drawn. */
    internal val swimmers: StateFlow<List<Swimmer>?> = state.filterNotNull()
        .map { tank -> tank.fish.map { swimmer(it) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), null)

    private suspend fun swimmer(fish: TankFish): Swimmer {
        val length = TankRules.bodyLength(fish.catch.lengthMm)
        val shiny = fish.catch.shiny
        return Swimmer(
            full = FishImages.raster(fish.species, length, SpriteLook(shiny = shiny)),
            short = FishImages.raster(fish.species, length, SpriteLook(shiny = shiny, shortTail = true)),
            shiny = shiny,
        )
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { TankViewModel(container.tank) }
        }
    }
}
