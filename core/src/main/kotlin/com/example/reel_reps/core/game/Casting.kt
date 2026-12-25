package com.example.reel_reps.core.game

import com.example.reel_reps.core.logging.Outcome
import com.example.reel_reps.core.roster.Roster
import com.example.reel_reps.core.roster.Species
import kotlin.math.pow
import kotlin.math.roundToInt

/** What a cast brings up. Every decision takes one number from the dice, always in the same order. */
object Casting {
    private val untrained = WaterProgress(xp = 0, weeksKeptUp = 0)
    private val neverCaught = SpeciesTally()

    /** The largest place in a species' sizes: just short of its maximum length. */
    private const val LARGEST = .9999

    /** Where the typical length lies, and how much of it the smallest has. */
    private const val TYPICAL_AT = .5
    private const val SMALLEST_SHARE = .7

    /** How far a trophy begins on the way from the typical to the maximum length. */
    private const val TROPHY_SHARE = .6

    fun roll(
        request: CastRequest,
        state: GameState,
        roster: Roster,
        dice: Dice,
        config: GameConfig = GameConfig.Default,
    ): CastRoll {
        if (request.castsOfExercise >= config.castingSets) return CastRoll(CastResult.NOT_CAST)
        if (request.source == CastSource.SET && request.catchesToday >= config.dailyCatches) return CastRoll(CastResult.FISHED_OUT)

        val home = state.waters[request.water] ?: untrained
        val baited = state.bait > 0
        val noBite = CastRoll(CastResult.NO_BITE, baited)
        val firstOfDay = request.source == CastSource.SET && request.castsToday == 0
        if (!firstOfDay && dice.next() >= biteChance(request.outcome, home, config)) return noBite

        val hidden = hiddenIsOpen(state.waters, config) && roster.of(Water.HIDDEN).isNotEmpty() && dice.next() < config.hiddenChance
        val water = if (hidden) Water.HIDDEN else request.water
        val rarity = dice.pick(Rarity.entries, rarityWeights(request, water, state, roster, baited, config)) ?: return noBite
        val group = roster.of(water, rarity)
        val species = dice.pick(group, speciesWeights(group, state.tallies, config)) ?: return noBite

        val tally = state.tallies[species.id] ?: neverCaught
        val shiny = dice.next() < shinyChance(home.weeksKeptUp, tally.dryShiny, config)
        val trophy = dice.next() < trophyChance(request.outcome, tally.dryTrophy, config)
        val sizeRoll = if (trophy) {
            config.trophyFrom + dice.next() * (1 - config.trophyFrom)
        } else {
            dice.next().pow(1 / config.sizeShift[request.outcome.ordinal]) * config.trophyFrom
        }
        return CastRoll(CastResult.FISH, baited, water, species.id, sizeRoll, shiny)
    }

    /** Whether a rarity can bite at all. [home] is the water the cast was made in, also when it lands in the hidden one. */
    fun isOpen(
        rarity: Rarity,
        home: WaterProgress,
        source: CastSource,
        outcome: Outcome,
        config: GameConfig = GameConfig.Default,
    ): Boolean {
        // A record number of steps opens nothing: that would reward overdoing it.
        val record = source == CastSource.SET && outcome == Outcome.RECORD
        return when (rarity) {
            Rarity.COMMON, Rarity.UNCOMMON, Rarity.RARE -> true
            Rarity.EPIC -> Skill.level(home.xp, config) >= config.epicSkill
            Rarity.LEGENDARY -> record || home.weeksKeptUp >= config.legendaryWeeks
            Rarity.ABYSSAL ->
                Skill.level(home.xp, config) >= config.abyssalSkill && (record || home.weeksKeptUp >= config.abyssalWeeks)
        }
    }

    fun hiddenIsOpen(waters: Map<Water, WaterProgress>, config: GameConfig = GameConfig.Default): Boolean =
        Water.home.all { Skill.level((waters[it] ?: untrained).xp, config) >= config.hiddenSkill }

