package com.example.reel_reps.ui.journal

import com.example.reel_reps.core.game.Rarity
import com.example.reel_reps.core.game.Water
import org.junit.Assert.assertEquals
import org.junit.Test

class JournalUiStateTest {
    @Test
    fun theCoastReadsAsInTheMockup() {
        val state = journalUiState(overview(), Water.COAST, listOf(slot(species())))
        assertEquals("61 of 600", state.collected)
        assertEquals("The Coast", state.title)
        assertEquals("Chest · skill 6", state.subtitle)
        assertEquals(12, state.caught)
        assertEquals(80, state.total)
        assertEquals(.15f, state.progress)
        assertEquals(
            listOf("River", "Lake", "Coast", "Reef", "Stream", "Mangrove", "Open sea", "???"),
            state.tabs.map { it.name },
        )
        assertEquals(
            listOf("Legs", "Back", "Chest", "Shoulders", "Arms", "Core", "Walking", "Hidden"),
            state.tabs.map { it.feeder },
        )
    }

    @Test
    fun theHiddenWaterKeepsItsNameUntilItIsOpen() {
        val closed = journalUiState(overview(), Water.HIDDEN, emptyList())
        assertEquals("???", closed.title)
        assertEquals("Nobody has charted this one", closed.subtitle)
        assertEquals(40, closed.total)

        val open = journalUiState(overview(hiddenOpen = true), Water.HIDDEN, emptyList())
        assertEquals("The Blue Hollow", open.title)
        assertEquals("Blue Hollow", open.tabs.last().name)
        assertEquals("Any cast may land here", open.subtitle)
    }

    @Test
    fun aWaterWithoutAnimalsHasNoProgress() {
        val state = journalUiState(overview().copy(waters = emptyList()), Water.LAKE, emptyList())
        assertEquals(0, state.total)
        assertEquals(0f, state.progress)
        assertEquals("Back · skill 1", state.subtitle)
    }

    @Test
    fun aTileSaysWhatIsOnIt() {
        val fish = species(no = 7, rarity = Rarity.UNCOMMON)
        assertEquals("Slot 7, not caught, Uncommon", slotDescription(slot(fish)))
        assertEquals("Atlantic mackerel, Uncommon", slotDescription(slot(fish, caught = true)))
        assertEquals(
            "Atlantic mackerel, Uncommon, shiny stamp, trophy stamp",
            slotDescription(slot(fish, caught = true, shiny = true, trophy = true)),
        )
        assertEquals("07", slotNumber(7))
        assertEquals("80", slotNumber(80))
    }
}
