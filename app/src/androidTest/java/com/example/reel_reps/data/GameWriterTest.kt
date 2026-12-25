package com.example.reel_reps.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.reel_reps.core.game.CastResult
import com.example.reel_reps.core.game.CastSource
import com.example.reel_reps.core.game.CastState
import com.example.reel_reps.core.game.GameConfig
import com.example.reel_reps.core.game.Rarity
import com.example.reel_reps.core.game.Water
import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.Outcome
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.core.logging.SetType
import com.example.reel_reps.core.roster.Habitat
import com.example.reel_reps.core.roster.Roster
import com.example.reel_reps.core.roster.Species
import com.example.reel_reps.core.roster.TypicalBasis
import com.example.reel_reps.core.sprite.SpriteForm
import com.example.reel_reps.core.sprite.SpriteSpec
import com.example.reel_reps.data.db.AppDatabase
import com.example.reel_reps.data.db.FishCatchEntity
import com.example.reel_reps.data.db.GameCastEntity
import com.example.reel_reps.data.db.GameMeta
import com.example.reel_reps.data.db.MetaEntity
import com.example.reel_reps.data.db.StepDayEntity
import com.example.reel_reps.data.game.GameController
import com.example.reel_reps.data.game.GameWriter
import com.example.reel_reps.rest.FakeRestAlarms
import com.example.reel_reps.rest.FakeRestNotifier
import com.example.reel_reps.rest.RestTimer
import com.example.reel_reps.steps.NoSteps
import com.example.reel_reps.steps.StepAccess
import com.example.reel_reps.steps.StepLook
import com.example.reel_reps.steps.StepSource
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** [NOW] is the start of this day in UTC. */
private const val TODAY = NOW / DAY_MS
private const val MINUTE_MS = 60_000L
private const val FULL_REST_SEC = 180

/** Two common animals in each home water, so that every bite is one of them. */
private val testRoster = Roster(
    Water.home.flatMap { water ->
        List(2) { index ->
            Species(
                id = "${water.name.lowercase()}_$index",
                no = index + 1,
                name = "Fish $index",
                scientific = "Piscis $index",
                water = water,
                rarity = Rarity.COMMON,
                typicalMm = 300,
                maxMm = 600,
                typicalBasis = TypicalBasis.PUBLISHED,
                habitat = Habitat.MARINE,
                about = "A fish for a test.",
                sources = emptyList(),
                sprite = SpriteSpec(SpriteForm.seabass),
            )
        }
    },
)

/** Every cast bites. */
private val alwaysBites = GameConfig(bite = List(Outcome.entries.size) { 1.0 }, biteBase = 1.0)

internal fun AppDatabase.writer(
    clock: () -> Long,
    config: GameConfig = alwaysBites,
    roster: suspend () -> Roster = { testRoster },
) = GameWriter(this, WorkoutRepository(this), roster, clock, { ZoneOffset.UTC }, config)

/** The table "What happens to a roll", row by row. */
@RunWith(AndroidJUnit4::class)
class GameWriterTest {
    private lateinit var db: AppDatabase
    private lateinit var workouts: WorkoutRepository
    private lateinit var exercises: ExerciseRepository
    private lateinit var writer: GameWriter
    private lateinit var bench: String
    private var workoutId = 0L
    private var entryId = 0L
    private var now = NOW + 60 * MINUTE_MS

    @Before
    fun setUp() = runBlocking {
        db = inMemoryDatabase()
        workouts = WorkoutRepository(db)
        exercises = ExerciseRepository(db)
        writer = db.writer({ now })
        bench = exercises.createCustom("Bench", MuscleGroup.CHEST, SetKind.WEIGHT_REPS)
        writer.rollMissing() // as at the first start of the app
        begin()
    }

    @After
    fun tearDown() = db.close()

    // Tick

    @Test
    fun aTickIsStoredAsAWaitingRoll() = runBlocking {
        val set = addSet()
        tick(set)

        val cast = cast(set)
        assertEquals(CastState.WAITING, cast.state)
        assertEquals(1L, cast.serial)
        assertEquals(CastSource.SET, cast.source)
        assertEquals(Water.COAST, cast.water)
        assertEquals(workoutId, cast.workoutId)
        assertEquals(bench, cast.exerciseId)
        assertEquals(now, cast.atMs)
        assertEquals(TODAY, cast.epochDay)
        assertEquals(Outcome.MATCHED, cast.outcome)
        assertEquals(GameConfig.Default.setXp[Outcome.MATCHED.ordinal], cast.xp)
        assertTrue(catches().isEmpty())
        assertNotNull(db.metaDao().get(GameMeta.SEED))
    }

