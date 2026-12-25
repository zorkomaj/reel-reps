package com.example.reel_reps.core.game

import com.example.reel_reps.core.logging.Outcome
import com.example.reel_reps.core.roster.Roster
import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** One part of the roll at a time: the configuration forces the others. */
class CastingTest {
    private val roster = sampleRoster()
    private val river = roster.of(Water.RIVER)
    private val sure = GameConfig(bite = List(4) { 1.0 }, biteBase = 1.0)

    private fun request(
        source: CastSource = CastSource.SET,
        outcome: Outcome = Outcome.MATCHED,
        castsOfExercise: Int = 0,
        castsToday: Int = 1,
        catchesToday: Int = 0,
    ) = CastRequest(Water.RIVER, source, outcome, castsOfExercise, castsToday, catchesToday)

    private fun state(
        skill: Int = 1,
        weeks: Int = 0,
        bait: Int = 0,
        otherSkill: Int = 1,
        tallies: Map<String, SpeciesTally> = emptyMap(),
    ) = GameState(
        Water.home.associateWith { WaterProgress(xpOf(if (it == Water.RIVER) skill else otherSkill), if (it == Water.RIVER) weeks else 0) },
        tallies,
        bait,
    )

    private fun rolls(
        count: Int,
        request: CastRequest = request(),
        state: GameState = state(),
        config: GameConfig = sure,
        roster: Roster = this.roster,
    ) = (1L..count).map { Casting.roll(request, state, roster, Dice.forCast(5, it), config) }

    private fun List<CastRoll>.share(what: (CastRoll) -> Boolean) = count(what).toDouble() / size

    private fun only(rarity: Rarity) = sure.copy(weight = Rarity.entries.map { if (it == rarity) 1.0 else 0.0 })

    // The whole roll

    @Test
    fun theSameSeedAndSerialGiveTheSameRoll() {
        val state = state(skill = 20, weeks = 15, bait = 3, otherSkill = 12)
        assertEquals(rolls(300, state = state), rolls(300, state = state))
        assertNotEquals(rolls(1, state = state), rolls(2, state = state).drop(1))
    }

    /** Bite, rarity, species, shiny, trophy, size: the sixth number is the size. */
    @Test
    fun everyDecisionTakesOneNumberInItsOrder() {
        val config = sure.copy(shinyBase = 0.0, shinyMax = 0.0, trophyMax = 0.0)
        val numbers = Dice.forCast(5, 9).let { dice -> List(6) { dice.next() } }
        val roll = Casting.roll(request(), state(), roster, Dice.forCast(5, 9), config)
        assertEquals(numbers[5] * config.trophyFrom, roll.sizeRoll!!, 1e-12)
        val commons = roster.of(Water.RIVER, Rarity.COMMON)
        assertEquals(commons[(numbers[2] * commons.size).toInt()].id, roll.speciesId)
    }

    // 1. Caps

    @Test
    fun setsPastTheCastingSetsAreNotCastAndSpendNothing() {
        val roll = rolls(1, request(castsOfExercise = 3, castsToday = 0, catchesToday = 12), state(bait = 5)).single()
        assertEquals(CastRoll(CastResult.NOT_CAST), roll)
        assertEquals(CastResult.FISH, rolls(1, request(castsOfExercise = 2)).single().result)
    }

    @Test
    fun theWaterIsFishedOutAfterTheDaysCatchesForSetsOnly() {
        assertEquals(CastRoll(CastResult.FISHED_OUT), rolls(1, request(catchesToday = 12), state(bait = 5)).single())
        assertEquals(CastResult.FISH, rolls(1, request(catchesToday = 11)).single().result)
        assertEquals(CastResult.FISH, rolls(1, request(source = CastSource.STEPS, catchesToday = 12)).single().result)
    }

    // 2. Bait

    @Test
    fun aBaitIsSpentWhetherOrNotAFishBites() {
        val never = sure.copy(bite = List(4) { 0.0 })
        assertEquals(CastRoll(CastResult.NO_BITE, baited = true), rolls(1, state = state(bait = 1), config = never).single())
        assertEquals(CastRoll(CastResult.NO_BITE), rolls(1, config = never).single())
        assertTrue(rolls(1, state = state(bait = 1)).single().baited)
        assertFalse(rolls(1).single().baited)
    }

    // 3. Bite

    @Test
    fun theFirstSetOfADayAlwaysBites() {
        val never = sure.copy(bite = List(4) { 0.0 })
        assertEquals(CastResult.FISH, rolls(1, request(castsToday = 0), config = never).single().result)
        assertEquals(CastResult.NO_BITE, rolls(1, request(CastSource.STEPS, castsToday = 0), config = never).single().result)
    }

