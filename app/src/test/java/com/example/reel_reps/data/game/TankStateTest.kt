package com.example.reel_reps.data.game

import com.example.reel_reps.core.game.TankRules
import com.example.reel_reps.core.roster.Roster
import com.example.reel_reps.data.db.PlacedCatch
import com.example.reel_reps.ui.tank.caught
import com.example.reel_reps.ui.tank.species
import org.junit.Assert.assertEquals
import org.junit.Test

class TankStateTest {
    private val roster = Roster(listOf(species("bass"), species("bream")))

    @Test
    fun placesGoByTheKnownSpeciesCaught() {
        val state = tankState(emptyList(), listOf("bass", "bream", "unknown"), roster)
        assertEquals(TankRules.places(2), state.places)
        assertEquals(emptyList<TankFish>(), state.fish)
    }

    @Test
    fun aFishTheRosterDoesNotKnowIsSkipped() {
        val placed = listOf(PlacedCatch(0, caught(1, "unknown")), PlacedCatch(2, caught(2, "bass")))
        assertEquals(listOf(2 to "bass"), tankState(placed, listOf("bass"), roster).fish.map { it.place to it.species.id })
    }

    @Test
    fun aFishKeepsAPlaceThatIsNoLongerEarned() {
        val last = TankRules.places(1) + 3
        assertEquals(last + 1, tankState(listOf(PlacedCatch(last, caught(1, "bass"))), listOf("bass"), roster).places)
    }
}