    @Test
    fun theFirstCastBitesAndHoldsAFishOfItsWater() = runBlocking {
        val set = addSet()
        tick(set)

        val cast = cast(set)
        assertEquals(CastResult.FISH, cast.result)
        assertEquals(Water.COAST, cast.landedWater)
        assertEquals(Water.COAST, testRoster.byId(cast.speciesId!!)!!.water)
        assertNotNull(cast.sizeRoll)
    }

    @Test
    fun theNextTickLandsTheFishWithTheRestAsItWas() = runBlocking {
        for (restWasOver in listOf(true, false)) {
            val first = addSet()
            tick(first)
            hook(first)
            val second = addSet()
            tick(second, restWasOver)

            assertEquals(CastState.LANDED, cast(first).state)
            assertEquals(CastState.WAITING, cast(second).state)
            val fish = catches().single { it.castId == cast(first).id }
            assertEquals(restWasOver, fish.fullRest)
            assertEquals(false, fish.seen)
            assertEquals("coast_0", fish.speciesId)
            assertEquals(cast(first).epochDay, fish.epochDay)
            assertEquals(cast(first).atMs, fish.atMs)
            writer.landWaiting(fullRest = false)
        }
    }

    @Test
    fun theSecondOfASpeciesKnowsTheBestBefore() = runBlocking {
        repeat(2) {
            val set = addSet()
            tick(set)
            hook(set)
            writer.landWaiting(fullRest = false)
        }

        val ofTheSpecies = catches().filter { it.speciesId == "coast_0" }
        assertNull(ofTheSpecies.first().bestBeforeMm)
        assertEquals(ofTheSpecies[0].lengthMm, ofTheSpecies[1].bestBeforeMm)
    }

    @Test
    fun aFailedRollNeverUndoesTheTick() = runBlocking {
        val set = addSet()
        val broken = db.writer({ now }, roster = { throw IOException("no roster") })

        workouts.setDone(set, now)
        broken.onTicked(set, restWasOver = false)

        assertEquals(now, sets().single { it.id == set }.doneAtMs)
        assertNull(db.gameDao().castOfSet(set))
        writer.rollMissing()
        assertEquals(CastState.WAITING, cast(set).state)
    }

    @Test
    fun aFailedLandingUndoesNothingAndIsMadeUpFor() = runBlocking {
        val first = addSet()
        tick(first)
        hook(first)
        val broken = db.writer({ now }, roster = { throw IOException("no roster") })
        val second = addSet()

        workouts.setDone(second, now)
        broken.onTicked(second, restWasOver = true)

        assertEquals(now, sets().single { it.id == second }.doneAtMs)
        assertEquals(CastState.WAITING, cast(first).state)
        assertTrue(catches().isEmpty())
        writer.landWaiting(fullRest = false)
        assertEquals(cast(first).id, catches().single().castId)
    }

    // Missed roll

    @Test
    fun aKillBetweenTickAndRollIsMadeUpForOnce() = runBlocking {
        val set = addSet()
        val tickedAt = now
        workouts.setDone(set, tickedAt)
        now += DAY_MS

        val afterRestart = db.writer({ now })
        repeat(2) { afterRestart.rollMissing() }

        val cast = db.gameDao().casts().single()
        assertEquals(set, cast.setId)
        assertEquals(tickedAt, cast.atMs)
        assertEquals(TODAY, cast.epochDay)
        assertEquals(CastState.WAITING, cast.state)
    }

    @Test
    fun missedSetsAreRolledInTheOrderTheyWereTicked() = runBlocking {
        val upper = addSet()
        val lower = addSet()
        addSet()
        val warmup = workouts.addSet(entryId, SetType.WARMUP, now)
        workouts.setDone(warmup, now)
        workouts.setDone(lower, now + 1)
        workouts.setDone(upper, now + 2)

        writer.rollMissing()

        assertEquals(listOf(lower, upper), db.gameDao().casts().map { it.setId })
        assertEquals(listOf(1L, 2L), db.gameDao().casts().map { it.serial })
    }

    // The same set again

