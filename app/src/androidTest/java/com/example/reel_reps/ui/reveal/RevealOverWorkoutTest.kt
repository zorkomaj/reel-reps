package com.example.reel_reps.ui.reveal

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.data.db.SetEntryEntity
import com.example.reel_reps.ui.pixel.Dest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Logging a set is one tap, and a logged set is never lost, whatever the fish do. The real screen, shell and rules. */
class RevealOverWorkoutTest : RevealTestBase() {
    /** One exercise with three sets, and [restSec] of rest after each. The first cast of a day always bites. */
    private fun openWorkout(restSec: Int) {
        runBlocking {
            val exercise = container.exercises.createCustom("Bench", MuscleGroup.CHEST, SetKind.WEIGHT_REPS)
            container.exercises.setRestSec(exercise, restSec)
            val now = System.currentTimeMillis()
            container.workouts.addExercise(container.workouts.start(null, "Push day", now), exercise, now)
            for (set in sets()) container.workouts.updateSet(set.id, 45.0, 10, null)
        }
        container.restTimer
        container.gameController.start()
        showShell(Dest.WORKOUT)
        waitFor(tick(1))
    }

    private fun tick(set: Int) = isToggleable() and hasContentDescription("Set $set done")

    private fun sets(): List<SetEntryEntity> = runBlocking {
        container.workouts.observeInProgress().first()!!.exercises.single().sets
    }

    /** The numbers of the sets that the database has as logged. */
    private fun logged(): List<Int> = sets().mapIndexedNotNull { index, set -> (index + 1).takeIf { set.doneAtMs != null } }

    private fun tapTick(set: Int) = compose.onNode(tick(set)).performClick()

    private fun waitForReveal() = waitFor(hasText(KEEP_LIFTING) and hasClickAction())

    @Test
    fun theSetAfterARevealTakesOneTap() {
        openWorkout(restSec = 3)
        tapTick(1)
        waitUntil { logged() == listOf(1) }
        assertEquals("before the rest is over", 0, count(anyReveal))

        waitForReveal()
        assertEquals("Full rest bonus", 1, count(hasText("Full rest bonus")))
        close()
        waitUntilNoReveal()
        tapTick(2)
        waitUntil { logged() == listOf(1, 2) }
        waitFor(tick(2) and isOn())
        drainWrites()
        val casts = runBlocking { container.database.gameDao().casts() }
        assertEquals(sets().take(2).map { it.id }, casts.map { it.setId })
    }

    @Test
    fun aTickThatBringsUpTheRevealIsLogged() {
        openWorkout(restSec = 120)
        tapTick(1)
        waitUntil { logged() == listOf(1) }
        tapTick(2)
        waitForReveal()
        assertEquals(listOf(1, 2), logged())
        close()
        waitUntilNoReveal()
        assertEquals(1, count(tick(1) and isOn()))
        assertEquals(1, count(tick(2) and isOn()))
    }

    @Test
    fun aTapOnATickBehindARevealIsNotTakenForOne() {
        openWorkout(restSec = 120)
        tapTick(1)
        waitUntil { logged() == listOf(1) }
        waitFor(tick(1) and isOn())
        compose.waitForIdle()
        val place: Offset = compose.onNode(tick(2)).fetchSemanticsNode().boundsInRoot.center
        land(coast[0].id)
        waitFor(anyReveal)
        compose.onRoot().performTouchInput { click(place) }
        letSettle()
        drainWrites()
        assertEquals(listOf(1), logged())

        if (count(anyReveal) > 0) close()
        waitUntilNoReveal()
        assertEquals("what the screen says", 0, count(tick(2) and isOn()))
        tapTick(2)
        waitUntil { logged() == listOf(1, 2) }
    }

    @Test
    fun aTickStillOnItsWayWhenTheRevealComesIsLogged() {
        openWorkout(restSec = 120)
        val gate = CompletableDeferred<Unit>()
        container.workoutWrites.add { gate.await() }
        tapTick(1)
        land(coast[0].id)
        waitForReveal()
        assertEquals(emptyList<Int>(), logged())
        // The reveal is closed before the tick was written.
        close()
        gate.complete(Unit)
        waitUntil { logged() == listOf(1) }
        waitUntilNoReveal()
        waitFor(tick(1) and isOn())
    }

    /** Rows that no version writes: every read of them throws. */
    @Test
    fun theLoggerWorksOverAGameThatCannotBeRead() {
        land(coast[0].id)
        container.database.openHelper.writableDatabase.apply {
            execSQL("UPDATE fish_catch SET water = 'NOWHERE'")
            execSQL("UPDATE game_cast SET water = 'NOWHERE'")
        }
        val failure = runCatching { runBlocking { container.gameReads.unseen.first() } }.exceptionOrNull()
        assertTrue("$failure", failure is Exception)

        openWorkout(restSec = 120)
        tapTick(1)
        waitUntil { logged() == listOf(1) }
        waitFor(tick(1) and isOn())
        compose.onNode(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab) and hasText("Today")).performClick()
        waitForSign("Today")
        // The routines and the start of a workout are there, without the game's numbers.
        waitFor(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton) and hasText("Empty"))
        letSettle()
        assertEquals(0, count(anyReveal))
        assertEquals(listOf(1), logged())
    }
}
