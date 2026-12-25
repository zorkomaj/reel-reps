package com.example.reel_reps.data.game

import com.example.reel_reps.core.game.SpeciesTally
import com.example.reel_reps.core.game.Water
import com.example.reel_reps.core.roster.Species
import com.example.reel_reps.data.db.FishCatchEntity
import com.example.reel_reps.data.db.GameCastEntity
import kotlinx.coroutines.flow.Flow

/** All that screens see of the game. */
interface GameReads {
    val overview: Flow<GameOverview>
    fun journal(water: Water): Flow<List<JournalSlot>>

    /** Null for an id that the roster does not know. */
    fun fish(speciesId: String): Flow<FishDetail?>

    /** Oldest first. */
    val unseen: Flow<List<RevealedFish>>
    fun castsOf(workoutId: Long): Flow<List<GameCastEntity>>
    fun catchesOf(workoutId: Long): Flow<List<RevealedFish>>
}

data class WaterOverview(
    val water: Water,
    val skill: Int,
    val progress: Float,
    val weeksKeptUp: Int,
    val caught: Int,
    val total: Int,
    val open: Boolean,
)

data class CreelFish(val species: Species, val shiny: Boolean)

data class GameOverview(
    val waters: List<WaterOverview>,
    val caughtSpecies: Int,
    val totalSpecies: Int,
    val bait: Int,
    /** Today's set catches. Those from the sea are shown by their haul. */
    val creel: List<CreelFish>,
    val dailyCatches: Int,
    val stepsToday: Int?,
    val stepsToNextBait: Int,
)

data class JournalSlot(val species: Species, val caught: Boolean, val shiny: Boolean, val trophy: Boolean)

data class FishDetail(
    val species: Species,
    val tally: SpeciesTally,
    val bestCatch: FishCatchEntity?,
    /** The name of the exercise, or "Walking". */
    val bestCaughtOn: String?,
    /** The epoch day of the first shiny one, and of the first trophy. */
    val shinyDay: Long?,
    val trophyDay: Long?,
)

data class RevealedFish(val catch: FishCatchEntity, val species: Species, val caughtOn: String?)
