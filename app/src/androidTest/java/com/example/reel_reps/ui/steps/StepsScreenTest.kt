package com.example.reel_reps.ui.steps

import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.performClick
import com.example.reel_reps.AppContainer
import com.example.reel_reps.core.game.GameConfig
import com.example.reel_reps.data.targetContext
import com.example.reel_reps.rest.FakeRestAlarms
import com.example.reel_reps.rest.FakeRestNotifier
import com.example.reel_reps.steps.StepAccess
import com.example.reel_reps.steps.StepLook
import com.example.reel_reps.steps.StepSource
import com.example.reel_reps.ui.PageTest
import com.example.reel_reps.ui.backroom.FakePicker
import com.example.reel_reps.ui.pixel.PixelGridProvider
import com.example.reel_reps.ui.pixel.PixelOverlayHost
import com.example.reel_reps.ui.shell.AppShell
import com.example.reel_reps.ui.shell.StepsPage
import java.time.LocalDate
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class StepsScreenTest : PageTest() {
    private class FakeSteps : StepSource {
        @Volatile var found: StepLook = StepLook.NoAccess

        /** Until it is completed, a look gets no answer. */
        @Volatile var held: CompletableDeferred<Unit>? = null

        override suspend fun access() = when (found) {
            is StepLook.Days -> StepAccess.GRANTED
            StepLook.NoAccess -> StepAccess.NOT_ASKED_OR_DENIED
            else -> StepAccess.UNAVAILABLE
        }

        override suspend fun stepsPerDay(from: LocalDate, to: LocalDate) = (found as? StepLook.Days)?.steps.orEmpty()
        override suspend fun look(from: LocalDate, to: LocalDate): StepLook {
            held?.await()
            return found
        }
    }

    private val steps = FakeSteps()

    /** Answers in place of the system's question. */
    private val question = FakePicker()

    override fun newContainer(database: String) =
        AppContainer(targetContext(), database, FakeRestAlarms(), FakeRestNotifier(), stepSource = steps)

    private fun showSteps(found: StepLook) {
        steps.found = found
        compose.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides question) {
                PixelGridProvider { PixelOverlayHost { AppShell(container, openPage = { StepsPage }) } }
            }
        }
        waitOnPage(isHeading() and hasText("Steps"))
    }

    /** Enough steps make casts. What they catch comes up over the page, which cannot be found behind it. */
    private fun putHaulAway() {
        val take = hasText("Take them in") and hasClickAction()
        if (count(take) > 0) compose.onNode(take).performClick()
    }

    private fun waitOnPage(matcher: SemanticsMatcher) = waitUntil {
        putHaulAway()
        count(matcher) > 0
    }

    private fun days(steps: Int) = StepLook.Days(mapOf(LocalDate.now().toEpochDay() to steps))

    @Test
    fun asksAndThenShowsTheSteps() {
        showSteps(StepLook.NoAccess)
        waitFor(hasText("Allow steps"))
        assertAtLeast48dp(button("Allow steps"))
        doubleTap("Allow steps")
        assertEquals(1, question.asked.size)

        steps.found = days(1_930)
        // The page looks for itself, whatever the system's question has answered.
        question.answer(null)
        waitFor(hasText("1,930"))
        waitFor(hasText("70 to next bait"))
        assertEquals(0, count(hasText("Allow steps")))
    }

    @Test
    fun afterTwoRefusalsItShowsTheWayToTheSettings() {
        showSteps(StepLook.NoAccess)
        waitFor(hasText("Allow steps"))
        tap("Allow steps")
        question.answer(null)
        waitFor(hasText("Ask again"))
        tap("Ask again")
        question.answer(null)
        waitFor(hasText(WHERE_TO_ALLOW))
        assertEquals(0, count(hasText("Ask again")))
        assertEquals(1, count(hasText("Open Health Connect") and hasClickAction()))
        assertEquals(2, question.asked.size)
    }

    @Test
    fun saysThatNoAppWritesSteps() {
        showSteps(StepLook.Days(emptyMap()))
        waitFor(hasText("No steps yet"))
    }

    @Test
    fun aFailedReadingIsSaidAndTriedAgain() {
        showSteps(StepLook.Failed)
        waitFor(hasText("Could not read steps."))
        steps.found = days(4_000)
        tap("Try again")
        waitOnPage(hasText("4,000"))
        waitOnPage(hasText("1 of ${GameConfig.Default.seaCastsPerDay}"))
    }

    @Test
    fun saysWhatIsWrongWithHealthConnect() {
        showSteps(StepLook.Unavailable)
        waitFor(hasText("Health Connect is not available on this phone."))
        steps.found = StepLook.NeedsUpdate
        tap("Try again")
        waitFor(hasText("Health Connect has to be updated before it can be read."))
    }

    @Test
    fun whileReadingItSaysSo() {
        val gate = CompletableDeferred<Unit>()
        steps.held = gate
        showSteps(days(4_000))
        waitFor(hasText("Reading your steps..."))
        assertEquals(0, count(hasText("Allow steps")))
        gate.complete(Unit)
        waitOnPage(hasText("4,000"))
        assertEquals(0, count(hasText("Reading your steps...")))
    }

    @Test
    fun afterOneRefusalItOffersToAskAgainOrToOpenHealthConnect() {
        showSteps(StepLook.NoAccess)
        waitFor(hasText("Allow steps"))
        tap("Allow steps")
        question.answer(null)
        waitFor(hasText("The app may not read your steps."))
        assertAtLeast48dp(button("Ask again"))
        assertAtLeast48dp(button("Open Health Connect"))
        assertEquals(0, count(hasText("Allow steps")))
        assertEquals(0, count(hasText(WHERE_TO_ALLOW)))
    }

    /** Other days have steps, so this is a morning and not a phone without a step counter. */
    @Test
    fun aDayWithoutStepsSoFarStartsAtZero() {
        showSteps(StepLook.Days(mapOf(LocalDate.now().toEpochDay() - 1 to 6_000)))
        waitFor(hasText("0"))
        waitFor(hasText("2,000 to next bait"))
        waitFor(hasText("Casts in the Open sea today") and hasText("0 of ${GameConfig.Default.seaCastsPerDay}"))
        assertEquals(0, count(hasText("No steps yet")))
        assertAtLeast48dp(button("Open Health Connect"))
    }

    @Test
    fun beyondTheDailyLimitNothingMoreIsPromised() {
        val most = GameConfig.Default.seaCastsPerDay
        showSteps(days(23_456))
        waitOnPage(hasText("23,456"))
        waitOnPage(hasText("All of today's bait is earned"))
        waitOnPage(hasText("Casts in the Open sea today") and hasText("$most of $most"))
        // The box is filled by the page's own reading. The casts of these steps may have used some of it.
        waitUntil {
            putHaulAway()
            val overview = runBlocking { container.gameReads.overview.first() }
            overview.stepsToday == 23_456 && count(hasText("Bait in the box") and hasText("${overview.bait}")) == 1
        }
    }
}
