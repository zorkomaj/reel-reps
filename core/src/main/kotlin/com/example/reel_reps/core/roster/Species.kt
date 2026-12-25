package com.example.reel_reps.core.roster

import com.example.reel_reps.core.game.Rarity
import com.example.reel_reps.core.game.Water
import com.example.reel_reps.core.sprite.SpriteSpec
import kotlinx.serialization.Serializable

/** One of the 600, as it stands in its water's file. [id] and [no] never change once they are given. */
@Serializable
data class Species(
    /** `[a-z0-9_]+`, from the scientific name when first written; `inv_…` for an invented one. */
    val id: String,
    /** Its number in the journal of its water, from 1. */
    val no: Int,
    val name: String,
    /** `invented` for an invented one. */
    val scientific: String,
    val water: Water,
    val rarity: Rarity,
    val typicalMm: Int,
    val maxMm: Int,
    /**
     * What the length is: TL, SL, FL, WD (disc width), ML (mantle), CW (carapace width), CL (carapace
     * length), BD (bell diameter) and the like.
     */
    val measure: String = "TL",
    val typicalBasis: TypicalBasis,
    val habitat: Habitat,
    /** One sentence of our own. */
    val about: String,
    /** At least one for a real animal, none for an invented one. */
    val sources: List<Source>,
    val sprite: SpriteSpec,
)

/** ESTIMATED: 0.6 × the maximum, because no common length is published. */
enum class TypicalBasis { PUBLISHED, ESTIMATED }

enum class Habitat { FRESH, BRACKISH, MARINE, DEEP_SEA, INVENTED }

/**
 * Where facts were read. [of] names them: name, max, typical, habitat, about. [ref] is a URL or
 * `FB:<SpecCode>`, [read] the date.
 */
@Serializable
data class Source(val of: List<String>, val ref: String, val read: String)

class Roster(val species: List<Species>) {
    private val byId = species.associateBy { it.id }
    private val byWater = species.groupBy { it.water }
    private val byRarity = species.groupBy { it.water to it.rarity }

    /** Null for an id that this version of the app does not know. */
    fun byId(id: String): Species? = byId[id]

    fun of(water: Water): List<Species> = byWater[water].orEmpty()

    fun of(water: Water, rarity: Rarity): List<Species> = byRarity[water to rarity].orEmpty()
}
