package com.example.reel_reps.ui.tank

import com.example.reel_reps.core.game.Water
import com.example.reel_reps.core.roster.Species
import com.example.reel_reps.data.db.FishCatchEntity
import com.example.reel_reps.data.game.RevealedFish
import com.example.reel_reps.data.game.TankState
import com.example.reel_reps.ui.backroom.shortDateText
import java.time.LocalDate

/** `58 cm`. Below 10 cm a millimetre counts: `3.5 cm`. */
internal fun lengthText(lengthMm: Int): String = when {
    lengthMm >= 100 || lengthMm % 10 == 0 -> "${(lengthMm + 5) / 10} cm"
    else -> "${lengthMm / 10}.${lengthMm % 10} cm"
}

internal fun placesText(tank: TankState): String = "${tank.fish.size} of ${tank.places} places"

/** For a screen reader: `Atlantic mackerel, 35 cm, shiny`. */
internal fun catchDescription(species: Species, catch: FishCatchEntity): String = listOfNotNull(
    species.name,
    lengthText(catch.lengthMm),
    "shiny".takeIf { catch.shiny },
    "trophy".takeIf { catch.trophy },
).joinToString()

/** One catch as the picker shows it. */
internal data class PickerRow(
    val catchId: Long,
    val species: Species,
    val shiny: Boolean,
    val trophy: Boolean,
    val detail: String,
    val description: String,
)

internal data class PickerUiState(
    /** The fish that is in the place now. */
    val current: PickerRow?,
    /** Whether the list is shown: at once for an empty place, after `Swap` for one with a fish. */
    val choosing: Boolean,
    /** The filters. Null is all of them. A water without a catch is not named. */
    val waters: List<Pair<Water?, String>>,
    val water: Water?,
    val rows: List<PickerRow>,
    /** Said in place of the list if there is nothing to choose from. */
    val nothing: String?,
)

/** [candidates] stay in their order. */
internal fun pickerUiState(
    tank: TankState,
    candidates: List<RevealedFish>,
    place: Int,
    water: Water?,
    swapping: Boolean,
): PickerUiState {
    val current = tank.fish.firstOrNull { it.place == place }?.let { pickerRow(it.species, it.catch) }
    val caughtIn = candidates.mapTo(mutableSetOf()) { it.catch.water }
    val shown = water.takeIf { it in caughtIn }
    return PickerUiState(
        current = current,
        choosing = current == null || swapping,
        waters = listOf(null to "All") + Water.entries.filter { it in caughtIn }.map { it to it.title },
        water = shown,
        rows = candidates.filter { shown == null || it.catch.water == shown }.map { pickerRow(it.species, it.catch) },
        nothing = when {
            candidates.isNotEmpty() -> null
            tank.fish.isEmpty() -> "No fish yet. Every finished set is a cast."
            else -> "All your fish are in the tank already."
        },
    )
}

private fun pickerRow(species: Species, catch: FishCatchEntity): PickerRow {
    val date = shortDateText(LocalDate.ofEpochDay(catch.epochDay))
    return PickerRow(
        catchId = catch.id,
        species = species,
        shiny = catch.shiny,
        trophy = catch.trophy,
        detail = "${lengthText(catch.lengthMm)} · $date",
        description = "${catchDescription(species, catch)}, $date",
    )
}
