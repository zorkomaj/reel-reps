package com.example.reel_reps.ui.steps

import com.example.reel_reps.steps.StepLook
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StepsUiStateTest {
    private val today = LocalDate.of(2026, 3, 30)
    private val day = today.toEpochDay()

    private fun of(look: StepLook, refusals: Int = 0) = stateOf(look, refusals, today)

    @Test
    fun everyLookIsAState() {
        assertEquals(StepsUiState.Unavailable, of(StepLook.Unavailable))
        assertEquals(StepsUiState.NeedsUpdate, of(StepLook.NeedsUpdate))
        assertEquals(StepsUiState.Failed, of(StepLook.Failed))
        assertEquals(StepsUiState.NotAsked, of(StepLook.NoAccess))
        assertEquals(StepsUiState.Refused(canAskAgain = true), of(StepLook.NoAccess, refusals = 1))
        assertEquals(StepsUiState.Refused(canAskAgain = false), of(StepLook.NoAccess, refusals = 2))
        assertEquals(StepsUiState.Refused(canAskAgain = false), of(StepLook.NoAccess, refusals = 3))
    }

    @Test
    fun noDataMeansNoStepsOnAnyDay() {
        assertEquals(StepsUiState.NoData, of(StepLook.Days(emptyMap())))
        assertEquals(StepsUiState.NoData, of(StepLook.Days(mapOf(day to 0))))
        assertEquals(StepsUiState.Working(0), of(StepLook.Days(mapOf(day - 1 to 4_000))))
        assertEquals(StepsUiState.Working(1_930), of(StepLook.Days(mapOf(day to 1_930))))
    }

    @Test
    fun everyStateWithoutStepsSaysWhatToDo() {
        val states = listOf(
            StepsUiState.Unavailable, StepsUiState.NeedsUpdate, StepsUiState.NotAsked, StepsUiState.Refused(true),
            StepsUiState.Refused(false), StepsUiState.Failed, StepsUiState.NoData,
        )
        for (state in states) assertTrue("$state", messageFor(state)!!.actions.isNotEmpty())
        assertTrue(messageFor(StepsUiState.Reading)!!.actions.isEmpty())
        assertNull(messageFor(StepsUiState.Working(1)))
    }

    @Test
    fun afterTwoRefusalsThePageShowsTheWayInsteadOfAsking() {
        val once = messageFor(StepsUiState.Refused(canAskAgain = true))!!
        assertEquals(listOf(StepsAction.ASK_AGAIN, StepsAction.OPEN_HEALTH_CONNECT), once.actions)
        val twice = messageFor(StepsUiState.Refused(canAskAgain = false))!!
        assertEquals(listOf(StepsAction.OPEN_HEALTH_CONNECT), twice.actions)
        assertTrue(WHERE_TO_ALLOW in twice.paragraphs)
    }

    @Test
    fun anErrorIsNotCalledARefusal() =
        assertEquals("Could not read steps.", messageFor(StepsUiState.Failed)!!.problem)
}
