package com.example.reel_reps.ui.summary

import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.performClick
import com.example.reel_reps.core.game.CastResult
import com.example.reel_reps.core.game.CastSource
import com.example.reel_reps.core.game.CastState
import com.example.reel_reps.core.game.Water
import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.Outcome
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.core.logging.SetPerf
import com.example.reel_reps.core.logging.SetType
import com.example.reel_reps.core.roster.Species
import com.example.reel_reps.data.db.FishCatchEntity
import com.example.reel_reps.data.db.GameCastEntity
import com.example.reel_reps.data.game.GameReads
import com.example.reel_reps.data.game.RevealedFish
import com.example.reel_reps.data.setsOf
import com.example.reel_reps.ui.PageTest
import com.example.reel_reps.ui.kg
import com.example.reel_reps.ui.logWorkout
import com.example.reel_reps.ui.pixel.AwningStripe
import com.example.reel_reps.ui.pixel.Dest
import com.example.reel_reps.ui.pixel.PixelGridProvider
import com.example.reel_reps.ui.pixel.PixelOverlayHost
import com.example.reel_reps.ui.shell.WorkoutSummaryPage
import com.example.reel_reps.ui.warmup
import java.io.IOException
import java.time.LocalDate
import java.util.Collections
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

private const val EXERCISE = "Plank press"

/** The page after a finish, in the real shell and with the real roster. */
class WorkoutSummaryScreenTest : PageTest() {
    private val today = LocalDate.now().toEpochDay()
    private val coast by lazy { runBlocking { container.rosterAssets.roster() }.of(Water.COAST) }

    /** Finished just now, after 48 minutes. */
    private fun workout(vararg sets: Pair<SetType, SetPerf>): Long = runBlocking {
        val exercise = container.exercises.createCustom(EXERCISE, MuscleGroup.CHEST, SetKind.WEIGHT_REPS)
        container.logWorkout("Push day", System.currentTimeMillis(), exercise to sets.toList())
    }

    private fun setIds(workoutId: Long) = runBlocking {
        container.workouts.get(workoutId)!!.exercises.single().sets.map { it.id }
    }

    /** A cast that has landed. Without [fish] nothing bit. */
    private fun cast(workoutId: Long, setId: Long, outcome: Outcome = Outcome.BELOW, fish: String? = null): Long = runBlocking {
        val dao = container.database.gameDao()
        dao.insertCast(
            GameCastEntity(
                serial = dao.nextSerial(), source = CastSource.SET, water = Water.COAST, setId = setId, workoutId = workoutId,
                exerciseId = null, epochDay = today, atMs = 0, outcome = outcome, xp = 10, state = CastState.LANDED,
                result = if (fish == null) CastResult.NO_BITE else CastResult.FISH, baited = false,
                landedWater = Water.COAST.takeIf { fish != null }, speciesId = fish,
                sizeRoll = if (fish == null) null else .5, shiny = false,
            ),
        )
    }

    /** Its reveal was closed. */
    private fun land(castId: Long, species: String, mm: Int, bestBeforeMm: Int? = null, marked: Boolean = false) = runBlocking {
        container.database.gameDao().insertCatch(
            FishCatchEntity(
                castId = castId, speciesId = species, water = Water.COAST, source = CastSource.SET, exerciseId = null,
                lengthMm = mm, shiny = marked, trophy = marked, fullRest = false, atMs = 0, epochDay = today,
                bestBeforeMm = bestBeforeMm, seen = true,
            ),
        )
        Unit
    }

    private fun catch(workoutId: Long, setId: Long, species: Species) =
        land(cast(workoutId, setId, fish = species.id), species.id, mm = 300)

    private fun open(workoutId: Long) {
        show(WorkoutSummaryPage(workoutId))
        waitForSign("Workout done")
    }

    /** Scrolls to it, once the page has it. */
    private fun assertShown(matcher: SemanticsMatcher) {
        waitUntil { runCatching { scrollTo(matcher) }.isSuccess }
        compose.onNode(matcher).assertIsDisplayed()
    }

    private fun row(vararg texts: String) = texts.map { hasText(it) }.reduce { all, next -> all and next }

    private fun plate(title: String) = isHeading() and hasText(title)

