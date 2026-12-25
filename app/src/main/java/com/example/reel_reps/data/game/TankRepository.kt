package com.example.reel_reps.data.game

import com.example.reel_reps.core.game.TankRules
import com.example.reel_reps.core.roster.Roster
import com.example.reel_reps.core.roster.Species
import com.example.reel_reps.data.WriteQueue
import com.example.reel_reps.data.db.AppDatabase
import com.example.reel_reps.data.db.FishCatchEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

data class TankFish(val place: Int, val catch: FishCatchEntity, val species: Species)

data class TankState(val places: Int, val fish: List<TankFish>)

/** The favourites in the aquarium. Its changes take their turn in [writes]. */
class TankRepository(
    private val db: AppDatabase,
    private val roster: suspend () -> Roster,
    private val writes: WriteQueue,
) {
    val tank: Flow<TankState> = flowOf(TankState(TankRules.places(0), emptyList()))

    /** Every catch that is not in the tank, newest first. */
    fun candidates(): Flow<List<RevealedFish>> = flowOf(emptyList())

    suspend fun put(place: Int, catchId: Long) = Unit

    suspend fun remove(place: Int) = Unit
}
