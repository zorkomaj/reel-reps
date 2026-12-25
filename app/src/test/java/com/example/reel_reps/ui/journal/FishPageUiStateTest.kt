package com.example.reel_reps.ui.journal

import com.example.reel_reps.core.game.GameConfig
import com.example.reel_reps.core.game.Rarity
import com.example.reel_reps.core.game.SpeciesTally
import com.example.reel_reps.core.game.Water
import com.example.reel_reps.core.roster.TypicalBasis
import com.example.reel_reps.data.game.FishDetail
import com.example.reel_reps.ui.steps.grouped
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FishPageUiStateTest {
    private fun page(fish: FishDetail, hiddenOpen: Boolean = false) = fishPageUiState(fish, hiddenOpen, TODAY)

    @Test
    fun aCaughtOneReadsAsInTheMockup() {
        val page = page(caughtFish())
        assertEquals("No. 03", page.number)
        assertEquals("Atlantic mackerel", page.name)
        assertEquals("Scomber scombrus", page.secondLine)
        assertEquals("× 4", page.caughtStamp)
        assertEquals("12 Dec", page.shinyStamp)
        assertNull(page.trophyStamp)
        assertEquals(
            listOf(
                Fact("Best length", "35 cm", large = true),
                Fact("Caught on", "Chest Press (Machine)"),
                Fact("Date", "18 Dec"),
                Fact("Water", "The Coast"),
            ),
            page.facts,
        )
        assertEquals("Travels in shoals.", page.about)
    }

    @Test
    fun anUncaughtOneGivesNothingAway() {
        val page = page(uncaughtFish(species()))
        assertEquals("Not caught yet", page.name)
        assertEquals("Only its shadow has been seen in the Coast", page.secondLine)
        assertNull(page.caughtStamp)
        assertNull(page.shinyStamp)
        assertNull(page.trophyStamp)
        assertNull(page.about)
        assertEquals(
            listOf(Fact("Water", "The Coast"), Fact("Bites on", "any chest set"), Fact("Typical length", "about 34 cm")),
            page.facts,
        )
    }

    @Test
    fun theHiddenWaterStaysUnnamedUntilItIsOpen() {
        val fish = uncaughtFish(species(water = Water.HIDDEN))
        assertEquals("Only its shadow has been seen", page(fish).secondLine)
        assertEquals("???", page(fish).facts.first().value)
        assertEquals("Only its shadow has been seen in the Blue Hollow", page(fish, hiddenOpen = true).secondLine)
        assertEquals("Invented creature", page(caughtFish(species(water = Water.HIDDEN)), hiddenOpen = true).secondLine)
    }

    @Test
    fun aTrophySaysHowRareItsSizeIs() {
        val fish = caughtFish().copy(tally = SpeciesTally(caught = 1, trophies = 1, bestMm = 600))
        assertEquals("top 5% size", page(fish).trophyStamp)
        assertEquals("top 10% size", fishPageUiState(fish, false, TODAY, GameConfig(trophyFrom = .9)).trophyStamp)
    }

    @Test
    fun whatIsNotKnownIsLeftOut() {
        val facts = page(caughtFish().copy(bestCatch = null, bestCaughtOn = null)).facts
        assertEquals(listOf("Best length", "Water"), facts.map { it.label })
    }

    @Test
    fun lengths() {
        assertEquals("35 cm", cmText(350))
        assertEquals("35 cm", cmText(346))
        assertEquals("458 cm", cmText(4_580))
        assertEquals("4.5 cm", cmText(45))
        assertEquals("4 cm", cmText(40))
        assertEquals("0.8 cm", cmText(8))
    }

    @Test
    fun onlyAMeasureOtherThanTheTotalLengthIsNamed() {
        fun typical(measure: String, basis: TypicalBasis) = typicalText(species(typicalMm = 120, measure = measure, basis = basis))
        assertEquals("12 cm", typical("TL", TypicalBasis.PUBLISHED))
        assertEquals("about 12 cm", typical("TL", TypicalBasis.ESTIMATED))
        assertEquals("12 cm CW", typical("CW", TypicalBasis.PUBLISHED))
        assertEquals("about 12 cm CW", typical("CW", TypicalBasis.ESTIMATED))
        assertEquals("35 cm", page(caughtFish(species(measure = "TL"))).facts.first().value)
        assertEquals("35 cm CW", page(caughtFish(species(measure = "CW"))).facts.first().value)
    }

    @Test
    fun aDayOfAnotherYearSaysSo() {
        assertEquals("24 Dec", dayText(TODAY.toEpochDay(), TODAY))
        assertEquals("30 Jan", dayText(LocalDate.of(2026, 1, 30).toEpochDay(), TODAY))
        assertEquals("12 Dec 2025", dayText(LocalDate.of(2025, 12, 12).toEpochDay(), TODAY))
    }

    @Test
    fun whatItTakesToBite() {
        fun on(water: Water, rarity: Rarity) = bitesOn(water, rarity, hiddenOpen = false)
        assertEquals("any leg set", on(Water.RIVER, Rarity.RARE))
        assertEquals("any shoulder set", on(Water.REEF, Rarity.COMMON))
        assertEquals("any chest set, Coast skill 10", on(Water.COAST, Rarity.EPIC))
        assertEquals("a record or 6 weeks kept up", on(Water.COAST, Rarity.LEGENDARY))
        assertEquals("Coast skill 15, and a record or 12 weeks kept up", on(Water.COAST, Rarity.ABYSSAL))
    }

    @Test
    fun stepsAreNoRecord() {
        fun on(rarity: Rarity) = bitesOn(Water.OPEN_SEA, rarity, hiddenOpen = false)
        assertEquals("a walk of ${GameConfig.Default.stepsPerCast.grouped()} steps", on(Rarity.COMMON))
        assertEquals("6 weeks kept up", on(Rarity.LEGENDARY))
        assertEquals("Open sea skill 15, and 12 weeks kept up", on(Rarity.ABYSSAL))
    }

    @Test
    fun theHiddenWaterAsksForItsKeyFirst() {
        assertEquals("skill 10 in all 7 home waters", bitesOn(Water.HIDDEN, Rarity.EPIC, hiddenOpen = false))
        assertEquals("any set or ${GameConfig.Default.stepsPerCast.grouped()} steps", bitesOn(Water.HIDDEN, Rarity.RARE, hiddenOpen = true))
    }

    @Test
    fun theNumbersAreThoseOfTheConfig() {
        val config = GameConfig(epicSkill = 11, legendaryWeeks = 7, abyssalSkill = 16, abyssalWeeks = 13, hiddenSkill = 9, stepsPerCast = 5_000)
        fun on(water: Water, rarity: Rarity) = bitesOn(water, rarity, hiddenOpen = false, config)
        assertEquals("any back set, Lake skill 11", on(Water.LAKE, Rarity.EPIC))
        assertEquals("a record or 7 weeks kept up", on(Water.LAKE, Rarity.LEGENDARY))
        assertEquals("Lake skill 16, and a record or 13 weeks kept up", on(Water.LAKE, Rarity.ABYSSAL))
        assertEquals("a walk of 5,000 steps", on(Water.OPEN_SEA, Rarity.COMMON))
        assertEquals("skill 9 in all 7 home waters", on(Water.HIDDEN, Rarity.COMMON))
    }
}
