package com.example.reel_reps.core.game

import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.Outcome

/** Order = the journal's tabs. */
enum class Water(val title: String, val group: MuscleGroup?, val feeder: String) {
    RIVER("River", MuscleGroup.LEGS, "Legs"),
    LAKE("Lake", MuscleGroup.BACK, "Back"),
    COAST("Coast", MuscleGroup.CHEST, "Chest"),
    REEF("Reef", MuscleGroup.SHOULDERS, "Shoulders"),
    STREAM("Stream", MuscleGroup.ARMS, "Arms"),
    MANGROVE("Mangrove", MuscleGroup.CORE, "Core"),
    OPEN_SEA("Open sea", null, "Walking"),
    HIDDEN("Blue Hollow", null, "Hidden");

    companion object {
        /** The seven waters that are fed by training or walking. */
        val home: List<Water> = entries - HIDDEN

        fun of(group: MuscleGroup): Water = entries.first { it.group == group }
    }
}

enum class Rarity { COMMON, UNCOMMON, RARE, EPIC, LEGENDARY, ABYSSAL }

enum class CastSource { SET, STEPS }

/** NOT_CAST: past the casting sets of its exercise. */
enum class CastResult { FISH, NO_BITE, NOT_CAST, FISHED_OUT }

enum class CastState { WAITING, LANDED, WITHDRAWN }

data class WaterProgress(val xp: Int, val weeksKeptUp: Int)

/** Dry counts restart at 0 when the stamp is earned and stop counting from then on. */
data class SpeciesTally(
    val caught: Int = 0,
    val shinies: Int = 0,
    val trophies: Int = 0,
    val dryShiny: Int = 0,
    val dryTrophy: Int = 0,
    val bestMm: Int = 0,
)

/** [tallies] by species id. */
data class GameState(val waters: Map<Water, WaterProgress>, val tallies: Map<String, SpeciesTally>, val bait: Int)

data class CastRequest(
    /** The home water. */
    val water: Water,
    val source: CastSource,
    val outcome: Outcome,
    /** Casts already made for this exercise in this workout; 0 for steps. */
    val castsOfExercise: Int,
    /** Set casts of this day so far, and how many of them caught a fish. Withdrawn ones count. */
    val castsToday: Int,
    val catchesToday: Int,
)

data class CastRoll(
    val result: CastResult,
    val baited: Boolean = false,
    val landedWater: Water? = null,
    val speciesId: String? = null,
    /** 0 until 1; from [GameConfig.trophyFrom] up it is a trophy. */
    val sizeRoll: Double? = null,
    val shiny: Boolean = false,
)

data class Landed(val lengthMm: Int, val trophy: Boolean)
