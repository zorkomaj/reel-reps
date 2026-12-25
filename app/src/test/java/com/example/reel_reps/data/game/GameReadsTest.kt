package com.example.reel_reps.data.game

import com.example.reel_reps.core.game.CastSource
import com.example.reel_reps.core.game.Rarity
import com.example.reel_reps.core.game.SpeciesTally
import com.example.reel_reps.core.game.Water
import com.example.reel_reps.core.roster.Habitat
import com.example.reel_reps.core.roster.Roster
import com.example.reel_reps.core.roster.Species
import com.example.reel_reps.core.roster.TypicalBasis
import com.example.reel_reps.core.sprite.SpriteForm
import com.example.reel_reps.core.sprite.SpriteSpec
import com.example.reel_reps.data.db.CaughtFish
import com.example.reel_reps.data.db.CreelRow
import com.example.reel_reps.data.db.FishCatchEntity
import com.example.reel_reps.data.db.SpeciesStamps
import com.example.reel_reps.data.db.StepDayEntity
import com.example.reel_reps.data.db.TrainingDay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** What the rows of the game mean to the screens. */
class GameReadsTest {
    private val roster = Roster(
        listOf(species("bass", 1, Water.COAST), species("bream", 2, Water.COAST), species("carp", 1, Water.RIVER)),
    )

    @Test
    fun withoutStepsThereIsNoCount() {
        assertNull(Walked(emptyList(), since = null).stepsOn(TODAY))
        assertNull(Walked(emptyList(), since = TODAY).stepsOn(TODAY))
        assertNull(Walked(listOf(walk(TODAY, 0)), since = TODAY).stepsOn(TODAY))
        assertNull(Walked(listOf(walk(TODAY, 500)), since = null).stepsOn(TODAY))
    }

    @Test
    fun aDayWithoutStepsSoFarHasNone() {
        assertEquals(0, Walked(listOf(walk(TODAY - 27, 500)), since = TODAY).stepsOn(TODAY))
        assertNull(Walked(listOf(walk(TODAY - 28, 500)), since = TODAY).stepsOn(TODAY))
        assertEquals(700, Walked(listOf(walk(TODAY - 1, 500), walk(TODAY, 700)), since = TODAY).stepsOn(TODAY))
    }

    @Test
    fun baitIsWhatWasEarnedLessWhatWasSpent() {
        val walked = Walked(listOf(walk(TODAY - 1, 0, bait = 3), walk(TODAY, 0, bait = 2)), since = TODAY)

        assertEquals(1, baitLeft(walked, spent = 4))
        assertEquals(0, baitLeft(walked, spent = 9))
    }

    @Test
    fun weeksRunFromMondayToSunday() {
        // The epoch days 998 and 1004 are a Monday and the Sunday after it.
        val training = listOf(997L to 1, 998L to 2, 1004L to 3, 1005L to 4)
            .map { (day, sets) -> TrainingDay(Water.COAST, day, sets, xp = 0) }

        assertEquals(listOf(1, 5, 4), setsByWeek(training).toSortedMap().values.toList())
    }

    @Test
    fun activeDaysCountFromTheFirstReading() {
        val days = listOf(walk(1000, 9_000), walk(1002, 9_000), walk(1003, 4_999), walk(1004, 5_000), walk(1005, 6_000))

        assertEquals(listOf(2, 1), activeDaysByWeek(Walked(days, since = 1001)).toSortedMap().values.toList())
        assertEquals(emptyMap<Long, Int>(), activeDaysByWeek(Walked(days, since = null)))
    }

    @Test
    fun xpIsAddedUpByWater() {
        val training = listOf(
            TrainingDay(Water.COAST, 900, 3, 40), TrainingDay(Water.COAST, TODAY, 3, 45), TrainingDay(Water.RIVER, TODAY, 1, 10),
        )
        val walked = Walked(listOf(walk(TODAY - 1, 0, xp = 30), walk(TODAY, 0, xp = 5)), since = TODAY)

        val xp = waterProgress(training, walked, TODAY).mapValues { it.value.xp }

        val none = Water.home.associateWith { 0 }
        assertEquals(none + mapOf(Water.COAST to 85, Water.RIVER to 10, Water.OPEN_SEA to 35), xp)
    }

