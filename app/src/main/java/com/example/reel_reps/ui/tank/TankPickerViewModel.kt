package com.example.reel_reps.ui.tank

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.reel_reps.AppContainer
import com.example.reel_reps.core.game.Water
import com.example.reel_reps.data.game.TankRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Chooses the fish for one [place] of the tank. */
class TankPickerViewModel(private val tank: TankRepository, private val place: Int) : ViewModel() {
    private val water = MutableStateFlow<Water?>(null)
    private val swapping = MutableStateFlow(false)

    /** Null until the database has answered. */
    internal val state: StateFlow<PickerUiState?> =
        combine(tank.tank, tank.candidates(), water, swapping) { state, candidates, water, swapping ->
            pickerUiState(state, candidates, place, water, swapping)
        }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), null)

    /** Null shows the catches of all waters. */
    fun show(water: Water?) {
        this.water.value = water
    }

    /** Shows what the fish in the place can be swapped for. */
    fun swap() {
        swapping.value = true
    }

    fun put(catchId: Long) = save { tank.put(place, catchId) }

    fun takeOut() = save { tank.remove(place) }

    /** In the queue before this returns, so that it is saved even if the page closes right after. */
    private fun save(write: suspend () -> Unit) {
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                write()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("ReelReps", "Could not change the tank", e)
            }
        }
    }

    companion object {
        fun factory(container: AppContainer, place: Int): ViewModelProvider.Factory = viewModelFactory {
            initializer { TankPickerViewModel(container.tank, place) }
        }
    }
}
