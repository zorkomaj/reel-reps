package com.example.reel_reps.ui.tank

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The mockup's favourites with the sizes of UI spec 5.11. */
private val SAMPLE = listOf(
    FishSize(68, 14, 67), FishSize(54, 44, 53), FishSize(45, 14, 43),
    FishSize(46, 20, 45), FishSize(51, 28, 49), FishSize(26, 10, 25),
)

class SwimPathTest {
    private fun places(seconds: Double) = SwimPath.at(seconds, SAMPLE).map { it.x to it.y }

    private fun many(count: Int) = List(count) { SAMPLE[it % SAMPLE.size] }

    /** Worked out apart from this code, from the mockup's own formula. At 4.15 they are where the reference picture has them. */
    @Test
    fun theMockupsSixSwimAsInTheMockup() {
        assertEquals(listOf(13 to 19, 98 to 47, 56 to 32, 62 to 133, 40 to 86, 149 to 111), places(4.15))
        assertEquals(listOf(209 to 18, 230 to 47, 57 to 35, 221 to 133, 225 to 83, 89 to 112), places(30.6))
        assertEquals(listOf(33 to 18, 147 to 45, 31 to 33, 144 to 131, 115 to 85, -60 to 112), places(50.1))
        assertEquals(listOf(true, false, true, false, false, true), SwimPath.at(30.6, SAMPLE).map { it.mirrored })
    }

    @Test
    fun theTailBeatsFourTimesASecondAndTheHeadStays() {
        val long = SwimPath.at(4.1, SAMPLE).first()
        val short = SwimPath.at(4.3, SAMPLE).first()
        assertEquals(false to true, long.shortTail to short.shortTail)
        assertEquals("the nose moves on by 2 at 9 a second", long.x + 68 + 2, short.x + 67)
    }

    @Test
    fun atMostTwelveSwimAndNoneTwice() {
        assertEquals(12, SwimPath.MAX_SWIMMING)
        for (count in listOf(0, 1, 12, 13, 24, 30)) for (second in 0..600 step 7) {
            val fish = SwimPath.at(second.toDouble(), many(count)).map { it.fish }
            assertEquals(minOf(count, 12), fish.size)
            assertEquals(fish.size, fish.toSet().size)
        }
    }

    @Test
    fun allGetTheirTurnWithinAFewMinutes() {
        for (count in listOf(13, 18, 24, 30)) {
            val seen = (0..900).flatMap { second -> SwimPath.at(second.toDouble(), many(count)).map { it.fish } }.toSet()
            assertEquals("of $count", (0 until count).toSet(), seen)
        }
    }

    @Test
    fun theyChangePlacesOnlyBeyondTheGlass() {
        val fish = many(24) + FishSize(150, 90, 148) // shares the first lane, and is longer than the way out
        fun gone(one: Swimming) = one.x >= ReefArt.WIDTH || one.x + fish[one.fish].width <= 0
        var before = SwimPath.at(0.0, fish)
        var changes = 0
        for (step in 1..9_000) {
            val now = SwimPath.at(step * .083, fish)
            for (lane in now.indices) if (now[lane].fish != before[lane].fish) {
                changes++
                assertTrue("$step, lane $lane", gone(now[lane]) && gone(before[lane]))
            }
            before = now
        }
        assertTrue(changes > 0)
    }

    @Test
    fun theLargestFishStaysInTheWater() {
        val fish = List(12) { FishSize(148, 110, 146) }
        for (second in 0..60) for (one in SwimPath.at(second.toDouble(), fish)) {
            assertTrue("${one.y}", one.y >= 0 && one.y + 110 <= 178)
        }
    }

    @Test
    fun aStillTankShowsWholeFishWithTheirFullTails() {
        val still = SwimPath.at(1.3, many(12), stillTurn = 0)
        assertTrue(still.none { it.shortTail })
        for (one in still) assertTrue("fish ${one.fish}", one.x + many(12)[one.fish].width > 20 && one.x < ReefArt.WIDTH - 20)
        assertEquals((0..11).toList(), still.map { it.fish })
        assertEquals((12..23).toList(), SwimPath.at(1.3, many(24), stillTurn = 1).map { it.fish })
    }
}
