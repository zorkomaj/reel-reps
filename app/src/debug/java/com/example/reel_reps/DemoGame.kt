package com.example.reel_reps

import androidx.room.withTransaction
import com.example.reel_reps.core.game.CastResult
import com.example.reel_reps.core.game.CastSource
import com.example.reel_reps.core.game.CastState
import com.example.reel_reps.core.game.GameConfig
import com.example.reel_reps.core.game.Water
import com.example.reel_reps.core.logging.Outcome
import com.example.reel_reps.core.roster.Species
import com.example.reel_reps.data.db.FishCatchEntity
import com.example.reel_reps.data.db.GameCastEntity
import com.example.reel_reps.data.db.GameMeta
import com.example.reel_reps.data.db.MetaEntity
import com.example.reel_reps.data.db.StepDayEntity
import com.example.reel_reps.data.db.TankPlaceEntity
import com.example.reel_reps.steps.StepAccess
import com.example.reel_reps.steps.StepSource
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.flow.first

/** The mockup's sample of the game, UI spec 6.1 and 6.2, written straight to the tables of a demo's own container. */
internal object DemoGame {
    const val MACKEREL = "scomber_scombrus"
    const val FLOUNDER = "platichthys_flesus"
    private const val CUCKOO_WRASSE = "labrus_mixtus"
    private const val SEABASS = "dicentrarchus_labrax"
    private const val BLACK_SEABREAM = "spondyliosoma_cantharus"
    private const val TODAYS_STEPS = 1_930
    private const val WEEKS = 6

    /** Skill level and how far it is to the next. The Open sea's comes from the steps. */
    private val skills = mapOf(
        Water.STREAM to (6 to .45),
        Water.LAKE to (7 to .6),
        Water.RIVER to (4 to .35),
        Water.MANGROVE to (2 to .5),
        Water.COAST to (6 to .8),
        Water.REEF to (5 to .2),
    )

    private val exercises = mapOf(
        Water.RIVER to "rr_horizontal_leg_press_machine",
        Water.LAKE to DemoRecords.LAT_PULLDOWN,
        Water.COAST to "machine_bench_press",
        Water.REEF to "machine_shoulder_military_press",
        Water.STREAM to "barbell_curl",
        Water.MANGROVE to "plank",
    )

    /** The best lengths in the Coast. */
    private val coastCm = mapOf(
        SEABASS to 46, "sparus_aurata" to 33, MACKEREL to 35, "belone_belone" to 58, "mullus_barbatus" to 19,
        "chelon_labrosus" to 44, "trachurus_trachurus" to 27, BLACK_SEABREAM to 38, "zeus_faber" to 41,
        "chelidonichthys_lucerna" to 36, "labrus_bergylta" to 37, "serranus_scriba" to 21,
    )

    /** How many species are caught elsewhere: 49, with the Coast's 12 the mockup's 61. */
    private val caughtElsewhere = mapOf(
        Water.RIVER to 9, Water.LAKE to 9, Water.REEF to 8, Water.STREAM to 8, Water.MANGROVE to 8, Water.OPEN_SEA to 7,
    )

    /** The favourites, from place 0. */
    private val tank = listOf(
        "belone_belone", "zeus_faber", MACKEREL, "chelidonichthys_lucerna", BLACK_SEABREAM, "mullus_barbatus",
    )

    /** The xp of the 27 days before today, three times over. With today's 9 they make skill 3 and 70 %. */
    private val walkingXp = listOf(14, 22, 30, 18, 26, 12, 31, 20, 28)

    /** The steps of the last 28 days by epoch day. */
    fun steps(): Map<Long, Int> {
        val today = LocalDate.now().toEpochDay()
        val before = (1..27).associate { today - it to walkingXp[(it - 1) % walkingXp.size] * GameConfig.Default.stepsPerXp + it * 7 }
        return before + (today to TODAYS_STEPS)
    }

    /** A cast that is yet to be numbered, and its fish. */
    private class Planned(val cast: GameCastEntity, val fish: FishCatchEntity? = null)

