package com.example.reel_reps.data.game

import com.example.reel_reps.core.game.CastSource
import com.example.reel_reps.core.game.Casting
import com.example.reel_reps.core.game.GameConfig
import com.example.reel_reps.core.game.Skill
import com.example.reel_reps.core.game.SpeciesTally
import com.example.reel_reps.core.game.Walking
import com.example.reel_reps.core.game.Water
import com.example.reel_reps.core.game.WaterProgress
import com.example.reel_reps.core.game.Weeks
import com.example.reel_reps.core.roster.Roster
import com.example.reel_reps.core.roster.Species
import com.example.reel_reps.data.db.AppDatabase
import com.example.reel_reps.data.db.CaughtFish
import com.example.reel_reps.data.db.CreelRow
import com.example.reel_reps.data.db.FishCatchEntity
import com.example.reel_reps.data.db.GameCastEntity
import com.example.reel_reps.data.db.SpeciesStamps
import com.example.reel_reps.data.db.StepDayEntity
import com.example.reel_reps.data.db.TrainingDay
import java.time.Instant
import java.time.ZoneId
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

class RoomGameReads(
    db: AppDatabase,
    private val roster: suspend () -> Roster,
    private val clock: () -> Long,
    private val zone: () -> ZoneId,
) : GameReads {
    private val dao = db.gameReadDao()

    @OptIn(ExperimentalCoroutinesApi::class)
    override val overview: Flow<GameOverview> = reading { roster ->
        today().flatMapLatest { today ->
            val walked = combine(
                dao.observeStepDays().distinctUntilChanged(),
                dao.observeStepsSince().distinctUntilChanged(),
            ) { days, since -> Walked(days, since?.toLongOrNull()) }
            combine(
                dao.observeTraining().distinctUntilChanged(),
                walked,
                dao.observeStamps().distinctUntilChanged(),
                dao.observeBaitSpent().distinctUntilChanged(),
                dao.observeCreel(today).distinctUntilChanged(),
            ) { training, walk, stamps, baitSpent, creel ->
                val steps = walk.stepsOn(today)
                val waters = watersOf(roster, waterProgress(training, walk, today), seaIsOpen = steps != null, stamps)
                overviewOf(roster, waters, steps, baitLeft(walk, baitSpent), creel)
            }
        }
    }

    override fun journal(water: Water): Flow<List<JournalSlot>> = reading { roster ->
        val species = roster.of(water).sortedBy { it.no }
        dao.observeStamps().map { slotsOf(species, it) }
    }

    override fun fish(speciesId: String): Flow<FishDetail?> = reading { roster ->
        val species = roster.byId(speciesId)
        dao.observeCatchesOfSpecies(speciesId).map { catches -> species?.let { detailOf(it, catches) } }
    }

    override val unseen: Flow<List<RevealedFish>> = reading { roster ->
        dao.observeUnseen().map { revealedOf(roster, it) }
    }

    override fun castsOf(workoutId: Long): Flow<List<GameCastEntity>> =
        dao.observeCastsOf(workoutId).distinctUntilChanged().flowOn(Dispatchers.Default)

    override fun catchesOf(workoutId: Long): Flow<List<RevealedFish>> = reading { roster ->
        dao.observeCatchesOfWorkout(workoutId).map { revealedOf(roster, it) }
    }

    private fun <T> reading(rows: (Roster) -> Flow<T>): Flow<T> =
        flow { emitAll(rows(roster())) }.distinctUntilChanged().flowOn(Dispatchers.Default)

    /** The epoch day. It looks at the clock often, because a wait for midnight stands still while the phone sleeps. */
    private fun today(): Flow<Long> = flow {
        while (true) {
            emit(Instant.ofEpochMilli(clock()).atZone(zone()).toLocalDate().toEpochDay())
            delay(LOOK_AT_CLOCK)
        }
    }.distinctUntilChanged()

    private companion object {
        val LOOK_AT_CLOCK = 10.seconds
    }
}

/** What is known of the owner's steps. [since] is the day of the first reading, null before it. */
internal data class Walked(val days: List<StepDayEntity>, val since: Long?) {
    /** Null if steps were never read, or if nothing has counted any for as long as the average looks back. */
    fun stepsOn(today: Long, config: GameConfig = GameConfig.Default): Int? {
        val counted = days.any { it.steps > 0 && it.epochDay > today - config.averageDays && it.epochDay <= today }
        return if (since == null || !counted) null else days.find { it.epochDay == today }?.steps ?: 0
    }
}

internal fun baitLeft(walked: Walked, spent: Int): Int = maxOf(0, walked.days.sumOf { it.baitEarned } - spent)

