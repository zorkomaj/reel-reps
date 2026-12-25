package com.example.reel_reps.ui.workout

import com.example.reel_reps.data.db.GameCastEntity
import com.example.reel_reps.data.game.GameReads
import com.example.reel_reps.data.game.GameWriter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** What a workout in progress asks of the game. Everything but [of] only from within a queued write. */
interface WorkoutCasts {
    /** See [GameWriter.onTicked]. */
    suspend fun onTicked(setId: Long, restWasOver: Boolean)

    /** See [GameWriter.reconcile]. */
    suspend fun reconcile()

    /** See [GameWriter.landWaiting]. */
    suspend fun landWaiting(fullRest: Boolean)

    /** See [GameWriter.rollMissing]. */
    suspend fun rollMissing()

    fun of(workoutId: Long): Flow<List<GameCastEntity>>
}

class GameCasts(private val writer: GameWriter, private val reads: GameReads) : WorkoutCasts {
    override suspend fun onTicked(setId: Long, restWasOver: Boolean) = writer.onTicked(setId, restWasOver)
    override suspend fun reconcile() = writer.reconcile()
    override suspend fun landWaiting(fullRest: Boolean) = writer.landWaiting(fullRest)
    override suspend fun rollMissing() = writer.rollMissing()
    override fun of(workoutId: Long) = reads.castsOf(workoutId)
}

/** A workout without the game. */
object NoCasts : WorkoutCasts {
    override suspend fun onTicked(setId: Long, restWasOver: Boolean) = Unit
    override suspend fun reconcile() = Unit
    override suspend fun landWaiting(fullRest: Boolean) = Unit
    override suspend fun rollMissing() = Unit
    override fun of(workoutId: Long) = flowOf(emptyList<GameCastEntity>())
}
