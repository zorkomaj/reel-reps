package com.example.reel_reps.data.game

import android.util.Log
import androidx.room.withTransaction
import com.example.reel_reps.core.game.CastRequest
import com.example.reel_reps.core.game.CastResult
import com.example.reel_reps.core.game.CastRoll
import com.example.reel_reps.core.game.CastSource
import com.example.reel_reps.core.game.CastState
import com.example.reel_reps.core.game.Casting
import com.example.reel_reps.core.game.Dice
import com.example.reel_reps.core.game.GameConfig
import com.example.reel_reps.core.game.GameState
import com.example.reel_reps.core.game.SetOutcome
import com.example.reel_reps.core.game.SpeciesTally
import com.example.reel_reps.core.game.StepDay
import com.example.reel_reps.core.game.StepSettlement
import com.example.reel_reps.core.game.Walking
import com.example.reel_reps.core.game.Water
import com.example.reel_reps.core.game.WaterProgress
import com.example.reel_reps.core.game.Weeks
import com.example.reel_reps.core.logging.Outcome
import com.example.reel_reps.core.logging.SetPerf
import com.example.reel_reps.core.roster.Roster
import com.example.reel_reps.data.WorkoutRepository
import com.example.reel_reps.data.db.AppDatabase
import com.example.reel_reps.data.db.FishCatchEntity
import com.example.reel_reps.data.db.GameCastEntity
import com.example.reel_reps.data.db.GameMeta
import com.example.reel_reps.data.db.MetaEntity
import com.example.reel_reps.data.db.SetToRoll
import com.example.reel_reps.data.db.StepDayEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.random.Random
import kotlinx.coroutines.CancellationException

/**
 * Rolls, lands and withdraws casts. Every function only from within a queued write, and never inside
 * the transaction of a logged set: the set is saved first, by itself. What fails here is logged and not
 * thrown, so that it cannot stop the tick, removal or finish it belongs to. [rollMissing] makes up for it.
 */