    /** Everything up to today. Without [walking] no steps were ever read. */
    suspend fun sample(container: AppContainer, walking: Boolean = true) {
        val roster = container.rosterAssets.roster()
        val steps = if (walking) steps() else emptyMap()
        val planned = mutableListOf<Planned>()
        for ((water, skill) in skills) planned += training(water, skill.first, skill.second)
        for ((id, cm) in coastCm) planned += coastCatches(roster.byId(id)!!, cm * 10)
        for ((water, count) in caughtElsewhere) {
            // The common ones first, as it would be.
            roster.of(water).sortedBy { it.rarity }.take(count).forEachIndexed { index, species ->
                planned += catch(species, species.typicalMm, daysAgo = 8 + index)
            }
        }
        val config = GameConfig.Default
        val days = steps.map { (day, count) ->
            StepDayEntity(
                epochDay = day,
                steps = count,
                counts = true,
                castsMade = minOf(count / config.stepsPerCast, config.seaCastsPerDay),
                baitEarned = minOf(count / config.stepsPerBait, config.baitPerDay),
                xp = count / config.stepsPerXp,
            )
        }
        // One bait is left over.
        val baited = maxOf(0, days.sumOf { it.baitEarned } - 1)
        container.database.withTransaction {
            container.database.metaDao().put(MetaEntity(GameMeta.SEED, "1"))
            steps.keys.minOrNull()?.let { container.database.metaDao().put(MetaEntity(GameMeta.STEPS_SINCE, "$it")) }
            for (day in days) container.database.gameDao().putStepDay(day)
            val inOrder = planned.sortedBy { it.cast.atMs }
            container.write(inOrder.mapIndexed { index, one -> Planned(one.cast.copy(baited = index < baited), one.fish) })
            fillTank(container)
        }
    }

    /** The mockup's catch: a cuckoo wrasse after a full rest, from the first set of the push day. */
    suspend fun catchToSee(container: AppContainer) = setCatch(container, CUCKOO_WRASSE, 310, shiny = false)

    /** Its shiny one: a mackerel, shorter than the best. */
    suspend fun shinyToSee(container: AppContainer) = setCatch(container, MACKEREL, 320, shiny = true, bestBeforeMm = 350)

    private suspend fun setCatch(container: AppContainer, id: String, lengthMm: Int, shiny: Boolean, bestBeforeMm: Int? = null) {
        sample(container)
        DemoWorkouts.pushDay(container)
        val workout = container.workouts.observeInProgress().first()!!
        val set = workout.exercises.first().sets.first()
        container.workouts.updateSet(set.id, 45.0, 11, null)
        container.workouts.setDone(set.id, System.currentTimeMillis())
        val caught = catch(container.species(id), lengthMm, daysAgo = 0, shiny, seen = false, bestBeforeMm = bestBeforeMm)
        container.write(listOf(caught.of(workout.workout.id, set.id, Outcome.BEAT)))
    }

    /** Catches from the last walks, none of them seen yet. */
    suspend fun seaHaul(container: AppContainer) {
        sample(container)
        val roster = container.rosterAssets.roster()
        val fromTheSea = roster.of(Water.OPEN_SEA).drop(caughtElsewhere.getValue(Water.OPEN_SEA)).take(5)
        val species = fromTheSea.ifEmpty { roster.of(Water.COAST).filter { it.id !in coastCm }.take(5) }
        val known = roster.byId(MACKEREL)!!
        val haul = species.map { catch(it, it.typicalMm, daysAgo = 1, seen = false, source = CastSource.STEPS) } +
            catch(known, 330, daysAgo = 1, shiny = true, seen = false, source = CastSource.STEPS, bestBeforeMm = 350)
        container.write(haul)
    }

    /** The push day finished, with a cast for each of its sets and two fish.. */
    suspend fun finishedWorkout(container: AppContainer) {
        sample(container)
        DemoWorkouts.pushDayFinished(container)
        val workout = container.workouts.get(DemoRecords.newestWorkout(container))!!
        val casts = workout.exercises.flatMapIndexed { exerciseIndex, exercise ->
            exercise.sets.mapIndexed { setIndex, set ->
                val planned = when {
                    exerciseIndex == 0 && setIndex == 0 -> catch(container.species(CUCKOO_WRASSE), 310, daysAgo = 0)
                    exerciseIndex == 1 && setIndex == 1 ->
                        catch(container.species(MACKEREL), 320, daysAgo = 0, shiny = true, bestBeforeMm = 350)
                    else -> Planned(cast(Water.of(exercise.exercise.grp), daysAgo = 0, exerciseId = exercise.exercise.id))
                }
                planned.of(workout.workout.id, set.id, if (exerciseIndex + setIndex == 0) Outcome.BEAT else Outcome.MATCHED)
            }
        }
        container.write(casts)
    }

