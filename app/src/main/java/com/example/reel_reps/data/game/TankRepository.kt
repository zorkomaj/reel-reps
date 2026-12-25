package com.example.reel_reps.data.game

import com.example.reel_reps.core.game.TankRules
import com.example.reel_reps.core.roster.Roster
import com.example.reel_reps.core.roster.Species
import com.example.reel_reps.data.WriteQueue
import com.example.reel_reps.data.db.AppDatabase
import com.example.reel_reps.data.db.FishCatchEntity
import com.example.reel_reps.data.db.PlacedCatch
import com.example.reel_reps.data.db.TankPlaceEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

data class TankFish(val place: Int, val catch: FishCatchEntity, val species: Species)

data class TankState(val places: Int, val fish: List<TankFish>)

/** The favourites in the aquarium. Its changes take their turn in [writes]. */
class TankRepository(
    private val db: AppDatabase,
    private val roster: suspend () -> Roster,
    private val writes: WriteQueue,
) {
    val tank: Flow<TankState> =
        combine(db.tankDao().observePlaced(), db.tankDao().observeCaughtSpecies()) { placed, caught ->
            tankState(placed, caught, roster())
        }.distinctUntilChanged().flowOn(Dispatchers.Default)

    /** Every catch that is not in the tank, newest first. */
    fun candidates(): Flow<List<RevealedFish>> =
        db.tankDao().observeCandidates().map { revealedOf(roster(), it) }.distinctUntilChanged().flowOn(Dispatchers.Default)

    /** The fish that was in [place] before leaves the tank. */
    suspend fun put(place: Int, catchId: Long) = writes.addAndAwait { db.tankDao().put(TankPlaceEntity(place, catchId)) }

    suspend fun remove(place: Int) = writes.addAndAwait { db.tankDao().remove(place) }
}

/**
 * A fish that the [roster] does not know is left out, and its place looks empty. A fish in a place
 * beyond those earned keeps it, so that it can still be seen and taken out.
 */
internal fun tankState(placed: List<PlacedCatch>, caughtSpecies: List<String>, roster: Roster): TankState {
    val fish = placed.mapNotNull { (place, catch) -> roster.byId(catch.speciesId)?.let { TankFish(place, catch, it) } }
    val earned = TankRules.places(caughtSpecies.count { roster.byId(it) != null })
    return TankState(maxOf(earned, (fish.maxOfOrNull { it.place } ?: -1) + 1), fish)
}