/** Working sets by week. */
internal fun setsByWeek(training: List<TrainingDay>): Map<Long, Int> =
    training.groupBy { Weeks.of(it.epochDay) }.mapValues { (_, days) -> days.sumOf { it.sets } }

/** Active days by week, from the first reading on. */
internal fun activeDaysByWeek(walked: Walked, config: GameConfig = GameConfig.Default): Map<Long, Int> =
    walked.days
        .filter { walked.since != null && it.epochDay >= walked.since && it.steps >= config.activeDaySteps }
        .groupingBy { Weeks.of(it.epochDay) }
        .eachCount()

/** For the seven home waters. */
internal fun waterProgress(
    training: List<TrainingDay>,
    walked: Walked,
    today: Long,
    config: GameConfig = GameConfig.Default,
): Map<Water, WaterProgress> {
    val week = Weeks.of(today)
    val byWater = training.groupBy { it.water }
    return Water.home.associateWith { water ->
        if (water == Water.OPEN_SEA) {
            WaterProgress(
                walked.days.sumOf { it.xp },
                Weeks.keptUp(activeDaysByWeek(walked, config), week, config.weekActiveDays, config),
            )
        } else {
            val days = byWater[water].orEmpty()
            WaterProgress(days.sumOf { it.xp }, Weeks.keptUp(setsByWeek(days), week, config.weekSets, config))
        }
    }
}

internal fun watersOf(
    roster: Roster,
    progress: Map<Water, WaterProgress>,
    seaIsOpen: Boolean,
    stamps: List<SpeciesStamps>,
): List<WaterOverview> {
    val caught = stamps.mapNotNull { roster.byId(it.speciesId)?.water }.groupingBy { it }.eachCount()
    return Water.entries.map { water ->
        val own = progress[water] ?: WaterProgress(xp = 0, weeksKeptUp = 0)
        WaterOverview(
            water = water,
            skill = Skill.level(own.xp),
            progress = Skill.progress(own.xp),
            weeksKeptUp = own.weeksKeptUp,
            caught = caught[water] ?: 0,
            total = roster.of(water).size,
            open = when (water) {
                Water.OPEN_SEA -> seaIsOpen
                Water.HIDDEN -> Casting.hiddenIsOpen(progress)
                else -> true
            },
        )
    }
}

internal fun overviewOf(
    roster: Roster,
    waters: List<WaterOverview>,
    stepsToday: Int?,
    bait: Int,
    creel: List<CreelRow>,
) = GameOverview(
    waters = waters,
    caughtSpecies = waters.sumOf { it.caught },
    totalSpecies = waters.sumOf { it.total },
    bait = bait,
    creel = creel.mapNotNull { row -> roster.byId(row.speciesId)?.let { CreelFish(it, row.shiny) } },
    dailyCatches = GameConfig.Default.dailyCatches,
    stepsToday = stepsToday,
    stepsToNextBait = Walking.stepsToNextBait(stepsToday ?: 0),
)

internal fun slotsOf(species: List<Species>, stamps: List<SpeciesStamps>): List<JournalSlot> {
    val byId = stamps.associateBy { it.speciesId }
    return species.map {
        val own = byId[it.id]
        JournalSlot(it, caught = own != null, shiny = own?.shiny == true, trophy = own?.trophy == true)
    }
}

/** [catches] in the order they were landed. */
internal fun detailOf(species: Species, catches: List<CaughtFish>): FishDetail {
    val best = catches.maxByOrNull { it.fish.lengthMm }
    return FishDetail(
        species = species,
        tally = tallyOf(catches.map { it.fish }),
        bestCatch = best?.fish,
        bestCaughtOn = best?.caughtOn,
        shinyDay = catches.firstOrNull { it.fish.shiny }?.fish?.epochDay,
        trophyDay = catches.firstOrNull { it.fish.trophy }?.fish?.epochDay,
    )
}

/** [catches] of one species, in the order they were landed. */
internal fun tallyOf(catches: List<FishCatchEntity>): SpeciesTally = SpeciesTally(
    caught = catches.size,
    shinies = catches.count { it.shiny },
    trophies = catches.count { it.trophy },
    dryShiny = if (catches.any { it.shiny }) 0 else catches.size,
    dryTrophy = if (catches.any { it.trophy }) 0 else catches.size,
    bestMm = catches.maxOfOrNull { it.lengthMm } ?: 0,
)

internal fun revealedOf(roster: Roster, catches: List<CaughtFish>): List<RevealedFish> =
    catches.mapNotNull { caught -> roster.byId(caught.fish.speciesId)?.let { RevealedFish(caught.fish, it, caught.caughtOn) } }

private val CaughtFish.caughtOn: String?
    get() = if (fish.source == CastSource.STEPS) Water.OPEN_SEA.feeder else exerciseName
