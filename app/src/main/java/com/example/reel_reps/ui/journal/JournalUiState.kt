package com.example.reel_reps.ui.journal

import com.example.reel_reps.core.game.Water
import com.example.reel_reps.data.game.GameOverview
import com.example.reel_reps.data.game.JournalSlot
import com.example.reel_reps.ui.pixel.look

/** One of the eight tabs: the water's name above what feeds it. */
data class JournalTab(val water: Water, val name: String, val feeder: String)

/** The journal opened at one [water]. */
data class JournalUiState(
    val water: Water,
    val tabs: List<JournalTab>,
    /** Of all waters: `61 of 600`. */
    val collected: String,
    val title: String,
    val subtitle: String,
    val caught: Int,
    val total: Int,
    val slots: List<JournalSlot>,
) {
    val progress: Float get() = if (total == 0) 0f else caught.toFloat() / total
}

fun journalUiState(overview: GameOverview, water: Water, slots: List<JournalSlot>): JournalUiState {
    val hiddenOpen = overview.isOpen(Water.HIDDEN)
    val shown = overview.waters.firstOrNull { it.water == water }
    return JournalUiState(
        water = water,
        tabs = Water.entries.map { JournalTab(it, waterName(it, hiddenOpen), it.feeder) },
        collected = "${overview.caughtSpecies} of ${overview.totalSpecies}",
        title = waterTitle(water, hiddenOpen),
        subtitle = when {
            water != Water.HIDDEN -> "${water.feeder} · skill ${shown?.skill ?: 1}"
            hiddenOpen -> "Any cast may land here"
            else -> "Nobody has charted this one"
        },
        caught = shown?.caught ?: 0,
        total = shown?.total ?: 0,
        slots = slots,
    )
}

internal fun GameOverview.isOpen(water: Water): Boolean = waters.any { it.water == water && it.open }

/** The hidden water keeps its name to itself until it is open. */
fun waterName(water: Water, hiddenOpen: Boolean): String =
    if (water == Water.HIDDEN && !hiddenOpen) UNCHARTED else water.title

/** `The Coast`, or `???`. */
fun waterTitle(water: Water, hiddenOpen: Boolean): String =
    if (water == Water.HIDDEN && !hiddenOpen) UNCHARTED else "The ${water.title}"

private const val UNCHARTED = "???"

/** `03`. */
fun slotNumber(no: Int): String = "$no".padStart(2, '0')

/** What a screen reader says of a tile. An animal that was never caught stays nameless. */
fun slotDescription(slot: JournalSlot): String {
    val rarity = slot.species.rarity.look.title
    if (!slot.caught) return "Slot ${slot.species.no}, not caught, $rarity"
    return listOfNotNull(
        slot.species.name,
        rarity,
        "shiny stamp".takeIf { slot.shiny },
        "trophy stamp".takeIf { slot.trophy },
    ).joinToString()
}