    /** Three casts a week, which share the xp of the skill between them. */
    private fun training(water: Water, level: Int, progress: Double): List<Planned> {
        val step = GameConfig.Default.levelStep
        val xp = step * level * (level - 1) + (progress * 2 * step * level).toInt()
        val count = WEEKS * 3
        return List(count) { index ->
            Planned(cast(water, daysAgo = 7 + 7 * (index / 3), xp = xp * (index + 1) / count - xp * index / count))
        }
    }

    /** Four of it, or seven sea bass. The best came six days ago, and the mackerel's first shiny one six days earlier. */
    private fun coastCatches(species: Species, bestMm: Int): List<Planned> {
        val mackerel = species.id == MACKEREL
        val daysAgo = if (species.id == SEABASS) listOf(30, 26, 21, 18, 12, 6, 5) else listOf(21, 12, 6, 5)
        var best: Int? = null
        return daysAgo.map { days ->
            val length = if (days == 6) bestMm else bestMm * (100 - days) / 100
            catch(
                species, length, days,
                shiny = mackerel && (days == 12 || days == 6),
                trophy = species.id == BLACK_SEABREAM && days == 6,
                bestBeforeMm = best,
            ).also { best = maxOf(best ?: 0, length) }
        }
    }

    private suspend fun fillTank(container: AppContainer) {
        val catches = container.database.gameDao().catches()
        tank.forEachIndexed { place, id ->
            val best = catches.filter { it.speciesId == id }.maxBy { it.lengthMm }
            container.database.tankDao().put(TankPlaceEntity(place, best.id))
        }
    }

    private fun catch(
        species: Species,
        lengthMm: Int,
        daysAgo: Int,
        shiny: Boolean = false,
        trophy: Boolean = false,
        seen: Boolean = true,
        source: CastSource = if (species.water == Water.OPEN_SEA) CastSource.STEPS else CastSource.SET,
        bestBeforeMm: Int? = null,
    ): Planned {
        val home = if (source == CastSource.STEPS) Water.OPEN_SEA else species.water
        val cast = cast(home, daysAgo, exercises[species.water].takeIf { source == CastSource.SET }).copy(
            source = source,
            result = CastResult.FISH,
            landedWater = species.water,
            speciesId = species.id,
            sizeRoll = if (trophy) .97 else .5,
            shiny = shiny,
        )
        val fish = FishCatchEntity(
            castId = 0,
            speciesId = species.id,
            water = species.water,
            source = source,
            exerciseId = cast.exerciseId,
            lengthMm = lengthMm,
            shiny = shiny,
            trophy = trophy,
            fullRest = source == CastSource.SET,
            atMs = cast.atMs,
            epochDay = cast.epochDay,
            bestBeforeMm = bestBeforeMm,
            seen = seen,
        )
        return Planned(cast, fish)
    }

    /** One that caught nothing. Those of earlier days were made at 18:22, the time in the mockup. */
    private fun cast(water: Water, daysAgo: Int, exerciseId: String? = exercises[water], xp: Int = 0): GameCastEntity {
        val day = LocalDate.now().minusDays(daysAgo.toLong())
        val atMs = if (daysAgo == 0) {
            System.currentTimeMillis()
        } else {
            day.atTime(LocalTime.of(18, 22)).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        }
        return GameCastEntity(
            serial = 0,
            source = CastSource.SET,
            water = water,
            setId = null,
            workoutId = null,
            exerciseId = exerciseId,
            epochDay = day.toEpochDay(),
            atMs = atMs,
            outcome = Outcome.MATCHED,
            xp = xp,
            state = CastState.LANDED,
            result = CastResult.NO_BITE,
            baited = false,
            landedWater = null,
            speciesId = null,
            sizeRoll = null,
            shiny = false,
        )
    }

    private fun Planned.of(workoutId: Long, setId: Long, outcome: Outcome) =
        Planned(
            cast.copy(workoutId = workoutId, setId = setId, outcome = outcome, xp = GameConfig.Default.setXp[outcome.ordinal]),
            fish,
        )

    private suspend fun AppContainer.species(id: String): Species = rosterAssets.roster().byId(id)!!

    private suspend fun AppContainer.write(planned: List<Planned>) = database.withTransaction {
        val game = database.gameDao()
        for (one in planned) {
            val castId = game.insertCast(one.cast.copy(serial = game.nextSerial()))
            one.fish?.let { game.insertCatch(it.copy(castId = castId)) }
        }
    }
}

/** As if the owner had not allowed the steps to be read. */
internal object DeniedSteps : StepSource {
    override suspend fun access() = StepAccess.NOT_ASKED_OR_DENIED
    override suspend fun stepsPerDay(from: LocalDate, to: LocalDate): Map<Long, Int> = emptyMap()
}
