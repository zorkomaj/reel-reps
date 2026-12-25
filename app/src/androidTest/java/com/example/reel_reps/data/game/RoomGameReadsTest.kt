package com.example.reel_reps.data.game

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.reel_reps.core.game.CastResult
import com.example.reel_reps.core.game.CastSource
import com.example.reel_reps.core.game.CastState
import com.example.reel_reps.core.game.Rarity
import com.example.reel_reps.core.game.Water
import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.Outcome
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.core.roster.Habitat
import com.example.reel_reps.core.roster.Roster
import com.example.reel_reps.core.roster.Species
import com.example.reel_reps.core.roster.TypicalBasis
import com.example.reel_reps.core.sprite.SpriteForm
import com.example.reel_reps.core.sprite.SpriteSpec
import com.example.reel_reps.data.DAY_MS
import com.example.reel_reps.data.NOW
import com.example.reel_reps.data.WorkoutRepository
import com.example.reel_reps.data.db.AppDatabase
import com.example.reel_reps.data.db.ExerciseEntity
import com.example.reel_reps.data.db.FishCatchEntity
import com.example.reel_reps.data.db.GameCastEntity
import com.example.reel_reps.data.db.GameMeta
import com.example.reel_reps.data.db.MetaEntity
import com.example.reel_reps.data.db.StepDayEntity
import com.example.reel_reps.data.inMemoryDatabase
import java.time.ZoneOffset
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** [TODAY] is a Wednesday. */
@RunWith(AndroidJUnit4::class)
class RoomGameReadsTest {
    private lateinit var db: AppDatabase
    private lateinit var workouts: WorkoutRepository
    private lateinit var reads: RoomGameReads
    private val now = AtomicLong(NOW)