    @Test
    fun aSecondTickOfTheSameSetRollsNothing() = runBlocking {
        val set = addSet()
        tick(set)
        val rolled = cast(set)

        writer.onTicked(set, restWasOver = true)

        assertEquals(listOf(rolled), db.gameDao().casts())
        assertTrue(catches().isEmpty())
    }

    @Test
    fun anUntickWithdrawsAndANewTickBringsTheSameRollBack() = runBlocking {
        val set = addSet()
        tick(set)
        hook(set)
        val rolled = cast(set)

        untick(set)
        assertEquals(rolled.copy(state = CastState.WITHDRAWN), cast(set))
        writer.landWaiting(fullRest = true)
        assertTrue(catches().isEmpty())

        now += MINUTE_MS
        tick(set, restWasOver = true)
        assertEquals(listOf(rolled), db.gameDao().casts())
        assertTrue(catches().isEmpty())
    }

    @Test
    fun aKillBetweenUntickAndWithdrawalLeavesNoFish() = runBlocking {
        val set = addSet()
        tick(set)
        hook(set)
        workouts.setDone(set, null)

        writer.landWaiting(fullRest = true)

        assertEquals(CastState.WITHDRAWN, cast(set).state)
        assertTrue(catches().isEmpty())
    }

    // Withdrawn before it landed

    @Test
    fun aWarmupGivesNothingUntilItIsANormalSetAgain() = runBlocking {
        val set = addSet()
        tick(set)
        val rolled = cast(set)

        workouts.setType(set, SetType.WARMUP)
        writer.reconcile()
        assertEquals(CastState.WITHDRAWN, cast(set).state)

        workouts.setType(set, SetType.NORMAL)
        writer.reconcile()
        assertEquals(rolled, cast(set))
    }

    @Test
    fun aRemovedSetLeavesAWithdrawnCast() = runBlocking {
        val set = addSet()
        tick(set)
        val rolled = cast(set)

        workouts.removeSet(set)
        writer.reconcile()

        assertEquals(
            listOf(rolled.copy(setId = null, state = CastState.WITHDRAWN)),
            db.gameDao().casts(),
        )
        assertTrue(db.gameDao().xpByWater().isEmpty())
        assertTrue(db.gameDao().setsByWaterAndDay().isEmpty())
    }

    @Test
    fun withdrawnCastsStillUseUpTheCastingSetsAndTheDay() = runBlocking {
        val casting = GameConfig.Default.castingSets
        repeat(casting) {
            val set = addSet()
            tick(set)
            workouts.removeSet(set)
            writer.reconcile()
        }
        val another = addSet()
        tick(another)

        assertEquals(CastResult.NOT_CAST, cast(another).result)
        assertEquals(casting, db.gameDao().setCastsOn(TODAY))
        assertEquals(casting, db.gameDao().setCatchesOn(TODAY))
    }

    @Test
    fun withdrawnCatchesStillCountForTheDay() = runBlocking {
        writer = db.writer({ now }, alwaysBites.copy(dailyCatches = 1))
        val first = addSet()
        tick(first)
        workouts.removeSet(first)
        writer.reconcile()
        val second = addSet()
        tick(second)
        assertEquals(CastResult.FISHED_OUT, cast(second).result)

        // A new day has its own limit.
        now += DAY_MS
        val nextDay = addSet()
        tick(nextDay)
        assertEquals(CastResult.FISH, cast(nextDay).result)
    }

    @Test
    fun aWithdrawnCastKeepsItsBait() = runBlocking {
        db.gameDao().putStepDay(StepDayEntity(TODAY, 2_000, counts = true, castsMade = 0, baitEarned = 1, xp = 10))
        val set = addSet()
        tick(set)
        assertTrue(cast(set).baited)

        untick(set)
        assertEquals(0, db.gameDao().bait())
        val another = addSet()
        tick(another)
        assertEquals(false, cast(another).baited)
    }

    // After it landed

    @Test
    fun aLandedFishStaysWhateverHappensToItsSet() = runBlocking {
        val set = addSet()
        tick(set)
        hook(set)
        writer.landWaiting(fullRest = true)
        val landed = cast(set)
        val fish = catches()
        assertEquals(1, fish.size)

        untick(set)
        assertEquals(landed, cast(set))
        tick(set)
        assertEquals(landed, cast(set))
        workouts.setType(set, SetType.WARMUP)
        writer.reconcile()
        assertEquals(landed, cast(set))
        workouts.removeSet(set)
        writer.reconcile()

        assertEquals(listOf(landed.copy(setId = null)), db.gameDao().casts())
        assertEquals(fish, catches())
        assertEquals(landed.xp, db.gameDao().xpByWater().single().xp)
    }

