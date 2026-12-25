package com.example.reel_reps.ui.steps

import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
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
import org.junit.Assert.assertEquals
import org.junit.Test

class StepsScreenTest : PageTest() {
    private class FakeSteps : StepSource {
        @Volatile var found: StepLook = StepLook.NoAccess

        override suspend fun access() = when (found) {
            is StepLook.Days -> StepAccess.GRANTED
            StepLook.NoAccess -> StepAccess.NOT_ASKED_OR_DENIED
            else -> StepAccess.UNAVAILABLE
        }

        override suspend fun stepsPerDay(from: LocalDate, to: LocalDate) = (found as? StepLook.Days)?.steps.orEmpty()
        override suspend fun look(from: LocalDate, to: LocalDate) = found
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
        waitForSign("Steps")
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
        waitFor(hasText("4,000"))
        waitFor(hasText("1 of ${GameConfig.Default.seaCastsPerDay}"))
    }

    @Test
    fun saysWhatIsWrongWithHealthConnect() {
        showSteps(StepLook.Unavailable)
        waitFor(hasText("Health Connect is not available on this phone."))
        steps.found = StepLook.NeedsUpdate
        tap("Try again")
        waitFor(hasText("Health Connect has to be updated before it can be read."))
    }
}
