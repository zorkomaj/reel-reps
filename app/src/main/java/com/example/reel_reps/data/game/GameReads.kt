package com.example.reel_reps.data.game

import com.example.reel_reps.core.game.SpeciesTally
import com.example.reel_reps.core.game.Water
import com.example.reel_reps.core.roster.Species
import com.example.reel_reps.data.db.FishCatchEntity
import com.example.reel_reps.data.db.GameCastEntity
import kotlinx.coroutines.flow.Flow

/**
 * All that screens see of the game. Every flow works off the main thread, starts with what is stored
 * and speaks again only when its value changed. Catches count from the moment they land, before their
 * reveal is closed. A catch of a species that the roster does not know is left out everywhere.
 */
interface GameReads {
    val overview: Flow<GameOverview>

    /** Every species of the water by its number, also while the water is closed. */
    fun journal(water: Water): Flow<List<JournalSlot>>

    /** Null for an id that the roster does not know. */
    fun fish(speciesId: String): Flow<FishDetail?>

    /** From sets and from steps, oldest first. */
    val unseen: Flow<List<RevealedFish>>

    /** In the order they were made, waiting and withdrawn ones included. */
    fun castsOf(workoutId: Long): Flow<List<GameCastEntity>>

    /** In the order they were landed. */
    fun catchesOf(workoutId: Long): Flow<List<RevealedFish>>
}

data class WaterOverview(
    val water: Water,
    /** From 1. The hidden water has none of its own and stays at 1. */
    val skill: Int,
    /** 0 to 1 towards the next level. */
    val progress: Float,
    val weeksKeptUp: Int,
    /** Species, not fish. */
    val caught: Int,
    /** Species in the roster. */
    val total: Int,
    /**
     * The six waters of the muscle groups always are. The Open sea is while [GameOverview.stepsToday]
     * has a value, the hidden water once its rule is met.
     */
    val open: Boolean,
)

data class CreelFish(val species: Species, val shiny: Boolean)

data class GameOverview(
    /** All eight, in the order of [Water]. */
    val waters: List<WaterOverview>,
    /** In all eight waters, like [totalSpecies]. */
    val caughtSpecies: Int,
    val totalSpecies: Int,
    /** Left to spend. */
    val bait: Int,
    /** Today's set catches, first one first. Those from the sea are shown by their haul. */
    val creel: List<CreelFish>,
    /** How many sets can catch in a day. */
    val dailyCatches: Int,
    /** As last read; 0 on a day without any so far. Null if steps were never read, or none came in 28 days. */
    val stepsToday: Int?,
    val stepsToNextBait: Int,
)

/** [shiny] and [trophy]: whether any catch of it ever was. */
data class JournalSlot(val species: Species, val caught: Boolean, val shiny: Boolean, val trophy: Boolean)

data class FishDetail(
    val species: Species,
    /** All zero while it is not caught. */
    val tally: SpeciesTally,
    /** The longest; of equally long ones the first. */
    val bestCatch: FishCatchEntity?,
    /** The name of the exercise, or "Walking". */
    val bestCaughtOn: String?,
    /** The epoch day of the first shiny one, and of the first trophy. */
    val shinyDay: Long?,
    val trophyDay: Long?,
)

/** [caughtOn] is the name of the exercise, or "Walking". */
data class RevealedFish(val catch: FishCatchEntity, val species: Species, val caughtOn: String?)