    /** `Done` takes no tap in its first moments. */
    private fun tapDoneUntilToday() = waitUntil {
        if (count(plate("Workout done")) > 0) tap("Done")
        count(plate("Today")) > 0
    }

    @Test
    fun whatWasDoneMetAndCaughtIsShown() {
        val id = workout(kg(45.0, 10), kg(47.5, 8), kg(50.0, 8))
        val (first, second, third) = setIds(id)
        val (plain, marked) = coast
        cast(id, first, Outcome.MATCHED)
        land(cast(id, second, Outcome.BEAT, plain.id), plain.id, mm = 300)
        land(cast(id, third, Outcome.RECORD, marked.id), marked.id, mm = 410, bestBeforeMm = 350, marked = true)
        open(id)

        assertShown(hasText("48m"))
        assertShown(hasText("1,230 kg"))
        assertShown(row(EXERCISE, "3 × 8 @ 50 kg"))

        assertShown(plate("Your bests"))
        assertShown(hasText("New record"))
        assertShown(row(EXERCISE, "50 kg × 8"))
        assertShown(hasText("Beat your best"))
        assertShown(row(EXERCISE, "47.5 kg × 8"))
        assertShown(hasText("1 set matched your best"))

        assertShown(plate("Caught") and hasText("2"))
        assertShown(row(plain.name, "30 cm", "New") and !hasText("Shiny") and !hasText("Trophy"))
        assertShown(row(marked.name, "41 cm", "Shiny", "Trophy") and !hasText("New"))

        // The third working set of the week.
        assertShown(plate("Weeks kept up"))
        assertShown(row("Coast · Chest", "1 week"))
    }

    @Test
    fun castsWithoutABiteAreCounted() {
        val id = workout(kg(45.0, 10), kg(45.0, 9))
        setIds(id).forEach { cast(id, it) }
        open(id)
        assertShown(hasText("Nothing beaten this time"))
        assertShown(hasText("2 casts, and nothing bit this time"))
        assertEquals(0, count(plate("Weeks kept up")))
    }

    @Test
    fun aFishOpensItsPageAndBackReturns() {
        val id = workout(kg(45.0, 10))
        catch(id, setIds(id).single(), coast.first())
        open(id)
        val fish = hasText(coast.first().name) and hasClickAction()
        assertShown(fish)
        compose.onNode(fish).performClick()
        waitUntil { count(plate("Workout done")) == 0 }
        waitFor(plate(coast.first().name))
        pressBack()
        waitForSign("Workout done")
    }

    @Test
    fun aSpeciesUnknownToTheRosterIsSkipped() {
        val id = workout(kg(45.0, 10), kg(45.0, 9))
        val (first, second) = setIds(id)
        land(cast(id, first, fish = "gone"), "gone", mm = 300)
        catch(id, second, coast.first())
        open(id)
        assertShown(plate("Caught") and hasText("1"))
        assertShown(hasText(coast.first().name) and hasClickAction())
        assertEquals(1, count(hasText("30 cm")))
        assertEquals(0, count(hasText("gone", substring = true)))
    }

    @Test
    fun anUnknownSpeciesAloneIsSaidToBeUnknown() {
        val id = workout(kg(45.0, 10))
        land(cast(id, setIds(id).single(), fish = "gone"), "gone", mm = 300)
        open(id)
        assertShown(hasText("The journal does not know this animal"))
        assertEquals(0, count(hasText("30 cm")))
    }

    @Test
    fun onlyWarmUpsShowThePlainSummary() {
        assertPlain(workout(warmup(20.0, 10)))
        assertEquals(0, count(hasText(EXERCISE)))
    }

    /** As in a workout that was logged before there was a game. */
    @Test
    fun setsThatWereNoCastsShowThePlainSummary() {
        assertPlain(workout(kg(45.0, 10)))
        assertShown(row(EXERCISE, "1 × 10 @ 45 kg"))
    }

