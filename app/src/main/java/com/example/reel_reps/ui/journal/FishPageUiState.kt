package com.example.reel_reps.ui.journal

import com.example.reel_reps.core.game.GameConfig
import com.example.reel_reps.core.game.Rarity
import com.example.reel_reps.core.game.Water
import com.example.reel_reps.core.roster.Species
import com.example.reel_reps.core.roster.TypicalBasis
import com.example.reel_reps.data.game.FishDetail
import com.example.reel_reps.ui.records.dateText
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale
import kotlin.math.roundToInt

/** One row of the plate. [large] is for the best length. */
data class Fact(val label: String, val value: String, val large: Boolean = false)

/** UI spec 3.6. The stamps hold their second line, or null while they are not earned. */
data class FishPageUiState(
    val species: Species,
    val caught: Boolean,
    val shiny: Boolean,
    /** `No. 03`. */
    val number: String,
    val name: String,
    val secondLine: String,
    val caughtStamp: String?,
    val shinyStamp: String?,
    val trophyStamp: String?,
    val facts: List<Fact>,
    /** Null until it is caught. */
    val about: String?,
)

fun fishPageUiState(
    fish: FishDetail,
    hiddenOpen: Boolean,
    today: LocalDate,
    config: GameConfig = GameConfig.Default,
): FishPageUiState {
    val species = fish.species
    val caught = fish.tally.caught > 0
    return FishPageUiState(
        species = species,
        caught = caught,
        shiny = fish.tally.shinies > 0,
        number = "No. ${slotNumber(species.no)}",
        name = if (caught) species.name else "Not caught yet",
        secondLine = when {
            !caught -> shadowText(species.water, hiddenOpen)
            species.water == Water.HIDDEN -> "Invented creature"
            else -> species.scientific
        },
        caughtStamp = "× ${fish.tally.caught}".takeIf { caught },
        shinyStamp = if (fish.tally.shinies > 0) fish.shinyDay?.let { dayText(it, today) } ?: "caught" else null,
        trophyStamp = trophyText(config).takeIf { fish.tally.trophies > 0 },
        facts = if (caught) caughtFacts(fish, hiddenOpen, today) else shadowFacts(species, hiddenOpen, config),
        about = species.about.takeIf { caught },
    )
}

private fun caughtFacts(fish: FishDetail, hiddenOpen: Boolean, today: LocalDate): List<Fact> {
    return listOfNotNull(
        Fact("Best length", measuredText(fish.tally.bestMm, fish.species), large = true),
        fish.bestCaughtOn?.let { Fact("Caught on", it) },
        fish.bestCatch?.let { Fact("Date", dayText(it.epochDay, today)) },
        Fact("Water", waterTitle(fish.species.water, hiddenOpen)),
    )
}

private fun shadowFacts(species: Species, hiddenOpen: Boolean, config: GameConfig) = listOf(
    Fact("Water", waterTitle(species.water, hiddenOpen)),
    Fact("Bites on", bitesOn(species.water, species.rarity, hiddenOpen, config)),
    Fact("Typical length", typicalText(species)),
)

private fun shadowText(water: Water, hiddenOpen: Boolean): String {
    val seen = "Only its shadow has been seen"
    return if (water == Water.HIDDEN && !hiddenOpen) seen else "$seen in the ${water.title}"
}

/** `about 34 cm`, or `50 cm` where the length is a published one. */
fun typicalText(species: Species): String {
    val length = measuredText(species.typicalMm, species)
    return if (species.typicalBasis == TypicalBasis.ESTIMATED) "about $length" else length
}

/**
 * `35 cm`, or `12 cm CW`: a plain total length is what anyone takes a length for, and any other says
 * what was measured.
 */
private fun measuredText(mm: Int, species: Species): String =
    cmText(mm) + if (species.measure == "TL") "" else " ${species.measure}"

/** In whole centimetres from 10 on: `35 cm`, `4.5 cm`. */
fun cmText(mm: Int): String = if (mm < 100 && mm % 10 != 0) "${mm / 10}.${mm % 10} cm" else "${(mm + 5) / 10} cm"

/** `12 Dec`, or `12 Dec 2025` when it would be taken for the last one. */
fun dayText(epochDay: Long, today: LocalDate): String {
    val day = LocalDate.ofEpochDay(epochDay)
    val full = dateText(day.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(), ZoneOffset.UTC)
    return if (day.plusMonths(11).isAfter(today)) full.removeSuffix(" ${day.year}") else full
}

private fun trophyText(config: GameConfig) = "top ${((1 - config.trophyFrom) * 100).roundToInt()}% size"

/**
 * What it takes for an animal of this [rarity] to bite: the rules of `Casting.isOpen` in words. Steps
 * never count as a record. In the hidden water the cast's own water has to meet them.
 */
fun bitesOn(water: Water, rarity: Rarity, hiddenOpen: Boolean, config: GameConfig = GameConfig.Default): String {
    val steps = "%,d steps".format(Locale.ROOT, config.stepsPerCast)
    val hidden = water == Water.HIDDEN
    if (hidden && !hiddenOpen) return "skill ${config.hiddenSkill} in all ${Water.home.size} home waters"
    val place = if (hidden) "home water" else water.title
    val cast = when {
        hidden -> "any set or $steps"
        water == Water.OPEN_SEA -> "a walk of $steps"
        else -> "any ${groupWord(water)} set"
    }
    fun door(weeks: Int) = if (water == Water.OPEN_SEA) "$weeks weeks kept up" else "a record or $weeks weeks kept up"
    return when (rarity) {
        Rarity.COMMON, Rarity.UNCOMMON, Rarity.RARE -> cast
        Rarity.EPIC -> "$cast, $place skill ${config.epicSkill}"
        Rarity.LEGENDARY -> door(config.legendaryWeeks)
        Rarity.ABYSSAL -> "$place skill ${config.abyssalSkill}, and ${door(config.abyssalWeeks)}"
    }
}

/** As in `any leg set`. */
private fun groupWord(water: Water): String = when (water) {
    Water.RIVER -> "leg"
    Water.REEF -> "shoulder"
    Water.STREAM -> "arm"
    else -> water.feeder.lowercase(Locale.ROOT)
}
