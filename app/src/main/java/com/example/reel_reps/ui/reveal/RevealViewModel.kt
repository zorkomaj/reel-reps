package com.example.reel_reps.ui.reveal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.reel_reps.AppContainer
import com.example.reel_reps.data.WriteQueue
import com.example.reel_reps.data.game.RevealedFish
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** One for both reveals. The database is the queue: what was not closed comes up again after a restart. */
class RevealViewModel(
    unseen: Flow<List<RevealedFish>>,
    workoutInProgress: Flow<Boolean>,
    private val writes: WriteQueue,
    private val markSeen: suspend (List<Long>) -> Unit,
) : ViewModel() {
    private val queue = MutableStateFlow(RevealQueue())

    /** Null if there is nothing to show, or the database has not answered yet. */
    val next: StateFlow<Reveal?> = combine(queue, workoutInProgress) { queue, inProgress -> queue.next(inProgress) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        viewModelScope.launch { unseen.collect { fish -> queue.update { it.told(fish) } } }
    }

    /** Its reveal is over. */
    fun close(fish: List<RevealedFish>) {
        val ids = fish.map { it.catch.id }
        queue.update { it.close(ids) }
        writes.add { markSeen(ids) }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                RevealViewModel(
                    unseen = container.gameReads.unseen,
                    workoutInProgress = container.workouts.observeInProgress().map { it != null }.distinctUntilChanged(),
                    writes = container.workoutWrites,
                    markSeen = { container.gameWriter.markSeen(it) },
                )
            }
        }
    }
}