    @Before
    fun setUp() = runBlocking {
        db = inMemoryDatabase()
        workouts = WorkoutRepository(db)
        reads = reads(Roster(listOf(BREAM, BASS, CARP, TUNA, INVENTED)))
        db.exerciseDao().insertOrIgnore(
            listOf(ExerciseEntity(BENCH, "Bench Press", MuscleGroup.CHEST, null, SetKind.WEIGHT_REPS)),
        )
        Unit
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun aNewGameIsEmpty() = runTest {
        val overview = reads.overview.first()

        assertEquals(Water.entries.toList(), overview.waters.map { it.water })
        assertTrue(overview.waters.all { it.skill == 1 && it.progress == 0f && it.weeksKeptUp == 0 && it.caught == 0 })
        assertEquals(listOf(1, 0, 2, 0, 0, 0, 1, 1), overview.waters.map { it.total })
        assertEquals(Water.entries - Water.OPEN_SEA - Water.HIDDEN, overview.waters.filter { it.open }.map { it.water })
        assertEquals(0 to 5, overview.caughtSpecies to overview.totalSpecies)
        assertEquals(0, overview.bait)
        assertEquals(emptyList<CreelFish>(), overview.creel)
        assertNull(overview.stepsToday)
        assertEquals(listOf(BASS, BREAM), reads.journal(Water.COAST).first().map { it.species })
        assertEquals(0, reads.fish(BASS.id).first()!!.tally.caught)
        assertEquals(emptyList<RevealedFish>(), reads.unseen.first())
    }

    /** Needs the catch rules. */
    @Test
    fun skillAndWeeksComeFromCastsThatWereNotWithdrawn() = runTest {
        cast(xp = 470, day = TODAY - 7)
        cast(xp = 5, day = TODAY - 7)
        cast(xp = 5, day = TODAY - 7, state = CastState.WAITING)
        repeat(2) { cast(xp = 0, day = TODAY) }
        cast(xp = 1_000, day = TODAY, state = CastState.WITHDRAWN)

        val coast = water(Water.COAST)

        // Level 3 goes from 360 to 720 xp.
        assertEquals(3, coast.skill)
        assertEquals(120f / 360f, coast.progress, .001f)
        assertEquals(1, coast.weeksKeptUp)

        cast(xp = 0, day = TODAY)
        assertEquals(2, water(Water.COAST).weeksKeptUp)
    }

    /** Needs the catch rules. */
    @Test
    fun theOpenSeaLivesFromSteps() = runTest {
        db.metaDao().put(MetaEntity(GameMeta.STEPS_SINCE, "${TODAY - 9}"))
        // Monday to Thursday of last week, and a day before the first reading.
        for (day in TODAY - 9..TODAY - 6) walk(day, steps = 5_000, xp = 25, bait = 2)
        walk(TODAY - 10, steps = 20_000)
        walk(TODAY, steps = 1_930, xp = 20)
        cast(source = CastSource.STEPS, water = Water.OPEN_SEA, day = TODAY - 6, xp = 0, baited = true)
        cast(baited = true, state = CastState.WITHDRAWN)

        val overview = reads.overview.first()
        val sea = overview.waters.single { it.water == Water.OPEN_SEA }

        assertTrue(sea.open)
        assertEquals(2, sea.skill)
        assertEquals(1, sea.weeksKeptUp)
        assertEquals(6, overview.bait)
        assertEquals(1_930, overview.stepsToday)
    }

    /** Needs the step rules. */
    @Test
    fun stepsToTheNextBait() = runTest {
        db.metaDao().put(MetaEntity(GameMeta.STEPS_SINCE, "$TODAY"))
        walk(TODAY, steps = 1_930)

        assertEquals(70, reads.overview.first().stepsToNextBait)
    }

    /** Needs the catch rules. */
    @Test
    fun theHiddenWaterOpensOnceAllSevenAreSkilled() = runTest {
        // Level 10 starts at 5400 xp.
        for (water in Water.home - Water.OPEN_SEA) cast(water = water, xp = 5_400)
        assertFalse(water(Water.HIDDEN).open)

        walk(TODAY, steps = 0, xp = 5_400)
        assertTrue(water(Water.HIDDEN).open)
    }

    @Test
    fun theCreelHoldsTheSetCatchesOfToday() = runTest {
        catch(BASS, day = TODAY - 1)
        catch(BREAM, shiny = true)
        catch(BASS)
        catch(TUNA, source = CastSource.STEPS)
        catch(BASS, id = "gone")

        val overview = reads.overview.first()

        assertEquals(listOf(CreelFish(BREAM, shiny = true), CreelFish(BASS, shiny = false)), overview.creel)
        assertEquals(3, overview.caughtSpecies)
        assertEquals(2, overview.waters.single { it.water == Water.COAST }.caught)

        now.addAndGet(DAY_MS)
        assertEquals(emptyList<CreelFish>(), reads.overview.first().creel)
    }

    @Test
    fun aNewDayEmptiesTheCreelWhileTheScreenIsOpen() = runBlocking {
        catch(BASS)
        val shown = CompletableDeferred<Unit>()
        val watching = launch(Dispatchers.Default) {
            reads.overview.onEach { if (it.creel.size == 1) shown.complete(Unit) }.first { it.creel.isEmpty() }
        }

        withTimeout(30_000) {
            shown.await()
            now.addAndGet(DAY_MS)
            watching.join()
        }
    }

    @Test
    fun theJournalShowsEveryStampEverEarned() = runTest {
        catch(BASS, shiny = true)
        catch(BASS, trophy = true)
        catch(BASS)
        catch(BASS, id = "gone")

        assertEquals(
            listOf(
                JournalSlot(BASS, caught = true, shiny = true, trophy = true),
                JournalSlot(BREAM, caught = false, shiny = false, trophy = false),
            ),
            reads.journal(Water.COAST).first(),
        )
        assertEquals(emptyList<JournalSlot>(), reads.journal(Water.LAKE).first())
    }

    @Test
    fun aFishKnowsItsBestCatch() = runTest {
        catch(BASS, mm = 300, day = TODAY - 5)
        catch(BASS, mm = 420, day = TODAY - 4)
        catch(BASS, mm = 310, day = TODAY - 3, shiny = true)
        catch(BASS, mm = 420, day = TODAY - 2, source = CastSource.STEPS, trophy = true)

        val detail = reads.fish(BASS.id).first()!!

        assertEquals(4, detail.tally.caught)
        assertEquals(1 to 0, detail.tally.shinies to detail.tally.dryShiny)
        assertEquals(1 to 0, detail.tally.trophies to detail.tally.dryTrophy)
        assertEquals(420, detail.tally.bestMm)
        assertEquals(TODAY - 4, detail.bestCatch!!.epochDay)
        assertEquals("Bench Press", detail.bestCaughtOn)
        assertEquals(TODAY - 3, detail.shinyDay)
        assertEquals(TODAY - 2, detail.trophyDay)
        assertNull(reads.fish("gone").first())
    }

    @Test
    fun unseenFishWaitInTheOrderTheyWereLanded() = runTest {
        val first = catch(BREAM, seen = false)
        catch(BASS, seen = true)
        catch(BASS, id = "gone", seen = false)
        catch(TUNA, source = CastSource.STEPS, seen = false)

        assertEquals(
            listOf(BREAM to "Bench Press", TUNA to "Walking"),
            reads.unseen.first().map { it.species to it.caughtOn },
        )

        db.gameDao().markSeen(listOf(first))
        assertEquals(listOf(TUNA), reads.unseen.first().map { it.species })
    }

    @Test
    fun aWorkoutHasItsCastsAndCatches() = runTest {
        val workoutId = workouts.start(null, "Push", NOW)
        cast(workoutId = workoutId, state = CastState.WITHDRAWN)
        catch(BASS, workoutId = workoutId)
        catch(BASS, id = "gone", workoutId = workoutId)
        catch(BREAM)

        assertEquals(listOf(1L, 2L, 3L), reads.castsOf(workoutId).first().map { it.serial })
        assertEquals(listOf(BASS), reads.catchesOf(workoutId).first().map { it.species })
        assertEquals("Bench Press", reads.catchesOf(workoutId).first().single().caughtOn)
    }

    @Test
    fun anEmptyRosterHidesEveryCatch() = runTest {
        catch(BASS, seen = false)
        val empty = reads(Roster(emptyList()))

        assertEquals(0 to 0, empty.overview.first().let { it.caughtSpecies to it.totalSpecies })
        assertEquals(emptyList<CreelFish>(), empty.overview.first().creel)
        assertEquals(emptyList<JournalSlot>(), empty.journal(Water.COAST).first())
        assertEquals(emptyList<RevealedFish>(), empty.unseen.first())
        assertNull(empty.fish(BASS.id).first())
    }

    /** Not only does the overview stay the same: nothing it is made of is read again. */
    @Test
    fun typingInASetReadsNothingAgain() = runBlocking {
        val workoutId = workouts.start(null, "Push", NOW)
        val entryId = workouts.addExercise(workoutId, BENCH, NOW)
        val setId = db.workoutDao().sets(entryId).first().id
        val dao = db.gameReadDao()
        val flows = listOf(
            dao.observeTraining(), dao.observeBaitSpent(), dao.observeStepDays(), dao.observeStepsSince(),
            dao.observeStamps(), dao.observeCreel(TODAY),
        )
        val answers = AtomicInteger()
        val started = CompletableDeferred<Unit>()
        val counting = launch(Dispatchers.Default) {
            flows.merge().collect { if (answers.incrementAndGet() == flows.size) started.complete(Unit) }
        }

        withTimeout(30_000) {
            started.await()
            workouts.updateSet(setId, 50.0, 8, null)
            workouts.observe(workoutId).first { it!!.exercises.single().sets.first().weightKg == 50.0 }
            // Room tells of changes in order: once this one has arrived, one from the set would have too.
            walk(TODAY, steps = 100)
            while (answers.get() == flows.size) delay(20)
            delay(500)
        }
        counting.cancel()

        assertEquals(flows.size + 1, answers.get())
    }

    private fun reads(roster: Roster) = RoomGameReads(db, { roster }, now::get, { ZoneOffset.UTC })

    private suspend fun water(water: Water) = reads.overview.first().waters.single { it.water == water }

    private suspend fun walk(day: Long, steps: Int, xp: Int = 0, bait: Int = 0) =
        db.gameDao().putStepDay(StepDayEntity(day, steps, counts = true, castsMade = 0, baitEarned = bait, xp = xp))

    private suspend fun cast(
        water: Water = Water.COAST,
        xp: Int = 15,
        day: Long = TODAY,
        state: CastState = CastState.LANDED,
        source: CastSource = CastSource.SET,
        baited: Boolean = false,
        workoutId: Long? = null,
        speciesId: String? = null,
        shiny: Boolean = false,
    ): GameCastEntity {
        val cast = GameCastEntity(
            serial = db.gameDao().nextSerial(),
            source = source,
            water = water,
            setId = null,
            workoutId = workoutId,
            exerciseId = BENCH.takeIf { source == CastSource.SET },
            epochDay = day,
            atMs = day * DAY_MS,
            outcome = Outcome.MATCHED,
            xp = xp,
            state = state,
            result = if (speciesId == null) CastResult.NO_BITE else CastResult.FISH,
            baited = baited,
            landedWater = water.takeIf { speciesId != null },
            speciesId = speciesId,
            sizeRoll = if (speciesId == null) null else .5,
            shiny = shiny,
        )
        return cast.copy(id = db.gameDao().insertCast(cast))
    }

    /** Returns the id of the catch. [id] stands in for a species that the roster does not know. */
    private suspend fun catch(
        species: Species,
        id: String = species.id,
        mm: Int = 300,
        day: Long = TODAY,
        source: CastSource = CastSource.SET,
        shiny: Boolean = false,
        trophy: Boolean = false,
        seen: Boolean = true,
        workoutId: Long? = null,
    ): Long {
        val home = if (source == CastSource.STEPS) Water.OPEN_SEA else species.water
        val cast = cast(home, day = day, source = source, workoutId = workoutId, speciesId = id, shiny = shiny)
        return db.gameDao().insertCatch(
            FishCatchEntity(
                castId = cast.id,
                speciesId = id,
                water = species.water,
                source = source,
                exerciseId = cast.exerciseId,
                lengthMm = mm,
                shiny = shiny,
                trophy = trophy,
                fullRest = false,
                atMs = cast.atMs,
                epochDay = day,
                bestBeforeMm = null,
                seen = seen,
            ),
        )
    }

    private companion object {
        const val TODAY = NOW / DAY_MS
        const val BENCH = "bench"
        val BASS = species("bass", 1, Water.COAST)
        val BREAM = species("bream", 2, Water.COAST)
        val CARP = species("carp", 1, Water.RIVER)
        val TUNA = species("tuna", 1, Water.OPEN_SEA)
        val INVENTED = species("inv_crab", 1, Water.HIDDEN)

        fun species(id: String, no: Int, water: Water) = Species(
            id = id,
            no = no,
            name = id,
            scientific = id,
            water = water,
            rarity = Rarity.COMMON,
            typicalMm = 300,
            maxMm = 600,
            typicalBasis = TypicalBasis.ESTIMATED,
            habitat = Habitat.MARINE,
            about = "",
            sources = emptyList(),
            sprite = SpriteSpec(SpriteForm.seabass),
        )
    }
}
