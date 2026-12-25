package com.example.reel_reps.ui.reveal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.reel_reps.AppContainer
import com.example.reel_reps.core.roster.Roster
import com.example.reel_reps.data.WriteQueue
import com.example.reel_reps.data.db.FishCatchEntity
import com.example.reel_reps.data.game.RevealedFish
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * One for both reveals. The database is the queue: what was not closed comes up again after a restart.
 * [strangers] are the unseen catches that cannot be shown: they are marked as seen without a reveal.
 */
class RevealViewModel(
    unseen: Flow<List<RevealedFish>>,
    strangers: Flow<List<FishCatchEntity>>,
    workoutInProgress: Flow<Boolean>,
    private val writes: WriteQueue,
    private val markSeen: suspend (List<Long>) -> Unit,
    private val warn: (String, Throwable?) -> Unit = ::logWarning,
) : ViewModel() {
    private val queue = MutableStateFlow(RevealQueue())

    /** Null if there is nothing to show, or the database has not answered yet. */
    val next: StateFlow<Reveal?> = combine(queue, workoutInProgress) { queue, inProgress -> queue.next(inProgress) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        viewModelScope.launch {
            unseen.triedAgain("the unseen catches", warn).collect { fish -> queue.update { it.told(fish) } }
        }
        viewModelScope.launch { strangers.triedAgain("the unknown catches", warn).collect { skip(it) } }
    }

    private fun skip(strangers: List<FishCatchEntity>) {
        if (strangers.isEmpty()) return
        warn("No reveal for ${strangers.map { it.speciesId }.distinct()}: not in the roster", null)
        writes.add { markSeen(strangers.map { it.id }) }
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
                    strangers = strangersIn(container),
                    workoutInProgress = container.workouts.observeInProgress().map { it != null }.distinctUntilChanged(),
                    writes = container.workoutWrites,
                    markSeen = { container.gameWriter.markSeen(it) },
                )
            }
        }
    }
}

/** What `GameReads.unseen` leaves out. */
private fun strangersIn(container: AppContainer): Flow<List<FishCatchEntity>> = flow {
    val roster = container.rosterAssets.roster()
    emitAll(container.database.gameReadDao().observeUnseen().map { rows -> strangersOf(roster, rows.map { it.fish }) })
}.distinctUntilChanged().flowOn(Dispatchers.Default)

internal fun strangersOf(roster: Roster, catches: List<FishCatchEntity>): List<FishCatchEntity> =
    catches.filter { roster.byId(it.speciesId) == null }
