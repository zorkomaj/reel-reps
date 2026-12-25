package com.example.reel_reps.ui.reveal

import com.example.reel_reps.core.game.Water
import com.example.reel_reps.core.roster.Habitat
import com.example.reel_reps.core.roster.Species
import com.example.reel_reps.data.game.RevealedFish

/** Below 10 cm a millimetre is worth telling. */
internal fun hasTenths(lengthMm: Int): Boolean = lengthMm < 100 && lengthMm % 10 != 0

internal fun wholeCm(lengthMm: Int): Int = (lengthMm + 5) / 10

/** In centimetres. */
internal fun lengthNumber(lengthMm: Int): String =
    if (hasTenths(lengthMm)) "${lengthMm / 10}.${lengthMm % 10}" else "${wholeCm(lengthMm)}"

/** The first of its species. */
internal val RevealedFish.isNew: Boolean get() = catch.bestBeforeMm == null

internal fun bannerText(fish: RevealedFish): String = when {
    fish.catch.shiny -> "Shiny!"
    fish.isNew -> "New fish!"
    else -> "Caught!"
}

internal fun secondName(species: Species): String =
    if (species.habitat == Habitat.INVENTED) "Invented creature" else species.scientific

/** A chip. One with [news] has a yellow ground. */
internal data class ChipText(val text: String, val news: Boolean = false)

/** What this catch is among those of its species. */
internal fun resultChip(fish: RevealedFish): ChipText {
    val best = fish.catch.bestBeforeMm
    return when {
        best == null -> ChipText("Journal No. ${fish.species.no}", news = true)
        fish.catch.lengthMm > best -> ChipText("Your longest yet", news = true)
        else -> ChipText("Best is ${lengthNumber(best)} cm")
    }
}

internal fun waterText(water: Water): String = if (water == Water.HIDDEN) water.title else "The ${water.title}"

/** The row above the button. */
internal fun chips(fish: RevealedFish): List<ChipText> = buildList {
    add(ChipText(waterText(fish.catch.water)))
    if (fish.catch.fullRest) add(ChipText("Full rest bonus"))
    if (fish.catch.shiny) add(ChipText("Shiny stamp", news = true))
    if (fish.catch.trophy) add(ChipText("Trophy stamp", news = true))
}

internal fun haulTitle(count: Int): String = "$count fish"

internal fun haulNote(count: Int): String = if (count == 1) "Your steps caught this one" else "Your steps caught these"

/** For screen readers. */
internal fun haulFishText(fish: RevealedFish): String = listOfNotNull(
    fish.species.name,
    "${lengthNumber(fish.catch.lengthMm)} cm",
    "new".takeIf { fish.isNew },
    "shiny".takeIf { fish.catch.shiny },
).joinToString()