    @Test
    fun theBiteFollowsOutcomeAndSkill() {
        fun bites(outcome: Outcome, skill: Int) =
            rolls(20_000, request(outcome = outcome), state(skill), GameConfig.Default).share { it.result == CastResult.FISH }
        assertEquals(.15 * .44, bites(Outcome.BELOW, 1), .01)
        assertEquals(.22 * .44, bites(Outcome.MATCHED, 1), .01)
        assertEquals(.30 * .80, bites(Outcome.BEAT, 10), .01)
        assertEquals(.60 * 1.5, bites(Outcome.RECORD, 60), .01)
    }

    // 4. Water

    @Test
    fun theHiddenWaterOpensWhenAllSevenHaveTheSkill() {
        val ready = state(skill = 10, otherSkill = 10).waters
        assertTrue(Casting.hiddenIsOpen(ready))
        for (water in Water.home) {
            assertFalse(Casting.hiddenIsOpen(ready + (water to WaterProgress(xpOf(10) - 1, 50))))
            assertFalse(Casting.hiddenIsOpen(ready - water))
        }
        assertFalse(Casting.hiddenIsOpen(emptyMap()))
    }

    @Test
    fun aTenthOfTheCastsLandsInTheHiddenWaterOnceItIsOpen() {
        val open = rolls(20_000, state = state(skill = 10, otherSkill = 10))
        assertEquals(.10, open.share { it.landedWater == Water.HIDDEN }, .01)
        assertTrue(open.all { roster.byId(it.speciesId!!)!!.water == it.landedWater })
        assertEquals(setOf(Water.RIVER), rolls(500, state = state(skill = 10, otherSkill = 9)).map { it.landedWater }.toSet())
    }

    @Test
    fun theHiddenWaterUsesTheGatesOfTheHomeWater() {
        val always = only(Rarity.EPIC).copy(hiddenChance = 1.0, epicSkill = 11)
        assertEquals(CastResult.NO_BITE, rolls(1, state = state(skill = 10, otherSkill = 40), config = always).single().result)
        val roll = rolls(1, state = state(skill = 11, otherSkill = 10), config = always).single()
        assertEquals(Water.HIDDEN, roll.landedWater)
        assertEquals(Rarity.EPIC, roster.byId(roll.speciesId!!)!!.rarity)
    }

    @Test
    fun aHiddenWaterWithoutSpeciesIsNeverLandedIn() {
        val homeOnly = Roster(roster.species.filter { it.water != Water.HIDDEN })
        val open = rolls(200, state = state(skill = 10, otherSkill = 10), config = sure.copy(hiddenChance = 1.0), roster = homeOnly)
        assertTrue(open.all { it.landedWater == Water.RIVER })
    }

    // 5. Rarity

    @Test
    fun commonToRareAreAlwaysOpen() {
        for (rarity in listOf(Rarity.COMMON, Rarity.UNCOMMON, Rarity.RARE)) {
            assertTrue(Casting.isOpen(rarity, WaterProgress(0, 0), CastSource.STEPS, Outcome.BELOW))
        }
    }

    @Test
    fun epicNeedsSkill() {
        assertFalse(Casting.isOpen(Rarity.EPIC, WaterProgress(xpOf(10) - 1, 99), CastSource.SET, Outcome.RECORD))
        assertTrue(Casting.isOpen(Rarity.EPIC, WaterProgress(xpOf(10), 0), CastSource.SET, Outcome.BELOW))
    }

    @Test
    fun legendaryNeedsARecordOrWeeks() {
        fun open(weeks: Int, outcome: Outcome) = Casting.isOpen(Rarity.LEGENDARY, WaterProgress(0, weeks), CastSource.SET, outcome)
        assertFalse(open(5, Outcome.BEAT))
        assertTrue(open(6, Outcome.BELOW))
        assertTrue(open(0, Outcome.RECORD))
    }

    @Test
    fun abyssalNeedsHighSkillAndARecordOrMoreWeeks() {
        fun open(xp: Int, weeks: Int, outcome: Outcome) = Casting.isOpen(Rarity.ABYSSAL, WaterProgress(xp, weeks), CastSource.SET, outcome)
        assertFalse(open(xpOf(15) - 1, 99, Outcome.RECORD))
        assertFalse(open(xpOf(15), 11, Outcome.BEAT))
        assertTrue(open(xpOf(15), 12, Outcome.BELOW))
        assertTrue(open(xpOf(15), 0, Outcome.RECORD))
    }

    @Test
    fun stepsNeverOpenTheRecordDoor() {
        for (rarity in listOf(Rarity.LEGENDARY, Rarity.ABYSSAL)) {
            assertFalse(Casting.isOpen(rarity, WaterProgress(xpOf(30), 0), CastSource.STEPS, Outcome.RECORD))
            assertTrue(Casting.isOpen(rarity, WaterProgress(xpOf(30), 12), CastSource.STEPS, Outcome.MATCHED))
        }
    }

