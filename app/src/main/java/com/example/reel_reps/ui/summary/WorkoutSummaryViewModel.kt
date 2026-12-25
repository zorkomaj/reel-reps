package com.example.reel_reps.ui.summary

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.reel_reps.AppContainer
import com.example.reel_reps.data.WorkoutRepository
import com.example.reel_reps.data.db.GameCastEntity
import com.example.reel_reps.data.db.WorkoutSummary
import com.example.reel_reps.data.game.GameOverview
import com.example.reel_reps.data.game.GameReads
import com.example.reel_reps.data.game.RevealedFish
import com.example.reel_reps.ui.reveal.logWarning
import com.example.reel_reps.ui.reveal.orNull
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn

private const val STOP_AFTER_MS = 5_000L

/** A calendar week, and a day for the hour that a clock change adds to it. */
private const val AROUND_MS = 8 * 24 * 60 * 60 * 1_000L

/** What a workout that has just been finished brought. */
class WorkoutSummaryViewModel(
    private val workouts: WorkoutRepository,
    private val game: GameReads,
    private val workoutId: Long,
    private val warn: (String, Throwable?) -> Unit = ::logWarning,
) : ViewModel() {
    private class GameAnswer(val weekCasts: List<GameCastEntity>, val catches: List<RevealedFish>, val overview: GameOverview)

    /** Null until the database has answered. */
    val state: StateFlow<SummaryUiState?> =
        combine(workouts.observeFinished(), workouts.observe(workoutId), gameAnswers()) { all, workout, answer ->
            val summary = all.find { it.id == workoutId }
            if (summary == null || workout == null) return@combine SummaryUiState.Gone
            val zone = ZoneId.systemDefault()
            val brought = answer?.let {
                orNull("work out what the workout brought", warn) {
                    brought(workout, it.weekCasts, it.catches, it.overview.waters, LocalDate.now(zone).toEpochDay())
                }
            }
            finishedUiState(summary, workout, brought, zone)
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), null)

    /** Null at first, so that the figures do not wait for the game, and for good if it cannot be read. */
    private fun gameAnswers(): Flow<GameAnswer?> =
        combine<_, _, _, GameAnswer?>(weekCasts(), game.catchesOf(workoutId), game.overview, ::GameAnswer)
            .onStart { emit(null) }
            .untilItFails("the game for the summary", warn)

    /** The casts of this workout and of those in the week before or after it. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun weekCasts(): Flow<List<GameCastEntity>> = workouts.observeFinished()
        .map { it.around(workoutId) }
        .distinctUntilChanged()
        .flatMapLatest { ids -> combine(ids.map(game::castsOf)) { casts -> casts.flatMap { it } } }

    companion object {
        fun factory(container: AppContainer, workoutId: Long): ViewModelProvider.Factory = viewModelFactory {
            initializer { WorkoutSummaryViewModel(container.workouts, container.gameReads, workoutId) }
        }
    }
}

/** Ends when [what] cannot be read, which is logged once. What was read before stays. */
internal fun <T> Flow<T>.untilItFails(what: String, warn: (String, Throwable?) -> Unit): Flow<T> = catch { cause ->
    if (cause !is Exception || cause is CancellationException) throw cause
    warn("Could not read $what", cause)
}

/** Never empty: [workoutId] is always among them. */
internal fun List<WorkoutSummary>.around(workoutId: Long): Set<Long> {
    val own = find { it.id == workoutId } ?: return setOf(workoutId)
    return filter { it.startedAtMs in own.startedAtMs - AROUND_MS..own.startedAtMs + AROUND_MS }.mapTo(mutableSetOf()) { it.id }
}
