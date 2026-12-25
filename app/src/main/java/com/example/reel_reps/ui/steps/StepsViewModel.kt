package com.example.reel_reps.ui.steps

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.reel_reps.AppContainer
import com.example.reel_reps.core.game.GameConfig
import com.example.reel_reps.data.game.GameController
import com.example.reel_reps.data.game.GameReads
import com.example.reel_reps.steps.StepLook
import com.example.reel_reps.steps.StepSource
import java.time.LocalDate
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Access to the steps, and what they bring. [settle] pays out what a reading has found. */
class StepsViewModel internal constructor(
    private val steps: StepSource,
    baitLeft: Flow<Int>,
    private val settle: () -> Unit,
    private val today: () -> LocalDate,
) : ViewModel() {
    constructor(steps: StepSource, game: GameReads, controller: GameController) :
        this(steps, game.overview.map { it.bait }, controller::onAppShown, LocalDate::now)

    private val shown = MutableStateFlow<StepsUiState>(StepsUiState.Reading)
    val state: StateFlow<StepsUiState> = shown.asStateFlow()

    /** Null until it is known. */
    val bait: StateFlow<Int?> = baitLeft.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private var refusals = 0
    private var reading: Job? = null

    /** Whenever the page comes to the front: access may have been given or taken elsewhere. */
    fun refresh() {
        reading?.cancel()
        reading = viewModelScope.launch {
            val day = today()
            val look = steps.look(day.minusDays(GameConfig.Default.averageDays - 1L), day)
            if (look is StepLook.Days) settle()
            shown.value = stateOf(look, refusals, day)
        }
    }

    fun tryAgain() {
        shown.value = StepsUiState.Reading
        refresh()
    }

    /** The system has closed its question. It also says no, without showing one, after two refusals. */
    fun onAnswered(granted: Boolean) {
        if (granted) refusals = 0 else refusals++
        refresh()
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { StepsViewModel(container.stepSource, container.gameReads, container.gameController) }
        }
    }
}