    // Warm-ups, edits, swaps

    @Test
    fun aTickedWarmupIsRolledWhenItBecomesANormalSet() = runBlocking {
        val set = addSet()
        workouts.setType(set, SetType.WARMUP)
        tick(set)
        assertNull(db.gameDao().castOfSet(set))

        workouts.setType(set, SetType.NORMAL)
        writer.reconcile()

        assertEquals(CastState.WAITING, cast(set).state)
    }

    @Test
    fun rollMissingAlsoRollsAWarmupThatBecameANormalSet() = runBlocking {
        val set = addSet()
        workouts.setType(set, SetType.WARMUP)
        tick(set)

        workouts.setType(set, SetType.NORMAL)
        writer.rollMissing()

        assertEquals(CastState.WAITING, cast(set).state)
        assertEquals(1, db.gameDao().casts().size)
    }

    @Test
    fun editingTheValuesChangesNothing() = runBlocking {
        val set = addSet()
        tick(set)
        val rolled = cast(set)

        workouts.updateSet(set, 200.0, 12, null)
        writer.reconcile()
        writer.rollMissing()
        writer.onTicked(set, restWasOver = false)

        assertEquals(listOf(rolled), db.gameDao().casts())
    }

    @Test
    fun swappingAnExerciseKeepsTheCastsOfItsTickedSets() = runBlocking {
        val set = addSet()
        tick(set)
        val rolled = cast(set)
        val rows = exercises.createCustom("Row", MuscleGroup.BACK, SetKind.WEIGHT_REPS)

        workouts.swapExercise(entryId, rows, now)
        writer.reconcile()

        assertEquals(listOf(rolled), db.gameDao().casts())
    }

    // Finish, and after it

    @Test
    fun aFinishLandsFirstAndLaterEditsAndDeletionChangeNothing() = runBlocking {
        val missed = addSet()
        workouts.setDone(missed, now)
        writer.rollMissing()
        hook(missed)
        writer.landWaiting(fullRest = false)
        workouts.finish(workoutId, now + 1)

        val casts = db.gameDao().casts()
        val fish = catches()
        assertEquals(CastState.LANDED, casts.single().state)
        assertEquals(false, fish.single().fullRest)

        workouts.addDoneSet(entryId)
        workouts.setType(missed, SetType.WARMUP)
        writer.reconcile()
        writer.rollMissing()
        writer.landWaiting(fullRest = true)
        assertEquals(casts, db.gameDao().casts())

        workouts.delete(workoutId)
        writer.reconcile()
        assertEquals(casts.map { it.copy(setId = null, workoutId = null) }, db.gameDao().casts())
        assertEquals(fish, catches())
    }

    @Test
    fun aCastLeftWaitingInAFinishedWorkoutIsNotWithdrawn() = runBlocking {
        val set = addSet()
        tick(set)
        hook(set)
        workouts.finish(workoutId, now + 1)
        workouts.setType(set, SetType.WARMUP)

        writer.reconcile()
        assertEquals(CastState.WAITING, cast(set).state)
        writer.landWaiting(fullRest = false)
        assertEquals(1, catches().size)
    }

    @Test
    fun setsFromBeforeTheGameAreHistoryButNoCasts() = runBlocking {
        workouts.discard(workoutId)
        workouts.logSession(bench, NOW - DAY_MS, 40.0 to 10)
        begin()
        writer.rollMissing()
        assertTrue(db.gameDao().casts().isEmpty())

        val set = addSet()
        workouts.updateSet(set, 50.0, 10, null)
        tick(set)

        assertEquals(Outcome.BEAT, cast(set).outcome)
        assertEquals(GameConfig.Default.setXp[Outcome.BEAT.ordinal], cast(set).xp)
    }

