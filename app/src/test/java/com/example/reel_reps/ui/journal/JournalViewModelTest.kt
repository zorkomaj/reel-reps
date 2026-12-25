package com.example.reel_reps.ui.journal

import androidx.lifecycle.SavedStateHandle
import com.example.reel_reps.core.game.Water
import com.example.reel_reps.data.db.GameCastEntity
import com.example.reel_reps.data.game.FishDetail
import com.example.reel_reps.data.game.GameOverview
import com.example.reel_reps.data.game.GameReads
import com.example.reel_reps.data.game.JournalSlot
import com.example.reel_reps.data.game.RevealedFish
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class JournalViewModelTest {
    /** Has one animal in the Coast, and knows no other. */
    private object Reads : GameReads {
        override val overview: Flow<GameOverview> = flowOf(overview())
        override fun journal(water: Water): Flow<List<JournalSlot>> =
            flowOf(if (water == Water.COAST) listOf(slot(species())) else emptyList())

        override fun fish(speciesId: String): Flow<FishDetail?> =
            flowOf(if (speciesId == species().id) caughtFish() else null)

        override val unseen: Flow<List<RevealedFish>> = flowOf(emptyList())
        override fun castsOf(workoutId: Long): Flow<List<GameCastEntity>> = flowOf(emptyList())
        override fun catchesOf(workoutId: Long): Flow<List<RevealedFish>> = flowOf(emptyList())
    }

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun resetMain() = Dispatchers.resetMain()

    private fun JournalViewModel.at(water: Water) = runBlocking { withTimeout(10_000) { state.first { it?.water == water } } }!!

    @Test
    fun theChosenWaterIsKept() {
        val saved = SavedStateHandle()
        val vm = JournalViewModel(Reads, Water.COAST, saved)
        assertEquals(1, vm.at(Water.COAST).slots.size)
        vm.show(Water.LAKE)
        assertEquals(0, vm.at(Water.LAKE).slots.size)
        // As after the process was killed.
        assertEquals("The Lake", JournalViewModel(Reads, Water.COAST, saved).at(Water.LAKE).title)
    }

    /** The bottom bar opens the journal without a water, and the handle holds that argument too. */
    @Test
    fun aRouteWithoutAWaterOpensTheCoast() {
        val saved = SavedStateHandle(mapOf("water" to null))
        assertEquals("The Coast", JournalViewModel(Reads, Water.COAST, saved).at(Water.COAST).title)
    }

    @Test
    fun aKeptNameThatIsMissingOrUnknownOpensTheFirstOpenWater() {
        for (name in listOf(null, "", "POND")) {
            val saved = SavedStateHandle(mapOf("chosenWater" to name))
            val vm = JournalViewModel(Reads, Water.COAST, saved)
            assertEquals("The River", vm.at(Water.RIVER).title)
            vm.show(Water.LAKE)
            assertEquals("The Lake", vm.at(Water.LAKE).title)
        }
    }

    @Test
    fun anUnknownAnimalHasNoPage() = runBlocking {
        fun page(id: String) = FishPageViewModel(Reads, id).state
        withTimeout(10_000) {
            assertEquals("Atlantic mackerel", page(species().id).first { it != null }!!.page!!.name)
            assertNull(page("nobody").first { it != null }!!.page)
        }
    }
}
