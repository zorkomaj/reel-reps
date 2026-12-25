package com.example.reel_reps.data.game

import com.example.reel_reps.core.roster.Roster
import com.example.reel_reps.data.WorkoutRepository
import com.example.reel_reps.data.db.AppDatabase
import java.time.ZoneId

/** Rolls, lands and withdraws casts. Every function only from within a queued write. */
class GameWriter(
    private val db: AppDatabase,
    private val workouts: WorkoutRepository,
    private val roster: suspend () -> Roster,
    private val clock: () -> Long,
    private val zone: () -> ZoneId,
) {
    /** After the tick of [setId] is committed: lands what is still waiting, then rolls. */
    suspend fun onTicked(setId: Long, restWasOver: Boolean) = Unit

    /** WAITING <-> WITHDRAWN by what the sets are now. Call it after an un-tick, a change of kind and a removal. */
    suspend fun reconcile() = Unit

    suspend fun landWaiting(fullRest: Boolean) = Unit

    /** Rolls the done normal sets of the workout in progress that have no cast. */
    suspend fun rollMissing() = Unit

    /** Stores the days, and rolls and lands their casts, whose sizes have no rest bonus. */
    suspend fun settleSteps(read: Map<Long, Int>) = Unit

    suspend fun markSeen(catchIds: List<Long>) = Unit
}