    /** The app is updated in the middle of a workout, and the phone's clock may be changed after it. */
    @Test
    fun setsTickedBeforeTheGameBeganAreNeverRolled() = runBlocking {
        for (clockChange in listOf(0L, -2 * DAY_MS, 2 * DAY_MS)) {
            now = NOW + 60 * MINUTE_MS
            withWorkoutFromBeforeTheGame { old, open, warmup ->
                db.writer({ now }).rollMissing()
                assertTrue(db.gameDao().casts().isEmpty())
                now += clockChange

                // Nor when they are ticked again, or become normal sets only now.
                untick(old)
                tick(old)
                workouts.setType(warmup, SetType.NORMAL)
                writer.reconcile()
                assertTrue(db.gameDao().casts().isEmpty())

                tick(open)
                db.writer({ now }).rollMissing()
                assertEquals(listOf(open), db.gameDao().casts().map { it.setId })
            }
        }
    }

    @Test
    fun aTickThatComesBeforeTheGameHasBegunIsRolledAlone() = runBlocking {
        withWorkoutFromBeforeTheGame { _, open, _ ->
            tick(open)
            assertEquals(listOf(open), db.gameDao().casts().map { it.setId })
        }
    }

    @Test
    fun aGameThatCannotBeginLeavesTheTick() = runBlocking {
        withWorkoutFromBeforeTheGame { _, open, _ ->
            db.openHelper.writableDatabase.execSQL(
                "CREATE TRIGGER no_meta BEFORE INSERT ON meta BEGIN SELECT RAISE(ABORT, 'no'); END",
            )
            tick(open)
            assertEquals(now, sets().single { it.id == open }.doneAtMs)
            assertTrue(db.gameDao().casts().isEmpty())
        }
    }

    /** Like the set table: a set is compared with earlier workouts, not with the set before it. */
    @Test
    fun theWorkoutsOwnSetsAreNoHistory() = runBlocking {
        val first = addSet()
        tick(first)
        val heavier = addSet()
        workouts.updateSet(heavier, 80.0, 10, null)
        tick(heavier)

        assertEquals(Outcome.MATCHED, cast(heavier).outcome)
    }

    // Dice, and exercises without a rest

    @Test
    fun theSeedIsWrittenOnceAndTheSameDiceFallTheSameWay() = runBlocking {
        db.metaDao().put(MetaEntity(GameMeta.SEED, "42"))
        val set = addSet()
        tick(set)
        assertEquals("42", db.metaDao().get(GameMeta.SEED))

        val restored = inMemoryDatabase()
        try {
            val others = WorkoutRepository(restored)
            restored.metaDao().put(MetaEntity(GameMeta.SEED, "42"))
            val exercise = ExerciseRepository(restored).createCustom("Bench", MuscleGroup.CHEST, SetKind.WEIGHT_REPS)
            restored.writer({ now }).rollMissing()
            val workout = others.start(null, "Today", NOW)
            others.logExercise(workout, exercise, now, 40.0 to 10)
            restored.writer({ now }).rollMissing()

            val again = restored.gameDao().casts().single()
            val first = cast(set)
            assertEquals(
                listOf(first.result, first.speciesId, first.sizeRoll, first.shiny),
                listOf(again.result, again.speciesId, again.sizeRoll, again.shiny),
            )
        } finally {
            restored.close()
        }
    }

    @Test
    fun withoutARestTimerTheCastLandsInTheTurnOfTheTick() = runBlocking {
        exercises.setRestSec(bench, 0)
        val set = addSet()
        tick(set, restWasOver = true)

        assertEquals(CastState.LANDED, cast(set).state)
        assertTrue(catches().none { it.fullRest })
    }

    @Test
    fun aFishThatTheRosterDoesNotKnowWaitsAndHoldsUpNoOther() = runBlocking {
        val first = addSet()
        tick(first)
        hook(first, "from_a_later_version")
        val second = addSet()
        workouts.setDone(second, now)
        writer.rollMissing()
        hook(second)

        writer.landWaiting(fullRest = false)

        assertEquals(CastState.WAITING, cast(first).state)
        assertEquals(CastState.LANDED, cast(second).state)
        assertEquals(cast(second).id, catches().single().castId)
    }

    @Test
    fun aClosedRevealIsRemembered() = runBlocking {
        val set = addSet()
        tick(set)
        hook(set)
        writer.landWaiting(fullRest = false)
        val fish = catches().single()

        writer.markSeen(listOf(fish.id))

        assertEquals(fish.copy(seen = true), catches().single())
    }

    // Steps

