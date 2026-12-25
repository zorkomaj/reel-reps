package com.example.reel_reps.ui.tank

import com.example.reel_reps.AppContainer
import com.example.reel_reps.data.targetContext
import com.example.reel_reps.data.testContainer
import com.example.reel_reps.ui.freshContainer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

private const val TEST_DB = "tank-store-test.db"

class TankStoreTest {
    private lateinit var container: AppContainer

    @Before
    fun createContainer() {
        container = freshContainer(TEST_DB)
    }

    @After
    fun deleteDatabase() {
        container.database.close()
        targetContext().deleteDatabase(TEST_DB)
    }

    @Test
    fun theTankSurvivesARestartOfTheApp() = runBlocking {
        val bass = container.catchFish(BASS)
        val bream = container.catchFish(BREAM)
        container.tank.put(0, bass)
        container.tank.put(3, bream)
        container.database.close()

        container = testContainer(TEST_DB)
        assertEquals(listOf(0 to bass, 3 to bream), container.tank.tank.first().fish.map { it.place to it.catch.id })
        assertEquals(emptyList<Long>(), container.tank.candidates().first().map { it.catch.id })
    }

    /** It is kept in the table: a later version of the app may know it again. */
    @Test
    fun aFishTheRosterDoesNotKnowIsSkippedAndGivesUpItsPlace() = runBlocking {
        val unknown = container.catchFish(UNKNOWN)
        val bass = container.catchFish(BASS)
        container.tank.put(0, unknown)
        assertEquals(emptyList<Int>(), container.tank.tank.first().fish.map { it.place })
        assertEquals(listOf(0 to unknown), container.placed())

        container.tank.put(0, bass)
        assertEquals(listOf(bass), container.tank.tank.first().fish.map { it.catch.id })
        assertEquals("the unknown one is not offered", 0, container.tank.candidates().first().size)
    }

    @Test
    fun takingOutOfAnEmptyPlaceChangesNothing() = runBlocking {
        val bass = container.catchFish(BASS)
        container.tank.put(1, bass)
        container.tank.remove(0)
        assertEquals(listOf(1 to bass), container.placed())
    }
}
