package com.example.reel_reps.ui.reveal

import androidx.lifecycle.viewModelScope
import com.example.reel_reps.core.game.CastSource
import com.example.reel_reps.core.roster.Roster
import com.example.reel_reps.data.WriteQueue
import com.example.reel_reps.data.db.FishCatchEntity
import com.example.reel_reps.data.game.RevealedFish
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private const val LONG_ENOUGH_MS = 60_001L

@OptIn(ExperimentalCoroutinesApi::class)
class FailSoftTest {
    private val warnings = mutableListOf<String>()
    private val warn = { message: String, _: Throwable? -> warnings += message }

    @Test
    fun whatCannotBeReadIsTriedAgainLater() = runTest {
        var tries = 0
        val read = flow {
            tries++
            if (tries < 3) throw IOException("unreadable")
            emit("fish")
        }
        assertEquals("fish", read.triedAgain("it", warn).first())
        assertEquals(3, tries)
        assertEquals(listOf("Could not read it", "Could not read it"), warnings)
        assertTrue("without a pause", testScheduler.currentTime >= 2 * 60_000)
    }

    @Test
    fun whatWasReadBeforeTheFailureIsKept() = runTest {
        var failed = false
        val read = flow {
            emit(if (failed) 2 else 1)
            if (!failed) {
                failed = true
                throw IOException("unreadable")
            }
        }
        assertEquals(listOf(1, 2), read.triedAgain("it", warn).toList())
    }

    @Test
    fun aCancelledReadStaysCancelled() = runTest {
        val read = flow<Int> { throw CancellationException("over") }
        val thrown = runCatching { read.triedAgain("it", warn).first() }.exceptionOrNull()
        assertTrue("$thrown", thrown is CancellationException)
        assertEquals(emptyList<String>(), warnings)
    }

    @Test
    fun whatFailsIsLoggedAndNull() = runTest {
        assertEquals(1, orNull("draw it", warn) { 1 })
        assertNull(orNull<Int>("draw it", warn) { throw IllegalStateException("no such fin") })
        assertEquals(listOf("Could not draw it"), warnings)
    }

    @Test
    fun aCancelledDrawingIsNoFailure() = runTest {
        val thrown = runCatching { orNull<Int>("draw it", warn) { throw CancellationException("over") } }.exceptionOrNull()
        assertTrue("$thrown", thrown is CancellationException)
        assertEquals(emptyList<String>(), warnings)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class RevealViewModelTest {
    private val warnings = mutableListOf<String>()
    private val seen = mutableListOf<List<Long>>()

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun resetMain() = Dispatchers.resetMain()

    private fun TestScope.viewModel(
        unseen: Flow<List<RevealedFish>>,
        strangers: Flow<List<FishCatchEntity>> = flowOf(emptyList()),
    ) = RevealViewModel(
        unseen,
        strangers,
        workoutInProgress = flowOf(false),
        writes = WriteQueue(backgroundScope),
        markSeen = { seen += it },
        warn = { message, _ -> warnings += message },
    )

    @Test
    fun unreadableCatchesShowNothingAndComeUpOnceTheyCanBeRead() = runTest {
        var readable = false
        val vm = viewModel(flow { if (readable) emit(listOf(caught())) else throw IOException("unreadable") })
        assertNull(vm.next.value)
        assertEquals(listOf("Could not read the unseen catches"), warnings)
        assertEquals(emptyList<List<Long>>(), seen)

        readable = true
        advanceTimeBy(LONG_ENOUGH_MS)
        assertEquals(Reveal.OfCatch(caught()), vm.next.value)
    }

    @Test
    fun unreadableStrangersDoNotKeepTheOthersAway() = runTest {
        val vm = viewModel(flowOf(listOf(caught())), flow { throw IOException("unreadable") })
        assertEquals(Reveal.OfCatch(caught()), vm.next.value)
        // Or it tries again for as long as the test's clock is run on.
        vm.viewModelScope.cancel()
    }

    @Test
    fun anUnknownAnimalIsMarkedAsSeenWithoutAReveal() = runTest {
        val strangers = MutableStateFlow(listOf(caught(7).catch.copy(speciesId = "nobody")))
        val vm = viewModel(flowOf(listOf(caught(8))), strangers)
        advanceTimeBy(1)
        assertEquals(listOf(listOf(7L)), seen)
        assertEquals(listOf("No reveal for [nobody]: not in the roster"), warnings)
        assertEquals(Reveal.OfCatch(caught(8)), vm.next.value)

        strangers.value = emptyList()
        advanceTimeBy(1)
        assertEquals(1, seen.size)
    }

    @Test
    fun aCatchIsMarkedAsSeenOnlyWhenItIsClosed() = runTest {
        val vm = viewModel(MutableStateFlow(listOf(caught(1), caught(2))))
        advanceTimeBy(1)
        assertEquals(emptyList<List<Long>>(), seen)
        vm.close(listOf(caught(1)))
        advanceTimeBy(1)
        assertEquals(listOf(listOf(1L)), seen)
        assertEquals(Reveal.OfCatch(caught(2)), vm.next.value)
    }

    @Test
    fun onlyThoseOutsideTheRosterAreStrangers() {
        val stranger = caught(2, CastSource.STEPS).catch.copy(speciesId = "nobody")
        assertEquals(listOf(stranger), strangersOf(Roster(listOf(wrasse)), listOf(caught(1).catch, stranger)))
    }
}