    @Test
    fun theFirstReadingRemembersItsDay() = runBlocking {
        writer.settleSteps(emptyMap())
        now += DAY_MS
        writer.settleSteps(emptyMap())

        assertEquals("$TODAY", db.metaDao().get(GameMeta.STEPS_SINCE))
    }

    @Test
    fun stepsBecomeCastsThatLandAtOnceAndOnlyOnce() = runBlocking {
        db.metaDao().put(MetaEntity(GameMeta.STEPS_SINCE, "${TODAY - 1}"))
        val read = mapOf(TODAY - 1 to 8_000, TODAY to 4_000)

        repeat(2) { writer.settleSteps(read) }

        val casts = db.gameDao().casts()
        assertEquals(listOf(TODAY - 1, TODAY - 1, TODAY - 1, TODAY), casts.map { it.epochDay })
        for (cast in casts) {
            assertEquals(CastSource.STEPS, cast.source)
            assertEquals(Water.OPEN_SEA, cast.water)
            assertEquals(CastState.LANDED, cast.state)
            assertEquals(0, cast.xp)
            assertEquals(cast.epochDay, cast.atMs / DAY_MS)
        }
        assertEquals(casts.map { it.id }, catches().map { it.castId })
        assertTrue(catches().none { it.fullRest || it.seen })
        assertEquals(listOf(3, 1), db.gameDao().stepDays().map { it.castsMade })
        assertEquals(60, db.gameDao().walkingXp())
        // They are outside the limit of a gym day.
        assertEquals(0, db.gameDao().setCastsOn(TODAY))
    }

    @Test
    fun aFirstReadingWithTheClockSetAheadDoesNotKeepTheSeaClosed() = runBlocking {
        val read = mapOf(TODAY - 1 to 5_000, TODAY to 5_000)
        now += 30 * DAY_MS
        writer.settleSteps(read)
        assertTrue(db.gameDao().casts().isEmpty())

        now -= 30 * DAY_MS
        repeat(2) { writer.settleSteps(read) }

        assertEquals("$TODAY", db.metaDao().get(GameMeta.STEPS_SINCE))
        assertEquals(listOf(TODAY, TODAY), db.gameDao().casts().map { it.epochDay })
        assertEquals(listOf(0, 2), db.gameDao().stepDays().map { it.castsMade })
    }

    @Test
    fun aDayWhoseCastsFailIsPaidLater() = runBlocking {
        val broken = db.writer({ now }, roster = { throw IOException("no roster") })
        broken.settleSteps(mapOf(TODAY to 4_000))
        assertTrue(db.gameDao().stepDays().isEmpty())

        writer.settleSteps(mapOf(TODAY to 4_000))

        assertEquals(1, db.gameDao().stepDays().single().castsMade)
        assertEquals(1, db.gameDao().casts().size)
    }

    /**
     * As version 1 of the app leaves it: a workout in progress with a ticked set, an open one and a ticked
     * warm-up, in a database of its own that no game has touched yet.
     */
    private suspend fun withWorkoutFromBeforeTheGame(test: suspend (old: Long, open: Long, warmup: Long) -> Unit) {
        db.close()
        db = inMemoryDatabase()
        workouts = WorkoutRepository(db)
        exercises = ExerciseRepository(db)
        writer = db.writer({ now })
        bench = exercises.createCustom("Bench", MuscleGroup.CHEST, SetKind.WEIGHT_REPS)
        workoutId = workouts.start(null, "Today", NOW)
        entryId = workouts.logExercise(workoutId, bench, now, 40.0 to 10)
        val old = sets().single().id
        val open = addSet()
        val warmup = workouts.addSet(entryId, SetType.WARMUP, now)
        workouts.setDone(warmup, now)
        test(old, open, warmup)
    }

    private suspend fun begin() {
        workoutId = workouts.start(null, "Today", NOW)
        entryId = workouts.logExercise(workoutId, bench, NOW)
    }

    /** 40 kg × 10, not ticked. */
    private suspend fun addSet(): Long {
        val id = workouts.addSet(entryId, SetType.NORMAL, now)
        workouts.updateSet(id, 40.0, 10, null)
        return id
    }

    private suspend fun sets() = workouts.setsOf(workoutId, entryId)

    private suspend fun tick(setId: Long, restWasOver: Boolean = false) {
        workouts.setDone(setId, now)
        writer.onTicked(setId, restWasOver)
    }