    /** The fish of a [roll] whose result is FISH. Without a size it has the typical length. */
    fun land(
        roll: CastRoll,
        species: Species,
        fullRest: Boolean,
        config: GameConfig = GameConfig.Default,
    ): Landed {
        val place = minOf(LARGEST, (roll.sizeRoll ?: TYPICAL_AT) + if (fullRest) config.fullRestBonus else 0.0)
        val typical = species.typicalMm.toDouble()
        val max = species.maxMm.toDouble()
        val trophyLength = typical + TROPHY_SHARE * (max - typical)
        val length = when {
            place < TYPICAL_AT -> between(place, 0.0, SMALLEST_SHARE * typical, TYPICAL_AT, typical)
            place < config.trophyFrom -> between(place, TYPICAL_AT, typical, config.trophyFrom, trophyLength)
            else -> between(place, config.trophyFrom, trophyLength, 1.0, max)
        }
        return Landed(length.roundToInt(), trophy = place >= config.trophyFrom)
    }

    private fun between(x: Double, x0: Double, y0: Double, x1: Double, y1: Double) = y0 + (x - x0) / (x1 - x0) * (y1 - y0)

    private fun biteChance(outcome: Outcome, home: WaterProgress, config: GameConfig): Double {
        val skill = config.biteBase + config.bitePerSkill * Skill.level(home.xp, config)
        return config.bite[outcome.ordinal] * minOf(config.biteSkillMax, skill)
    }

    /** One weight for each rarity; 0 for what cannot bite. [water] is where the cast lands. */
    internal fun rarityWeights(
        request: CastRequest,
        water: Water,
        state: GameState,
        roster: Roster,
        baited: Boolean,
        config: GameConfig,
    ): List<Double> {
        val home = state.waters[request.water] ?: untrained
        val skill = 1 + config.skillFactor * minOf(Skill.level(home.xp, config), config.skillFactorCap)
        val betterOdds = skill * if (baited) config.baitFactor else 1.0
        return Rarity.entries.map { rarity ->
            val group = roster.of(water, rarity)
            if (group.isEmpty() || !isOpen(rarity, home, request.source, request.outcome, config)) return@map 0.0
            val complete = group.all { state.tallies.hasCaught(it) }
            config.weight[rarity.ordinal] * config.outcomeFactor[rarity.ordinal][request.outcome.ordinal] *
                (if (rarity == Rarity.COMMON) 1.0 else betterOdds) * if (complete) config.completeFactor else 1.0
        }
    }

    /** One weight for each of [species], which are all of one water and rarity. */
    internal fun speciesWeights(species: List<Species>, tallies: Map<String, SpeciesTally>, config: GameConfig): List<Double> {
        val caughtShare = species.count { tallies.hasCaught(it) }.toDouble() / species.size
        return species.map {
            val tally = tallies[it.id] ?: neverCaught
            when {
                tally.caught == 0 -> config.uncaughtWeight + config.uncaughtGrowth * caughtShare
                tally.shinies == 0 || tally.trophies == 0 -> config.missingStampWeight
                else -> 1.0
            }
        }
    }

    internal fun shinyChance(weeksKeptUp: Int, dry: Int, config: GameConfig): Double {
        val weeks = 1 + minOf(config.shinyWeeksMax, config.shinyPerWeek * weeksKeptUp)
        return minOf(config.shinyMax, config.shinyBase * weeks + config.shinyCreep * dry)
    }

    internal fun trophyChance(outcome: Outcome, dry: Int, config: GameConfig): Double =
        minOf(config.trophyMax, config.trophyBase * config.trophyOutcome[outcome.ordinal] + config.trophyCreep * dry)

    private fun Map<String, SpeciesTally>.hasCaught(species: Species) = (this[species.id]?.caught ?: 0) > 0

    /** Null when nothing has a weight. */
    private fun <T> Dice.pick(from: List<T>, weights: List<Double>): T? {
        val total = weights.sum()
        if (total <= 0) return null
        var left = next() * total
        for ((index, weight) in weights.withIndex()) {
            left -= weight
            if (left < 0) return from[index]
        }
        return from[weights.indexOfLast { it > 0 }] // rounding used up the last weight
    }
}