    @Test
    fun speciesCountInTheirWaterAndUnknownOnesNowhere() {
        val progress = waterProgress(emptyList(), Walked(emptyList(), null), TODAY)
        val stamps = listOf(stamps("bass"), stamps("carp"), stamps("gone"))

        val waters = watersOf(roster, progress, seaIsOpen = false, stamps)
        val overview = overviewOf(roster, waters, stepsToday = null, bait = 2, listOf(CreelRow("gone", false), CreelRow("bass", true)))

        assertEquals(Water.entries.toList(), waters.map { it.water })
        assertEquals(listOf(1 to 1, 0 to 0, 1 to 2), waters.take(3).map { it.caught to it.total })
        assertEquals(listOf(true, true, true, true, true, true, false), waters.take(7).map { it.open })
        assertEquals(2 to 3, overview.caughtSpecies to overview.totalSpecies)
        assertEquals(listOf(CreelFish(roster.byId("bass")!!, shiny = true)), overview.creel)
        assertNull(overview.stepsToday)
    }

    @Test
    fun anEmptyRosterHasNothingToShow() {
        val empty = Roster(emptyList())
        val waters = watersOf(empty, emptyMap(), seaIsOpen = true, listOf(stamps("bass")))

        assertEquals(List(8) { 0 to 0 }, waters.map { it.caught to it.total })
        assertEquals(emptyList<RevealedFish>(), revealedOf(empty, listOf(caught(1, 300))))
    }

    @Test
    fun aSlotHasTheStampsOfItsSpecies() {
        val slots = slotsOf(roster.of(Water.COAST), listOf(SpeciesStamps("bass", shiny = true, trophy = false)))

        assertEquals(
            listOf(
                JournalSlot(roster.byId("bass")!!, caught = true, shiny = true, trophy = false),
                JournalSlot(roster.byId("bream")!!, caught = false, shiny = false, trophy = false),
            ),
            slots,
        )
    }

    @Test
    fun theTallyStopsCountingDryCatchesOnceAStampIsEarned() {
        val dry = listOf(caught(1, 300), caught(2, 350)).map { it.fish }

        assertEquals(SpeciesTally(), tallyOf(emptyList()))
        assertEquals(SpeciesTally(caught = 2, dryShiny = 2, dryTrophy = 2, bestMm = 350), tallyOf(dry))
        assertEquals(
            SpeciesTally(caught = 4, shinies = 1, dryTrophy = 4, bestMm = 350),
            tallyOf(dry + caught(3, 310, shiny = true).fish + caught(4, 320).fish),
        )
    }

    @Test
    fun theBestIsTheFirstOfTheLongest() {
        val catches = listOf(
            caught(1, 300, shiny = true),
            caught(2, 400, source = CastSource.STEPS, trophy = true),
            caught(3, 400, shiny = true, trophy = true),
        )
        val detail = detailOf(roster.byId("bass")!!, catches)

        assertEquals(2L, detail.bestCatch?.id)
        assertEquals("Walking", detail.bestCaughtOn)
        assertEquals(1L to 2L, detail.shinyDay to detail.trophyDay)
        assertEquals("Bench Press", detailOf(roster.byId("bass")!!, catches.take(1)).bestCaughtOn)
    }

    @Test
    fun aSpeciesNeverCaughtHasNoDates() {
        val bass = roster.byId("bass")!!

        assertEquals(FishDetail(bass, SpeciesTally(), null, null, null, null), detailOf(bass, emptyList()))
    }

    private fun walk(day: Long, steps: Int, bait: Int = 0, xp: Int = 0) =
        StepDayEntity(day, steps, counts = true, castsMade = 0, baitEarned = bait, xp = xp)

    private fun stamps(id: String) = SpeciesStamps(id, shiny = false, trophy = false)

    /** A bass, caught on the epoch day [id]. */
    private fun caught(
        id: Long,
        mm: Int,
        shiny: Boolean = false,
        trophy: Boolean = false,
        source: CastSource = CastSource.SET,
    ) = CaughtFish(
        FishCatchEntity(
            id = id, castId = id, speciesId = "bass", water = Water.COAST, source = source, exerciseId = null,
            lengthMm = mm, shiny = shiny, trophy = trophy, fullRest = false, atMs = 0, epochDay = id,
            bestBeforeMm = null, seen = true,
        ),
        exerciseName = if (source == CastSource.SET) "Bench Press" else null,
    )

    private fun species(id: String, no: Int, water: Water) = Species(
        id = id, no = no, name = id, scientific = id, water = water, rarity = Rarity.COMMON,
        typicalMm = 300, maxMm = 600, typicalBasis = TypicalBasis.ESTIMATED, habitat = Habitat.MARINE,
        about = "", sources = emptyList(), sprite = SpriteSpec(SpriteForm.seabass),
    )

    private companion object {
        const val TODAY = 1_003L
    }
}