    private suspend fun untick(setId: Long) {
        workouts.setDone(setId, null)
        writer.reconcile()
    }

    private suspend fun hook(setId: Long, speciesId: String = "coast_0") = db.hook(setId, speciesId)

    private suspend fun cast(setId: Long): GameCastEntity = db.gameDao().castOfSet(setId)!!

    private suspend fun catches(): List<FishCatchEntity> = db.gameDao().catches()
}

/** Puts a certain fish on the hook of the set's cast, whatever the dice said. */
private fun AppDatabase.hook(setId: Long, speciesId: String) = openHelper.writableDatabase.execSQL(
    "UPDATE game_cast SET result = 'FISH', landedWater = 'COAST', speciesId = ?, sizeRoll = 0.5, shiny = 0 WHERE setId = ?",
    arrayOf<Any?>(speciesId, setId),
)

@RunWith(AndroidJUnit4::class)
class GameControllerTest {
    private lateinit var db: AppDatabase
    private lateinit var workouts: WorkoutRepository
    private lateinit var scope: CoroutineScope
    private lateinit var writes: WriteQueue
    private lateinit var writer: GameWriter
    private lateinit var restTimer: RestTimer
    private var workoutId = 0L
    private var entryId = 0L

    @Volatile
    private var now = NOW

    @Before
    fun setUp() = runBlocking {
        db = inMemoryDatabase()
        workouts = WorkoutRepository(db)
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        writes = WriteQueue(scope)
        writer = db.writer({ now })
        writer.rollMissing() // as at the first start of the app
        restTimer = RestTimer(db, writes, FakeRestAlarms(), FakeRestNotifier()) { now }
        val bench = ExerciseRepository(db).createCustom("Bench", MuscleGroup.CHEST, SetKind.WEIGHT_REPS)
        workoutId = workouts.start(null, "Today", NOW)
        entryId = workouts.logExercise(workoutId, bench, NOW, 40.0 to 10, 40.0 to 10)
        for (set in workouts.setsOf(workoutId, entryId)) workouts.setDone(set.id, null)
    }

    @After
    fun tearDown() = runBlocking {
        scope.coroutineContext.job.cancelAndJoin()
        db.close()
    }

    @Test
    fun aStartRollsWhatWasMissedAndLandsItWithoutARest() = runBlocking {
        val set = set(0)
        workouts.setDone(set, now)

        controller().start()

        awaitLanded(set)
        assertTrue(db.gameDao().catches().none { it.fullRest })
    }

    @Test
    fun aRestThatRunsOutLandsWithAFullRest() = runBlocking {
        controller().start()
        tickWithRest(set(0))
        assertEquals(CastState.WAITING, db.gameDao().castOfSet(set(0))!!.state)

        now += FULL_REST_SEC * 1_000L

        awaitLanded(set(0))
        assertEquals(true, db.gameDao().catches().single().fullRest)
    }

    @Test
    fun aRestEndedEarlyLandsWithoutTheBonus() = runBlocking {
        controller().start()
        tickWithRest(set(0))
        // Until the controller has seen the rest, it cannot see it end.
        delay(500)

        restTimer.skip()

        awaitLanded(set(0))
        assertEquals(false, db.gameDao().catches().single().fullRest)
    }

    @Test
    fun aRestThatFollowsAnotherDoesNotLandItsOwnCast() = runBlocking {
        controller().start()
        tickWithRest(set(0))
        delay(500)
        now += 1_000
        tickWithRest(set(1))
        delay(1_500)

        assertEquals(CastState.LANDED, db.gameDao().castOfSet(set(0))!!.state)
        assertEquals(CastState.WAITING, db.gameDao().castOfSet(set(1))!!.state)
    }

    /** What the app does after a restore: it skips the rest, whose set has been replaced with the rest of the data. */
    @Test
    fun aRestoreDuringARestLeavesTheRestoredCastWaiting() = runBlocking {
        controller().start()
        tickWithRest(set(0))
        delay(500)
        val backups = BackupManager(db, writes) { now }
        val file = ByteArrayOutputStream().also { backups.export(it) }.toByteArray()

        backups.restore(ByteArrayInputStream(file))
        restTimer.skip()
        delay(1_000)
        writes.addAndAwait { }

        assertNull(restTimer.state.value)
        val restored = db.gameDao().casts().single()
        assertNotNull(restored.setId)
        assertEquals(CastState.WAITING, restored.state)
        assertTrue(db.gameDao().catches().isEmpty())

        writes.addAndAwait { writer.landWaiting(fullRest = false) }
        assertEquals(restored.id, db.gameDao().catches().single().castId)
    }

