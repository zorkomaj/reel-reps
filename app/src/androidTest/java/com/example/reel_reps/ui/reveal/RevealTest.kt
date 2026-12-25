package com.example.reel_reps.ui.reveal

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.reel_reps.core.game.CastSource
import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.core.sprite.SpriteForm
import com.example.reel_reps.core.sprite.SpriteSpec
import com.example.reel_reps.core.sprite.Tail
import com.example.reel_reps.core.sprite.TailKind
import com.example.reel_reps.data.game.RevealedFish
import com.example.reel_reps.ui.pixel.Dest
import com.example.reel_reps.ui.pixel.LocalReducedMotion
import com.example.reel_reps.ui.pixel.PixelGridProvider
import com.example.reel_reps.ui.pixel.PixelOverlayHost
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** What happens between the landing of a fish and its `seen`. */
class RevealTest : RevealTestBase() {
    /** Stands for one life of the process. */
    private class Life : ViewModelStoreOwner {
        override val viewModelStore = ViewModelStore()
    }

    private var life by mutableStateOf(Life())
    private var still by mutableStateOf(false)

    /** Both reveals without a shell around them. */
    private fun showReveals() = compose.setContent {
        key(life) {
            CompositionLocalProvider(LocalReducedMotion provides still, LocalViewModelStoreOwner provides life) {
                PixelGridProvider {
                    PixelOverlayHost {
                        CatchReveal(container)
                        SeaHaul(container)
                    }
                }
            }
        }
    }

    private fun startAgain(still: Boolean = false) = compose.runOnUiThread {
        val old = life
        this.still = still
        life = Life()
        old.viewModelStore.clear()
    }

