package com.example.reel_reps.ui.today

import com.example.reel_reps.core.game.GameConfig
import com.example.reel_reps.core.game.Rarity
import com.example.reel_reps.core.game.Walking
import com.example.reel_reps.core.game.Water
import com.example.reel_reps.core.roster.Habitat
import com.example.reel_reps.core.roster.Species
import com.example.reel_reps.core.roster.TypicalBasis
import com.example.reel_reps.core.sprite.SpriteForm
import com.example.reel_reps.core.sprite.SpriteSpec
import com.example.reel_reps.data.game.CreelFish
import com.example.reel_reps.data.game.GameOverview
import com.example.reel_reps.data.game.WaterOverview
import org.junit.Assert.assertEquals
import org.junit.Test

class TodayGameTest {
    private val config = GameConfig.Default

    private fun game(steps: Int? = null, creel: List<CreelFish> = emptyList()) = GameOverview(
        waters = emptyList(),
        caughtSpecies = 0,
        totalSpecies = 600,
        bait = 0,
        creel = creel,
        dailyCatches = config.dailyCatches,
        stepsToday = steps,
        stepsToNextBait = Walking.stepsToNextBait(steps ?: 0),
    )

    private fun fish(name: String, shiny: Boolean) = CreelFish(
        Species(
            id = "a", no = 1, name = name, scientific = "A a", water = Water.COAST, rarity = Rarity.COMMON,
            typicalMm = 100, maxMm = 200, typicalBasis = TypicalBasis.PUBLISHED, habitat = Habitat.MARINE,
            about = "", sources = emptyList(), sprite = SpriteSpec(SpriteForm.seabass),
        ),
        shiny,
    )

    @Test
    fun baitIsCountedOnceItIsKnown() {
        assertEquals("Bait × 1", baitText(1))
        assertEquals("Bait × 0", baitText(0))
        assertEquals("Bait", baitText(null))
    }

    @Test
    fun stepsReadLikeTheMockups() {
        val line = stepsLine(game(steps = 1_930))
        assertEquals("1,930", line.count)
        assertEquals(listOf("70 to next bait"), line.remarks)
        assertEquals(.965f, line.progress, .0001f)
        assertEquals("Steps today, 1,930, 70 to next bait", line.spoken)
    }

    @Test
    fun theBarStartsAgainWithEachBait() {
        val none = stepsLine(game(steps = 0))
        assertEquals("0" to listOf("2,000 to next bait"), none.count to none.remarks)
        assertEquals(0f, none.progress, 0f)
        assertEquals(0f, stepsLine(game(steps = 2_000)).progress, 0f)
        assertEquals(.5f, stepsLine(game(steps = 3_000)).progress, 0f)
    }

    @Test
    fun aDayWithAllItsBaitSaysSoWithAFullBar() {
        val line = stepsLine(game(steps = config.stepsPerBait * config.baitPerDay))
        assertEquals("10,000", line.count)
        assertEquals(listOf("All bait earned today", "All bait earned"), line.remarks)
        assertEquals(1f, line.progress, 0f)
    }

    @Test
    fun stepsThatCannotBeReadAreToBeSetUp() {
        val line = stepsLine(game(steps = null))
        assertEquals("–" to listOf("Tap to set up"), line.count to line.remarks)
        assertEquals(0f, line.progress, 0f)
        assertEquals("Set up steps", line.clickLabel)
    }

    @Test
    fun nothingIsClaimedBeforeTheDatabaseAnswers() {
        val line = stepsLine(null)
        assertEquals("" to listOf(""), line.count to line.remarks)
        assertEquals("", caughtText(null))
        assertEquals("Caught today", caughtSpoken(null))
        assertEquals("Lake, Back", waterSpoken(Water.LAKE, null))
    }

    @Test
    fun theCreelIsCountedAndRead() {
        assertEquals("0 / 12", caughtText(game()))
        assertEquals("Caught today, 0 of 12", caughtSpoken(game()))
        val two = game(creel = listOf(fish("Garfish", shiny = false), fish("Atlantic mackerel", shiny = true)))
        assertEquals("2 / 12", caughtText(two))
        assertEquals("Caught today, 2 of 12: Garfish, shiny Atlantic mackerel", caughtSpoken(two))
    }

    @Test
    fun watersAreReadWithTheirSkill() {
        val sea = WaterOverview(Water.OPEN_SEA, skill = 3, progress = .7f, weeksKeptUp = 0, caught = 0, total = 80, open = true)
        assertEquals("Open sea, Walking, skill level 3", waterSpoken(Water.OPEN_SEA, sea))
    }

    @Test
    fun theHiddenWaterGetsItsNameWhenItOpens() {
        assertEquals("???" to "Uncharted water", hiddenName(false) to hiddenSpoken(false))
        assertEquals("Blue Hollow" to "Blue Hollow", hiddenName(true) to hiddenSpoken(true))
    }
}
