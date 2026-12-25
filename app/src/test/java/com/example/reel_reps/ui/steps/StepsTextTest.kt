package com.example.reel_reps.ui.steps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The numbers come from the rules in the core module. */
class StepsTextTest {
    @Test
    fun saysHowFarTheNextBaitIs() {
        assertEquals("1,930", 1_930.grouped())
        assertEquals("70 to next bait", nextBaitText(1_930))
        assertEquals("2,000 to next bait", nextBaitText(0))
        assertEquals(.965f, baitProgress(1_930), .001f)
        assertEquals(0f, baitProgress(0), 0f)
    }

    @Test
    fun isFullOnceAllBaitOfTheDayIsEarned() {
        assertEquals("All of today's bait is earned", nextBaitText(10_000))
        assertEquals(1f, baitProgress(10_000), 0f)
    }

    @Test
    fun countsTheCastsOfTheDayUpToTheirLimit() {
        assertEquals("0 of 2", castsTodayText(3_999))
        assertEquals("1 of 2", castsTodayText(4_000))
        assertEquals("2 of 2", castsTodayText(30_000))
    }

    @Test
    fun namesTheNumbersOfTheRules() {
        assertTrue(rewardTexts()[0].startsWith("Every 4,000 steps"))
        assertTrue(rewardTexts()[1].startsWith("Every 2,000 steps"))
    }
}