    private fun tab(label: String) =
        compose.onNode(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab) and hasText(label))

    private fun startWorkout(): Long = runBlocking {
        val exercise = container.exercises.createCustom("Bench", MuscleGroup.CHEST, SetKind.WEIGHT_REPS)
        val now = System.currentTimeMillis()
        container.workouts.start(null, "Push day", now).also { container.workouts.addExercise(it, exercise, now) }
    }

    @Test
    fun aCatchIsRevealedOnceAndSeenOnlyWhenClosed() {
        val id = land(coast[0].id)
        showReveals()
        waitFor(reveal("New fish! ${coast[0].name}"))
        waitFor(hasText(KEEP_LIFTING) and hasClickAction())
        compose.onNodeWithText("New fish!").assertIsDisplayed()
        drainWrites()
        assertEquals(listOf(id), unseen())

        close()
        waitUntilNoReveal()
        waitUntil { unseen().isEmpty() }
        startAgain()
        letSettle()
        assertEquals(0, count(anyReveal))
    }

    @Test
    fun twoCatchesComeOneAfterTheOther() {
        val first = land(coast[0].id)
        val second = land(coast[1].id, bestBeforeMm = 350)
        showReveals()
        waitFor(reveal("New fish! ${coast[0].name}"))
        assertEquals(1, count(anyReveal))
        close()
        waitFor(reveal("Caught! ${coast[1].name}"))
        assertEquals(1, count(anyReveal))
        waitUntil { unseen() == listOf(second) }
        assertTrue(first < second)
        close()
        waitUntilNoReveal()
        waitUntil { unseen().isEmpty() }
    }

    @Test
    fun aCatchIsRevealedOverEveryScreen() {
        showShell()
        waitForSign("Today")
        for ((index, screen) in listOf("Today", "Journal", "Aquarium", "Records", "Workout").withIndex()) {
            if (screen == "Workout") compose.onNodeWithContentDescription("Start workout").performClick() else tab(screen).performClick()
            waitForSign(screen)
            land(coast[index].id)
            waitFor(reveal("New fish! ${coast[index].name}"))
            close()
            waitUntilNoReveal()
            waitForSign(screen)
        }
        waitUntil { unseen().isEmpty() }
    }

    @Test
    fun aShinyAndATrophyShowTheirMarks() {
        land(coast[0].id, shiny = true, bestBeforeMm = 350)
        land(coast[1].id, trophy = true, fullRest = true, bestBeforeMm = 300)
        showReveals()
        waitFor(reveal("Shiny! ${coast[0].name}"))
        waitFor(hasText(KEEP_LIFTING) and hasClickAction())
        for (text in listOf("Shiny!", "Shiny stamp", "Best is 35 cm")) compose.onNodeWithText(text).assertIsDisplayed()
        compose.onNodeWithText("Trophy stamp").assertDoesNotExist()
        close()

        waitFor(reveal("Caught! ${coast[1].name}"))
        waitFor(hasText(KEEP_LIFTING) and hasClickAction())
        for (text in listOf("Trophy stamp", "Full rest bonus", "Your longest yet")) compose.onNodeWithText(text).assertIsDisplayed()
        compose.onNodeWithText("Shiny stamp").assertDoesNotExist()
        close()
        waitUntilNoReveal()
    }

    @Test
    fun theHaulComesInOnePanelAfterTheSetsAndNeverOverAWorkout() {
        val workoutId = startWorkout()
        land(coast[0].id, CastSource.STEPS)
        land(coast[1].id, CastSource.STEPS, shiny = true, bestBeforeMm = 350)
        land(coast[2].id)
        showShell()
        waitFor(reveal("New fish! ${coast[2].name}"))
        close()
        waitUntil { unseen().size == 2 }
        letSettle()
        assertEquals("a haul over a workout", 0, count(anyReveal))

        runBlocking { container.workouts.discard(workoutId) }
        waitFor(reveal(FROM_THE_SEA))
        compose.onNodeWithText("2 fish").assertIsDisplayed()
        compose.onNodeWithText("Your steps caught these").assertIsDisplayed()
        compose.onNodeWithContentDescription("${coast[0].name}, 31 cm, new").assertIsDisplayed()
        compose.onNodeWithContentDescription("${coast[1].name}, 31 cm, shiny").assertIsDisplayed()
        assertEquals(2, unseen().size)
        close(TAKE_THEM_IN)
        waitUntilNoReveal()
        waitUntil { unseen().isEmpty() }
    }

    @Test
    fun aRevealWaitsForTheDialogsOfTheWorkout() {
        startWorkout()
        showShell(Dest.WORKOUT)
        waitFor(hasContentDescription("Set 1 done"))
        tap("Finish")
        waitFor(hasText("Discard workout?"))
        val id = land(coast[0].id)
        letSettle()
        assertEquals("a reveal over a dialog", 0, count(anyReveal))
        compose.onNodeWithText("Discard workout?").assertIsDisplayed()
        assertEquals(listOf(id), unseen())

        pressBack()
        waitFor(reveal("New fish! ${coast[0].name}"))
        close()
        waitUntilNoReveal()
        waitUntil { unseen().isEmpty() }
    }

    @Test
    fun aCatchWhoseRevealWasCutShortComesAgainOnce() {
        val id = land(coast[0].id)
        showReveals()
        waitFor(reveal("New fish! ${coast[0].name}"))
        startAgain()
        waitFor(reveal("New fish! ${coast[0].name}"))
        assertEquals(1, count(anyReveal))
        assertEquals(listOf(id), unseen())
        close()
        waitUntilNoReveal()
        waitUntil { unseen().isEmpty() }
        startAgain()
        letSettle()
        assertEquals(0, count(anyReveal))
    }

    @Test
    fun aSpeciesOutsideTheRosterIsSkippedAndMarkedAsSeen() {
        land("no_such_animal")
        val known = land(coast[0].id)
        land("no_such_animal", CastSource.STEPS)
        showReveals()
        waitFor(reveal("New fish! ${coast[0].name}"))
        waitUntil { unseen() == listOf(known) }
        close()
        waitUntilNoReveal()
        waitUntil { unseen().isEmpty() }
    }

    @Test
    fun reducedMotionShowsTheSameAtOnce() {
        land(coast[0].id, shiny = true, fullRest = true)
        showReveals()
        waitFor(hasText(KEEP_LIFTING) and hasClickAction())
        compose.mainClock.advanceTimeBy(1_000)
        val moving = revealedTexts()
        assertTrue("$moving", KEEP_LIFTING in moving && "Shiny stamp" in moving)

        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        startAgain(still = true)
        var frames = 0
        while (count(anyReveal) == 0) {
            assertTrue("no reveal", frames++ < 1_000)
            Thread.sleep(10)
            compose.mainClock.advanceTimeByFrame()
        }
        // The first frame that has the reveal has all of it.
        assertEquals(moving, revealedTexts())
        compose.mainClock.autoAdvance = true
        close()
        waitUntilNoReveal()
    }

    /** All that can be read, the counted length included. */
    private fun revealedTexts(): List<String> =
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text)).fetchSemanticsNodes()
            .flatMap { node -> node.config[SemanticsProperties.Text].map { it.text } }

    /** A view model in the place where the reveals look for theirs. */
    private fun giveReveals(vararg fish: RevealedFish) {
        val factory = viewModelFactory {
            initializer {
                RevealViewModel(
                    unseen = flowOf(fish.toList()),
                    strangers = flowOf(emptyList()),
                    workoutInProgress = flowOf(false),
                    writes = container.workoutWrites,
                    markSeen = { container.gameWriter.markSeen(it) },
                )
            }
        }
        compose.runOnUiThread { ViewModelProvider(life.viewModelStore, factory)[RevealViewModel::class.java] }
    }

    @Test
    fun anAnimalThatCannotBeDrawnIsRevealedWithoutItsPicture() {
        val broken = SpriteSpec(SpriteForm.seabass, tail = Tail(TailKind.fork, len = -9.0, h = .2))
        land(coast[0].id)
        land(coast[1].id, CastSource.STEPS)
        val fish = runBlocking { container.gameReads.unseen.first() }
        giveReveals(*fish.map { it.copy(species = it.species.copy(sprite = broken)) }.toTypedArray())
        showReveals()

        waitFor(reveal("New fish! ${coast[0].name}"))
        close()
        waitFor(reveal(FROM_THE_SEA))
        letSettle()
        compose.onNodeWithContentDescription("${coast[1].name}, 31 cm, new").assertIsDisplayed()
        close(TAKE_THEM_IN)
        waitUntilNoReveal()
        waitUntil { unseen().isEmpty() }
    }
}