class GameWriter(
    private val db: AppDatabase,
    private val workouts: WorkoutRepository,
    private val roster: suspend () -> Roster,
    private val clock: () -> Long,
    private val zone: () -> ZoneId,
    private val config: GameConfig = GameConfig.Default,
) {
    private val game = db.gameDao()
    private val meta = db.metaDao()
    private val oldTicks = OldTicks(db)

    /**
     * After the tick of [setId] is committed: lands what is still waiting, then rolls. Without a rest
     * timer there is nothing to wait for, so the new cast lands too.
     */
    suspend fun onTicked(setId: Long, restWasOver: Boolean) {
        land(fullRest = restWasOver, exceptSetId = setId)
        rollMissing(justTicked = setId)
        orLog("land a cast without a rest") {
            val restSec = game.restSecOf(setId)
            if (restSec != null && restSec <= 0) land(fullRest = false)
        }
    }

    /**
     * WAITING <-> WITHDRAWN by what the sets are now. Call it after an un-tick, a change of kind and a
     * removal. A ticked warm-up that has become a normal set for the first time is rolled.
     */
    suspend fun reconcile() = rollMissing()

    suspend fun landWaiting(fullRest: Boolean) = land(fullRest)

    /**
     * At the end of the rest that the tick of [setId] started. If that set is gone or no longer ticked, as
     * after a restore of a backup, the casts that wait now did not wait for this rest, and go on waiting.
     */
    suspend fun landAfterRest(setId: Long, fullRest: Boolean) = orLog("land after a rest") {
        if (game.isTicked(setId)) land(fullRest)
    }

    /**
     * Rolls the done normal sets of the workout in progress that have no cast, but none of [OldTicks]. The
     * first call of all, at the first start after an install or update, is where the game begins.
     */
    suspend fun rollMissing() = rollMissing(justTicked = null)

    private suspend fun rollMissing(justTicked: Long?) {
        orLog("compare the casts with their sets") { matchSets() }
        orLog("find the sets without a cast") {
            val old = oldTicks.ids() ?: oldTicks.remember(exceptSetId = justTicked)
            for (set in game.setsToRoll()) if (set.setId !in old) orLog("roll a cast") { roll(set) }
        }
    }

    /** Stores the days, and rolls and lands their casts, whose sizes have no rest bonus. */
    suspend fun settleSteps(read: Map<Long, Int>) = orLog("settle the steps") {
        val today = dayOf(clock())
        val stored = stepsSince()
        val since = Walking.sinceDay(stored, today)
        if (since != stored) meta.put(MetaEntity(GameMeta.STEPS_SINCE, "$since"))
        val known = game.stepDays().associate {
            it.epochDay to StepDay(it.epochDay, it.steps, it.counts, it.castsMade, it.baitEarned, it.xp)
        }
        for (settlement in Walking.settle(read, known, today, since, config)) {
            val unchanged = settlement.casts == 0 && settlement.day == known[settlement.day.epochDay]
            if (!unchanged) orLog("settle a day of steps") { settle(settlement) }
        }
    }

    suspend fun markSeen(catchIds: List<Long>) = orLog("mark a catch as seen") { game.markSeen(catchIds) }

    private suspend fun matchSets() = db.withTransaction {
        game.withdrawUndone()
        game.bringBackRedone()
    }

    /** First withdraws what was un-ticked just before the app was killed: that must not become a fish. */
    private suspend fun land(fullRest: Boolean, exceptSetId: Long? = null) = orLog("land the waiting casts") {
        matchSets()
        for (cast in game.castsIn(CastState.WAITING)) {
            if (exceptSetId == null || cast.setId != exceptSetId) orLog("land a cast") { land(cast, fullRest) }
        }
    }

    /** A fish that this version's roster does not know goes on waiting for one that does. */
    private suspend fun land(cast: GameCastEntity, fullRest: Boolean) {
        val hooked = cast.speciesId.takeIf { cast.result == CastResult.FISH }
        val species = hooked?.let { roster().byId(it) }
        if (cast.result == CastResult.FISH && species == null) {
            Log.w(TAG, "The roster has no $hooked")
            return
        }
        db.withTransaction {
            game.setState(cast.id, CastState.LANDED)
            if (species != null) {
                val roll = CastRoll(cast.result, cast.baited, cast.landedWater, species.id, cast.sizeRoll, cast.shiny)
                val landed = Casting.land(roll, species, fullRest, config)
                game.insertCatch(
                    FishCatchEntity(
                        castId = cast.id,
                        speciesId = species.id,
                        water = cast.landedWater ?: species.water,
                        source = cast.source,
                        exerciseId = cast.exerciseId,
                        lengthMm = landed.lengthMm,
                        shiny = cast.shiny,
                        trophy = landed.trophy,
                        fullRest = fullRest,
                        // The day it bit, which is the day whose limit it counts for.
                        atMs = cast.atMs,
                        epochDay = cast.epochDay,
                        bestBeforeMm = game.bestLength(species.id),
                        seen = false,
                    ),
                )
            }
        }
    }

    private suspend fun roll(set: SetToRoll) {
        val animals = roster()
        val perf = SetPerf(set.kind, set.weightKg, set.reps, set.durationSec)
        val history = workouts.history(set.exerciseId, excludingWorkoutId = set.workoutId)
        val outcome = SetOutcome.of(perf, set.setNumber, history, set.startedAtMs)
        val cast = Unrolled(
            source = CastSource.SET,
            water = Water.of(set.grp),
            epochDay = dayOf(set.doneAtMs),
            atMs = set.doneAtMs,
            outcome = outcome,
            xp = config.setXp[outcome.ordinal],
            setId = set.setId,
            workoutId = set.workoutId,
            exerciseId = set.exerciseId,
        )
        db.withTransaction { store(cast, game.castsOfExercise(set.workoutId, set.exerciseId), animals) }
    }

    /** The day and its casts are stored together or not at all, so that no day can pay twice. */
    private suspend fun settle(settlement: StepSettlement) {
        val animals = if (settlement.casts > 0) roster() else Roster(emptyList())
        val day = settlement.day
        val dayEndMs = LocalDate.ofEpochDay(day.epochDay + 1).atStartOfDay(zone()).toInstant().toEpochMilli() - 1
        db.withTransaction {
            game.putStepDay(
                StepDayEntity(day.epochDay, day.steps, day.counts, day.castsMade, day.baitEarned, day.xp),
            )
            repeat(settlement.casts) {
                val cast = Unrolled(
                    source = CastSource.STEPS,
                    water = Water.OPEN_SEA,
                    epochDay = day.epochDay,
                    atMs = minOf(clock(), dayEndMs),
                    outcome = settlement.outcome,
                    xp = 0,
                )
                land(store(cast, castsOfExercise = 0, animals), fullRest = false)
            }
        }
    }

    private class Unrolled(
        val source: CastSource,
        val water: Water,
        val epochDay: Long,
        val atMs: Long,
        val outcome: Outcome,
        val xp: Int,
        val setId: Long? = null,
        val workoutId: Long? = null,
        val exerciseId: String? = null,
    )

    /** Rolls with the dice of the next serial number. Only within a transaction, so that each is used once. */
    private suspend fun store(cast: Unrolled, castsOfExercise: Int, animals: Roster): GameCastEntity {
        val serial = game.nextSerial()
        val request = CastRequest(
            water = cast.water,
            source = cast.source,
            outcome = cast.outcome,
            castsOfExercise = castsOfExercise,
            castsToday = game.setCastsOn(cast.epochDay),
            catchesToday = game.setCatchesOn(cast.epochDay),
        )
        val roll = Casting.roll(request, stateOn(cast.epochDay), animals, Dice.forCast(seed(), serial), config)
        val row = GameCastEntity(
            serial = serial,
            source = cast.source,
            water = cast.water,
            setId = cast.setId,
            workoutId = cast.workoutId,
            exerciseId = cast.exerciseId,
            epochDay = cast.epochDay,
            atMs = cast.atMs,
            outcome = cast.outcome,
            xp = cast.xp,
            state = CastState.WAITING,
            result = roll.result,
            baited = roll.baited,
            landedWater = roll.landedWater,
            speciesId = roll.speciesId,
            sizeRoll = roll.sizeRoll,
            shiny = roll.shiny,
        )
        return row.copy(id = game.insertCast(row))
    }

    private suspend fun seed(): Long = meta.get(GameMeta.SEED)?.toLongOrNull()
        ?: Random.nextLong().also { meta.put(MetaEntity(GameMeta.SEED, "$it")) }

    private suspend fun stepsSince(): Long? = meta.get(GameMeta.STEPS_SINCE)?.toLongOrNull()

    private suspend fun stateOn(epochDay: Long): GameState {
        val week = Weeks.of(epochDay)
        val xp = game.xpByWater().associate { it.water to it.xp }
        val sets = game.setsByWaterAndDay().groupBy { it.water }
        val activeDays = stepsSince()?.let { game.activeDays(it, config.activeDaySteps) }.orEmpty()
        val waters = Water.home.associateWith { water ->
            if (water == Water.OPEN_SEA) {
                val marks = activeDays.groupingBy(Weeks::of).eachCount()
                WaterProgress(game.walkingXp(), weeksKeptUp(marks, week, config.weekActiveDays))
            } else {
                val marks = sets[water].orEmpty().groupBy { Weeks.of(it.epochDay) }.mapValues { (_, days) -> days.sumOf { it.sets } }
                WaterProgress(xp[water] ?: 0, weeksKeptUp(marks, week, config.weekSets))
            }
        }
        // Until the first shiny or trophy every catch was a dry one, and from then on none is counted.
        val tallies = game.catchesBySpecies().associate {
            it.speciesId to SpeciesTally(
                caught = it.caught,
                shinies = it.shinies,
                trophies = it.trophies,
                dryShiny = if (it.shinies == 0) it.caught else 0,
                dryTrophy = if (it.trophies == 0) it.caught else 0,
                bestMm = it.bestMm,
            )
        }
        return GameState(waters, tallies, maxOf(0, game.bait()))
    }

    /** As of [week]: a walk of last week may be settled after one of this week. */
    private fun weeksKeptUp(marks: Map<Long, Int>, week: Long, needed: Int): Int =
        Weeks.keptUp(marks.filterKeys { it <= week }, week, needed, config)

    private fun dayOf(ms: Long): Long = Instant.ofEpochMilli(ms).atZone(zone()).toLocalDate().toEpochDay()

    private suspend fun orLog(what: String, work: suspend () -> Unit) {
        try {
            work()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Could not $what", e)
        }
    }

    private companion object {
        const val TAG = "ReelReps"
    }
}
