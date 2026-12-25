package com.example.reel_reps.core.game

import com.example.reel_reps.core.logging.Outcome
import com.example.reel_reps.core.roster.Habitat
import com.example.reel_reps.core.roster.Roster
import com.example.reel_reps.core.roster.Species
import com.example.reel_reps.core.roster.TypicalBasis
import com.example.reel_reps.core.sprite.SpriteForm
import com.example.reel_reps.core.sprite.SpriteSpec
import kotlin.random.Random

/** The owner's habits, as a lifter who has just started again. */
data class Habits(
    val sessionsPerWeek: IntRange = 4..5,
    val setsPerSession: IntRange = 20..30,
    val stepsPerDay: Int = 8_000,
    val stepsSpread: Int = 3_000,
    /** Chance of a record per set, falling in a straight line over the first year. */
    val recordAtStart: Double = .20,
    val recordLater: Double = .02,
)

data class SimResult(
    /** When the given number of species had been caught. */
    val monthOfSpecies: Map<Int, Double>,
    val hiddenOpenMonth: Double?,
    val caught: Int,
    val shinies: Int,
    val trophies: Int,
    /** When 70 species of each water had been caught; without the waters that never got there. */
    val monthOf70: Map<Water, Double>,
)

/** Plays the game with its real rules. Only the lifter is made up. */
object Simulation {
    fun run(
        seed: Long,
        weeks: Int,
        habits: Habits = Habits(),
        roster: Roster = sampleRoster(),
        config: GameConfig = GameConfig.Default,
    ): SimResult = Run(seed, habits, roster, config).play(weeks)
}

private const val DAYS_PER_MONTH = 365.25 / 12
private const val DAYS_PER_YEAR = 365.0
private const val BEAT_SHARE = .25
private const val MATCHED_SHARE = .45

/** A Monday. */
private const val FIRST_DAY = 20_458L

private class Run(private val seed: Long, private val habits: Habits, private val roster: Roster, private val config: GameConfig) {
    private val random = Random(seed)
    private val trained = Water.home.filter { it.group != null }
    private val xp = Water.home.associateWith { 0 }.toMutableMap()
    private val marks = Water.home.associateWith { mutableMapOf<Long, Int>() }
    private val progress = Water.home.associateWith { WaterProgress(0, 0) }.toMutableMap()
    private val tallies = mutableMapOf<String, SpeciesTally>()
    private val steps = mutableMapOf<Long, Int>()
    private val stepDays = mutableMapOf<Long, StepDay>()
    private var baitEarned = 0
    private var baitSpent = 0
    private var serial = 0L
    private var exercises = 0
    private val monthOfSpecies = mutableMapOf<Int, Double>()
    private val monthOf70 = mutableMapOf<Water, Double>()
    private var hiddenOpenMonth: Double? = null

    fun play(weeks: Int): SimResult {
        for (week in 0 until weeks) {
            val gymDays = (0..6).shuffled(random).take(habits.sessionsPerWeek.random(random)).toSet()
            for (weekday in 0..6) {
                val day = FIRST_DAY + week * 7 + weekday
                Water.home.forEach { refresh(it, day) }
                if (weekday in gymDays) train(day)
                walk(day)
                if (hiddenOpenMonth == null && Casting.hiddenIsOpen(progress, config)) hiddenOpenMonth = month(day)
            }
        }
        return SimResult(
            monthOfSpecies, hiddenOpenMonth, tallies.size,
            tallies.values.count { it.shinies > 0 }, tallies.values.count { it.trophies > 0 }, monthOf70,
        )
    }

    /** Three or four sets an exercise; the muscle groups take turns, so that each is trained every week. */
    private fun train(day: Long) {
        var setsLeft = habits.setsPerSession.random(random)
        var casts = 0
        var catches = 0
        while (setsLeft > 0) {
            val water = trained[exercises++ % trained.size]
            val sets = minOf(setsLeft, (3..4).random(random))
            setsLeft -= sets
            for (set in 0 until sets) {
                val outcome = outcome(day)
                val roll = cast(day, CastRequest(water, CastSource.SET, outcome, set, casts, catches), fullRest = true)
                casts++
                if (roll.result == CastResult.FISH) catches++
                xp.merge(water, config.setXp[outcome.ordinal], Int::plus)
                marks.getValue(water).merge(Weeks.of(day), 1, Int::plus)
                refresh(water, day)
            }
        }
    }