    private fun weights(state: GameState, outcome: Outcome, baited: Boolean = false, roster: Roster = this.roster) =
        Casting.rarityWeights(request(outcome = outcome), Water.RIVER, state, roster, baited, GameConfig.Default)

    private fun assertWeights(expected: List<Double>, actual: List<Double>) =
        assertEquals(expected.map { "%.6f".format(it) }, actual.map { "%.6f".format(it) })

    @Test
    fun rarityWeightsFollowOutcomeSkillAndBait() {
        val beginner = 1 + .4
        assertWeights(listOf(99.0, .3 * 1.1 * beginner, .2 * 1.15 * beginner, .0, .0, .0), weights(state(), Outcome.MATCHED))
        val capped = (1 + .4 * 25) * 1.25
        assertWeights(
            listOf(99.0, .3 * 1.4 * capped, .2 * 2 * capped, .2 * 2.5 * capped, .25 * 4 * capped, .35 * 4 * capped),
            weights(state(skill = 40), Outcome.RECORD, baited = true),
        )
    }

    @Test
    fun aCompleteRarityBitesLessAndAMissingOneNever() {
        val commons = roster.of(Water.RIVER, Rarity.COMMON).map { it.id }
        val all = state(tallies = commons.associateWith { SpeciesTally(caught = 1) })
        val allButOne = state(tallies = commons.drop(1).associateWith { SpeciesTally(caught = 1) })
        assertEquals(99 * GameConfig.Default.completeFactor, weights(all, Outcome.MATCHED)[0], 1e-9)
        assertEquals(99.0, weights(allButOne, Outcome.MATCHED)[0], 1e-9)
        assertEquals(0.0, weights(all, Outcome.MATCHED, roster = Roster(river.filter { it.rarity != Rarity.RARE }))[2], 0.0)
    }

    @Test
    fun theRarityIsDrawnByItsWeight() {
        val config = sure.copy(weight = listOf(1.0, 1.0, 2.0, 5.0, 5.0, 5.0), outcomeFactor = List(6) { List(4) { 1.0 } }, skillFactor = 0.0)
        val drawn = rolls(20_000, config = config).groupingBy { roster.byId(it.speciesId!!)!!.rarity }.eachCount()
        assertEquals(setOf(Rarity.COMMON, Rarity.UNCOMMON, Rarity.RARE), drawn.keys)
        assertEquals(5_000.0, drawn.getValue(Rarity.COMMON).toDouble(), 250.0)
        assertEquals(10_000.0, drawn.getValue(Rarity.RARE).toDouble(), 300.0)
    }

    @Test
    fun anEmptyRosterGivesNoBite() {
        val roll = rolls(1, request(castsToday = 0), state(bait = 1), roster = Roster(emptyList())).single()
        assertEquals(CastRoll(CastResult.NO_BITE, baited = true), roll)
    }

    // 6. Species

    @Test
    fun uncaughtSpeciesAndMissingStampsAreFavoured() {
        val group = roster.of(Water.RIVER, Rarity.LEGENDARY)
        val tallies = mapOf(
            group[0].id to SpeciesTally(caught = 9, shinies = 1, trophies = 2),
            group[1].id to SpeciesTally(caught = 9, shinies = 1),
            group[2].id to SpeciesTally(caught = 9, trophies = 1),
        )
        assertEquals(listOf(1.0, 3.0, 3.0, 63.0, 63.0, 63.0), Casting.speciesWeights(group, tallies, GameConfig.Default))
        assertEquals(List(6) { 3.0 }, Casting.speciesWeights(group, mapOf("gone" to SpeciesTally(caught = 1)), GameConfig.Default))
    }

    @Test
    fun theSpeciesIsDrawnByItsWeight() {
        val group = roster.of(Water.RIVER, Rarity.UNCOMMON)
        val state = state(tallies = group.drop(1).associate { it.id to SpeciesTally(caught = 1) })
        val expected = (3 + 120 * 18 / 19.0).let { it / (it + 18 * 3) }
        assertEquals(expected, rolls(20_000, state = state, config = only(Rarity.UNCOMMON)).share { it.speciesId == group[0].id }, .02)
    }

    // 7. Shiny

    @Test
    fun shinyOddsGrowALittleWithWeeksAndWithEveryDryCatch() {
        fun chance(weeks: Int, dry: Int) = Casting.shinyChance(weeks, dry, GameConfig.Default)
        assertEquals(.02, chance(0, 0), 1e-9)
        assertEquals(.022, chance(5, 0), 1e-9)
        assertEquals(.025, chance(100, 0), 1e-9)
        assertEquals(.12, chance(0, 10), 1e-9)
        assertEquals(.5, chance(0, 50), 0.0)
    }

