package com.example.reel_reps.ui.tank

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.reel_reps.AppContainer
import com.example.reel_reps.data.game.TankRepository

/** Chooses the fish for one [place] of the tank. */
class TankPickerViewModel(private val tank: TankRepository, private val place: Int) : ViewModel() {
    companion object {
        fun factory(container: AppContainer, place: Int): ViewModelProvider.Factory = viewModelFactory {
            initializer { TankPickerViewModel(container.tank, place) }
        }
    }
}