    private fun outcome(day: Long): Outcome {
        val year = ((day - FIRST_DAY) / DAYS_PER_YEAR).coerceAtMost(1.0)
        val record = habits.recordAtStart + (habits.recordLater - habits.recordAtStart) * year
        val roll = random.nextDouble()
        return when {
            roll < record -> Outcome.RECORD
            roll < record + BEAT_SHARE -> Outcome.BEAT
            roll < record + BEAT_SHARE + MATCHED_SHARE -> Outcome.MATCHED
            else -> Outcome.BELOW
        }
    }

    /** The app is opened once more in the evening, when the day's steps are all there. */
    private fun walk(day: Long) {
        steps[day] = habits.stepsPerDay + random.nextInt(-habits.stepsSpread, habits.stepsSpread + 1)
        steps.remove(day - config.averageDays - 1)
        for (settled in Walking.settle(steps.toMap(), stepDays.toMap(), day, FIRST_DAY, config)) {
            if (stepDays.put(settled.day.epochDay, settled.day) != settled.day) refreshSea(day)
            repeat(settled.casts) {
                cast(day, CastRequest(Water.OPEN_SEA, CastSource.STEPS, settled.outcome, 0, 0, 0), fullRest = false)
            }
        }
    }

    private fun refreshSea(day: Long) {
        xp[Water.OPEN_SEA] = stepDays.values.sumOf { it.xp }
        baitEarned = stepDays.values.sumOf { it.baitEarned }
        val active = marks.getValue(Water.OPEN_SEA)
        active.clear()
        stepDays.values.filter { it.steps >= config.activeDaySteps }.forEach { active.merge(Weeks.of(it.epochDay), 1, Int::plus) }
        refresh(Water.OPEN_SEA, day)
    }

    private fun refresh(water: Water, day: Long) {
        val needed = if (water == Water.OPEN_SEA) config.weekActiveDays else config.weekSets
        progress[water] = WaterProgress(xp.getValue(water), Weeks.keptUp(marks.getValue(water), Weeks.of(day), needed, config))
    }

    private fun cast(day: Long, request: CastRequest, fullRest: Boolean): CastRoll {
        val roll = Casting.roll(request, GameState(progress, tallies, baitEarned - baitSpent), roster, Dice.forCast(seed, ++serial), config)
        if (roll.baited) baitSpent++
        val species = roll.speciesId?.let(roster::byId) ?: return roll
        val trophy = Casting.land(roll, species, fullRest, config).trophy
        val before = tallies[species.id]
        tallies[species.id] = (before ?: SpeciesTally()).plus(roll.shiny, trophy)
        if (before == null) {
            monthOfSpecies[tallies.size] = month(day)
            if (tallies.keys.count { roster.byId(it)?.water == species.water } == 70) monthOf70[species.water] = month(day)
        }
        return roll
    }

    private fun SpeciesTally.plus(shiny: Boolean, trophy: Boolean) = copy(
        caught = caught + 1,
        shinies = shinies + if (shiny) 1 else 0,
        trophies = trophies + if (trophy) 1 else 0,
        dryShiny = if (shiny || shinies > 0) 0 else dryShiny + 1,
        dryTrophy = if (trophy || trophies > 0) 0 else dryTrophy + 1,
    )

    private fun month(day: Long) = (day - FIRST_DAY + 1) / DAYS_PER_MONTH
}

/** 600 species that differ only in water, rarity and number, as many of each as the real roster has. */
fun sampleRoster(): Roster = Roster(
    Water.entries.flatMap { water ->
        val counts = if (water == Water.HIDDEN) listOf(14, 9, 7, 5, 3, 2) else listOf(28, 19, 13, 9, 6, 5)
        Rarity.entries.flatMap { rarity -> List(counts[rarity.ordinal]) { rarity } }.mapIndexed { index, rarity ->
            Species(
                id = "${water.name.lowercase()}_${index + 1}", no = index + 1, name = "${water.title} ${index + 1}",
                scientific = "Sample", water = water, rarity = rarity, typicalMm = 300, maxMm = 500,
                typicalBasis = TypicalBasis.ESTIMATED, habitat = Habitat.MARINE, about = "A sample.", sources = emptyList(),
                sprite = SpriteSpec(SpriteForm.seabass),
            )
        }
    },
)