    @Test
    fun theShinyRollUsesTheTallyOfItsSpecies() {
        val dry = state(tallies = river.associate { it.id to SpeciesTally(caught = 11, dryShiny = 10) })
        assertEquals(.12, rolls(20_000, state = dry).share { it.shiny }, .01)
        assertEquals(.02, rolls(20_000).share { it.shiny }, .005)
    }

    // 8. Size

    @Test
    fun trophyOddsFollowOutcomeAndEveryDryCatch() {
        fun chance(outcome: Outcome, dry: Int) = Casting.trophyChance(outcome, dry, GameConfig.Default)
        listOf(.04, .05, .06, .075).forEachIndexed { index, wanted -> assertEquals(wanted, chance(Outcome.entries[index], 0), 1e-9) }
        assertEquals(.35, chance(Outcome.MATCHED, 10), 1e-9)
        assertEquals(.6, chance(Outcome.BELOW, 50), 0.0)
    }

    @Test
    fun aTrophyRollLiesAboveTheLineAndAnyOtherBelow() {
        val trophies = rolls(2_000, config = sure.copy(trophyBase = 1.0, trophyMax = 1.0)).map { it.sizeRoll!! }
        assertTrue(trophies.all { it >= .95 && it < 1.0 })
        val others = rolls(2_000, config = sure.copy(trophyMax = 0.0)).map { it.sizeRoll!! }
        assertTrue(others.all { it >= 0.0 && it < .95 })
        val dry = state(tallies = river.associate { it.id to SpeciesTally(caught = 11, dryTrophy = 10) })
        assertEquals(.35, rolls(20_000, state = dry).share { it.sizeRoll!! >= .95 }, .015)
    }

    @Test
    fun aBetterSetShiftsTheSizeUp() {
        val config = sure.copy(trophyMax = 0.0)
        val matched = rolls(200, request(outcome = Outcome.MATCHED), config = config).map { it.sizeRoll!! }
        for (outcome in Outcome.entries) {
            val expected = matched.map { (it / .95).pow(1 / GameConfig.Default.sizeShift[outcome.ordinal]) * .95 }
            rolls(200, request(outcome = outcome), config = config).map { it.sizeRoll!! }.zip(expected)
                .forEach { (actual, wanted) -> assertEquals(wanted, actual, 1e-9) }
        }
    }

    // Landing

    private val species = river.first().copy(typicalMm = 300, maxMm = 500)

    private fun land(size: Double, fullRest: Boolean = false) = Casting.land(CastRoll(CastResult.FISH, sizeRoll = size), species, fullRest)

    @Test
    fun aLengthRunsThroughTheFourCorners() {
        assertEquals(Landed(210, false), land(0.0))
        assertEquals(Landed(255, false), land(.25))
        assertEquals(Landed(300, false), land(.5))
        assertEquals(Landed(420, true), land(.95))
        assertEquals(Landed(460, true), land(.975))
        assertEquals(Landed(500, true), land(1.0))
    }

    @Test
    fun aFullRestAddsALittleAndCanMakeATrophy() {
        assertEquals(Landed(305, false), land(.5, fullRest = true))
        assertFalse(land(.94).trophy)
        assertTrue(land(.94, fullRest = true).trophy)
        assertEquals(Landed(500, true), land(.9999, fullRest = true))
    }

    @Test
    fun nothingBecomesUnreachable() {
        val veteran = Water.home.associateWith { WaterProgress(xpOf(30), 20) }
        val state = GameState(veteran, emptyMap(), 0)
        for (home in Water.home) for (landed in listOf(home, Water.HIDDEN)) for (outcome in Outcome.entries - Outcome.RECORD) {
            val source = if (home == Water.OPEN_SEA) CastSource.STEPS else CastSource.SET
            val weights = Casting.rarityWeights(CastRequest(home, source, outcome, 0, 1, 0), landed, state, roster, false, GameConfig.Default)
            assertTrue("$home $landed $outcome: $weights", weights.all { it > 0 })
        }
        assertTrue(Casting.hiddenIsOpen(veteran))
        val someCaught = roster.species.filter { it.no % 2 == 0 }.associate { it.id to SpeciesTally(1, 1, 1) }
        for (water in Water.entries) for (rarity in Rarity.entries) {
            assertTrue(Casting.speciesWeights(roster.of(water, rarity), someCaught, GameConfig.Default).all { it > 0 })
        }
        assertEquals(.5, Casting.shinyChance(0, 50, GameConfig.Default), 0.0)
        for (outcome in Outcome.entries) assertEquals(.6, Casting.trophyChance(outcome, 50, GameConfig.Default), 0.0)
    }
}

/** The xp at which a skill level begins. */
private fun xpOf(level: Int) = 60 * level * (level - 1)