    @Test
    fun aRestThatRanOutWhileTheAppWasGoneLandsAtTheStart() = runBlocking {
        tickWithRest(set(0))
        now += FULL_REST_SEC * 1_000L
        restTimer = RestTimer(db, writes, FakeRestAlarms(), FakeRestNotifier()) { now }

        controller().start()

        awaitLanded(set(0))
        assertEquals(true, db.gameDao().catches().single().fullRest)
    }

    @Test
    fun stepsAreReadOnceAMinuteAndAtOnceAfterAccessIsGiven() = runBlocking {
        val steps = CountedSteps()
        val controller = controller(steps)
        controller.onAppShown()
        withTimeout(TIMEOUT_MS) { while (steps.asked.get() < 1) delay(10) }
        assertEquals(0, steps.reads.get())

        steps.access = StepAccess.GRANTED
        controller.onAppShown()
        awaitReads(steps, 1)
        controller.onAppShown()
        delay(300)
        assertEquals(1, steps.reads.get())

        now += MINUTE_MS
        controller.onAppShown()
        awaitReads(steps, 2)
        writes.addAndAwait { }
        assertNotNull(db.metaDao().get(GameMeta.STEPS_SINCE))
        assertEquals(GameConfig.Default.averageDays.toLong(), steps.days)
    }

    @Test
    fun aFailedReadingPaysNothingWritesNothingAndCanBeTriedAgainAtOnce() = runBlocking {
        val steps = CountedSteps()
        steps.access = StepAccess.GRANTED
        steps.failing = true
        val controller = controller(steps)
        controller.onAppShown()
        withTimeout(TIMEOUT_MS) { while (steps.asked.get() < 1) delay(10) }
        delay(300)
        writes.addAndAwait { }
        assertNull(db.metaDao().get(GameMeta.STEPS_SINCE))
        assertTrue(db.gameDao().stepDays().isEmpty())

        // The clock has not moved.
        steps.failing = false
        controller.onAppShown()
        awaitReads(steps, 1)
        withTimeout(TIMEOUT_MS) { while (db.metaDao().get(GameMeta.STEPS_SINCE) == null) delay(10) }
    }

    private fun controller(steps: StepSource = NoSteps) =
        GameController(writer, writes, restTimer, steps, scope) { now }

    private suspend fun set(index: Int): Long = workouts.setsOf(workoutId, entryId)[index].id

    /** What the workout screen does in one turn of the queue. Every cast holds a fish. */
    private suspend fun tickWithRest(setId: Long) = writes.addAndAwait {
        val restWasOver = restTimer.state.value?.isOver(now) ?: false
        workouts.setDone(setId, now)
        restTimer.start(FULL_REST_SEC, entryId, setId, now)
        writer.onTicked(setId, restWasOver)
        db.hook(setId, "coast_0")
    }

    private suspend fun awaitLanded(setId: Long) = withTimeout(TIMEOUT_MS) {
        db.gameReadDao().observeCastsOf(workoutId).first { casts ->
            casts.any { it.setId == setId && it.state == CastState.LANDED }
        }
    }

    private suspend fun awaitReads(steps: CountedSteps, count: Int) =
        withTimeout(TIMEOUT_MS) { while (steps.reads.get() < count) delay(10) }

    private class CountedSteps : StepSource {
        @Volatile
        var access = StepAccess.NOT_ASKED_OR_DENIED

        @Volatile
        var failing = false
        val asked = AtomicInteger()
        val reads = AtomicInteger()

        /** How many days the last reading asked for. */
        @Volatile
        var days = 0L

        override suspend fun access(): StepAccess = access.also { asked.incrementAndGet() }

        override suspend fun look(from: LocalDate, to: LocalDate): StepLook =
            if (failing) StepLook.Failed.also { asked.incrementAndGet() } else super.look(from, to)

        override suspend fun stepsPerDay(from: LocalDate, to: LocalDate): Map<Long, Int> {
            days = to.toEpochDay() - from.toEpochDay() + 1
            reads.incrementAndGet()
            return emptyMap()
        }
    }

    private companion object {
        const val TIMEOUT_MS = 10_000L
    }
}