    /** The roster, a row or anything else of the game: the logger does not depend on it. */
    @Test
    fun aGameThatCannotBeReadIsLeftOut() {
        val id = workout(kg(45.0, 10))
        catch(id, setIds(id).single(), coast.first())
        val warnings = Collections.synchronizedList(mutableListOf<String>())
        val broken = object : GameReads by container.gameReads {
            override fun catchesOf(workoutId: Long) = flow<List<RevealedFish>> { throw IOException("unreadable") }
        }
        val vm = WorkoutSummaryViewModel(container.workouts, broken, id) { message, _ -> warnings += message }
        showOnly(vm)
        waitUntil { warnings.isNotEmpty() }
        compose.waitForIdle()
        assertShown(hasText("48m"))
        assertShown(hasText("450 kg"))
        assertShown(row(EXERCISE, "1 × 10 @ 45 kg"))
        assertNoGamePlates()
        assertEquals(listOf("Could not read the game for the summary"), warnings.toList())
    }

    /** The view model is the test's own, to know when the game has answered: only then could its plates be there. */
    private fun assertPlain(workoutId: Long) {
        val vm = WorkoutSummaryViewModel(container.workouts, container.gameReads, workoutId)
        showOnly(vm)
        waitUntil { (vm.state.value as? SummaryUiState.Finished)?.brought != null }
        compose.waitForIdle()
        assertShown(hasText("48m"))
        assertNoGamePlates()
    }

    private fun showOnly(vm: WorkoutSummaryViewModel) = compose.setContent {
        PixelGridProvider {
            PixelOverlayHost { WorkoutSummaryScreen(vm, AwningStripe.Today, onOpenFish = {}, onBack = {}) }
        }
    }

    private fun assertNoGamePlates() {
        for (title in listOf("Your bests", "Caught", "Weeks kept up")) assertEquals(title, 0, count(plate(title)))
    }

    @Test
    fun aWorkoutThatDoesNotExistIsSaidToBeGone() {
        open(404)
        assertShown(hasText("This workout is no longer here"))
        tapDoneUntilToday()
    }

    @Test
    fun aWorkoutDeletedWhileShownIsSaidToBeGone() {
        val id = workout(kg(45.0, 10))
        catch(id, setIds(id).single(), coast.first())
        open(id)
        assertShown(hasText(coast.first().name))
        runBlocking { container.workoutWrites.addAndAwait { container.workouts.delete(id) } }
        waitFor(hasText("This workout is no longer here"))
        assertEquals(0, count(hasText(coast.first().name)))
    }

    @Test
    fun doneLeavesToToday() {
        open(workout(kg(45.0, 10)))
        assertAtLeast48dp(button("Done"))
        tapDoneUntilToday()
        assertEquals(0, count(plate("Workout done")))
    }

    @Test
    fun backLeavesToToday() {
        open(workout(kg(45.0, 10)))
        pressBack()
        waitForSign("Today")
        assertEquals(0, count(plate("Workout done")))
    }

    /** The first cast of a day always bites. */
    @Test
    fun finishingAWorkoutOpensItsSummaryWithTheFish() {
        val id = runBlocking {
            // As at the start of the app: sets ticked before the game began are never cast.
            container.workoutWrites.addAndAwait { container.gameWriter.rollMissing() }
            val now = System.currentTimeMillis()
            val exercise = container.exercises.createCustom(EXERCISE, MuscleGroup.CHEST, SetKind.WEIGHT_REPS)
            val workoutId = container.workouts.start(null, "Push day", now)
            val entryId = container.workouts.addExercise(workoutId, exercise, now)
            container.workouts.setsOf(workoutId, entryId).forEach { container.workouts.removeSet(it.id) }
            val setId = container.workouts.addSet(entryId, SetType.NORMAL, now)
            container.workouts.updateSet(setId, 45.0, 10, null)
            container.workouts.setDone(setId, now)
            workoutId
        }
        show(null, Dest.WORKOUT)
        waitFor(hasText(EXERCISE))
        tap("Finish")

        // Nothing behind the reveal can be found until it is closed.
        val keepLifting = hasText("Keep lifting") and hasClickAction()
        waitFor(keepLifting)
        waitUntil {
            if (count(keepLifting) > 0) compose.onNode(keepLifting).performClick()
            count(plate("Workout done")) > 0
        }
        val speciesId = runBlocking { container.database.gameDao().castsOf(id) }.single().speciesId!!
        val species = runBlocking { container.rosterAssets.roster() }.byId(speciesId)!!
        assertShown(hasText(species.name) and hasText("New") and hasClickAction())
        assertShown(row(EXERCISE, "1 × 10 @ 45 kg"))
        tapDoneUntilToday()
    }
}
