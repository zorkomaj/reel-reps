package com.example.reel_reps.data.game

import com.example.reel_reps.AppContainer
import com.example.reel_reps.core.game.CastResult
import com.example.reel_reps.core.game.CastSource
import com.example.reel_reps.core.game.CastState
import com.example.reel_reps.core.game.Water
import com.example.reel_reps.core.logging.Outcome
import com.example.reel_reps.data.NOW
import com.example.reel_reps.data.db.FishCatchEntity
import com.example.reel_reps.data.db.GameCastEntity
import com.example.reel_reps.data.targetContext
import com.example.reel_reps.ui.freshContainer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

private const val TEST_DB = "tank-test.db"

/** With the bundled roster, in which the Coast's first species are fixed. */
class TankRepositoryTest {
    private lateinit var container: AppContainer

    @Before
    fun createContainer() {
        container = freshContainer(TEST_DB)
    }

    @After
    fun deleteDatabase() {
        targetContext().deleteDatabase(TEST_DB)
    }

    private suspend fun catchFish(speciesId: String): Long {
        val game = container.database.gameDao()
        val castId = game.insertCast(
            GameCastEntity(
                serial = game.nextSerial(), source = CastSource.SET, water = Water.COAST, setId = null, workoutId = null,
                exerciseId = null, epochDay = 1_000, atMs = NOW, outcome = Outcome.MATCHED, xp = 20,
                state = CastState.LANDED, result = CastResult.FISH, baited = false, landedWater = Water.COAST,
                speciesId = speciesId, sizeRoll = .5, shiny = false,
            ),
        )
        return game.insertCatch(
            FishCatchEntity(
                castId = castId, speciesId = speciesId, water = Water.COAST, source = CastSource.SET, exerciseId = null,
                lengthMm = 350, shiny = false, trophy = false, fullRest = false, atMs = NOW, epochDay = 1_000,
                bestBeforeMm = null, seen = true,
            ),
        )
    }

    private suspend fun inTank() = container.tank.tank.first().fish.map { it.place to it.catch.id }

    private suspend fun outside() = container.tank.candidates().first().map { it.catch.id }

    @Test
    fun putSwapMoveAndTakeOut() = runBlocking {
        val bass = catchFish("dicentrarchus_labrax")
        val bream = catchFish("sparus_aurata")
        catchFish("no_such_species")
        assertEquals(listOf(bream, bass), outside())

        container.tank.put(0, bass)
        assertEquals(listOf(0 to bass), inTank())
        assertEquals(listOf(bream), outside())

        container.tank.put(0, bream)
        assertEquals("the one before is out again", listOf(0 to bream), inTank())
        assertEquals(listOf(bass), outside())

        container.tank.put(2, bream)
        assertEquals("a fish is in one place only", listOf(2 to bream), inTank())

        container.tank.remove(2)
        assertEquals(emptyList<Pair<Int, Long>>(), inTank())
        assertEquals(listOf(bream, bass), outside())
    }
}
