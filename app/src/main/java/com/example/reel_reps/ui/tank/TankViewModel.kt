package com.example.reel_reps.ui.tank

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.reel_reps.AppContainer
import com.example.reel_reps.data.game.TankRepository

/** The aquarium. */
class TankViewModel(private val tank: TankRepository) : ViewModel() {
    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { TankViewModel(container.tank) }
        }
    }
}
