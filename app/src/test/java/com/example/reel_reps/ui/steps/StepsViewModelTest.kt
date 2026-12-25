package com.example.reel_reps.ui.steps

import com.example.reel_reps.steps.StepAccess
import com.example.reel_reps.steps.StepLook
import com.example.reel_reps.steps.StepSource
import java.time.LocalDate
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StepsViewModelTest {
    private val today = LocalDate.of(2026, 3, 30)
    private var found: StepLook = StepLook.NoAccess
    private var hold: CompletableDeferred<Unit>? = null
    private val asked = mutableListOf<Pair<LocalDate, LocalDate>>()
    private var settled = 0

    private val source = object : StepSource {
        override suspend fun access() = StepAccess.GRANTED
        override suspend fun stepsPerDay(from: LocalDate, to: LocalDate) = emptyMap<Long, Int>()
        override suspend fun look(from: LocalDate, to: LocalDate): StepLook {
            asked += from to to
            val answer = found
            hold?.await()
            return answer
        }
    }

    private lateinit var vm: StepsViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        vm = StepsViewModel(source, flowOf(1), settle = { settled++ }, today = { today })
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun days(steps: Int) = StepLook.Days(mapOf(today.toEpochDay() to steps))

    @Test
    fun readsNothingUntilThePageIsShown() {
        assertEquals(StepsUiState.Reading, vm.state.value)
        assertEquals(0, asked.size)
    }

    @Test
    fun readsTheLast28DaysAndSettlesThem() {
        found = days(1_930)
        vm.refresh()
        assertEquals(listOf(LocalDate.of(2026, 3, 3) to today), asked)
        assertEquals(StepsUiState.Working(1_930), vm.state.value)
        assertEquals(1, settled)
    }

    @Test
    fun settlesNothingWithoutAReading() {
        for (look in listOf(StepLook.NoAccess, StepLook.Failed, StepLook.Unavailable, StepLook.NeedsUpdate)) {
            found = look
            vm.refresh()
        }
        assertEquals(0, settled)
    }

    @Test
    fun twoRefusalsLeadToTheSettingsAndAccessGivenThereCounts() {
        vm.refresh()
        assertEquals(StepsUiState.NotAsked, vm.state.value)
        vm.onAnswered(granted = false)
        assertEquals(StepsUiState.Refused(canAskAgain = true), vm.state.value)
        vm.onAnswered(granted = false)
        assertEquals(StepsUiState.Refused(canAskAgain = false), vm.state.value)

        found = days(10)
        vm.refresh()
        assertEquals(StepsUiState.Working(10), vm.state.value)
    }

    @Test
    fun accessTakenBackIsSeenOnReturn() {
        found = days(10)
        vm.refresh()
        found = StepLook.NoAccess
        vm.refresh()
        assertEquals(StepsUiState.NotAsked, vm.state.value)
    }

    @Test
    fun aFailedReadingCanBeTriedAgain() {
        found = StepLook.Failed
        vm.refresh()
        assertEquals(StepsUiState.Failed, vm.state.value)

        val gate = CompletableDeferred<Unit>()
        hold = gate
        found = days(5)
        vm.tryAgain()
        assertEquals(StepsUiState.Reading, vm.state.value)
        gate.complete(Unit)
        assertEquals(StepsUiState.Working(5), vm.state.value)
    }

    @Test
    fun aLateOlderReadingDoesNotReplaceANewerOne() {
        val gate = CompletableDeferred<Unit>()
        hold = gate
        vm.refresh()
        hold = null
        found = days(5)
        vm.refresh()
        gate.complete(Unit)
        assertEquals(StepsUiState.Working(5), vm.state.value)
    }
}
