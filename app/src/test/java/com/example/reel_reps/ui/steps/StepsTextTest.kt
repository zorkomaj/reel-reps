package com.example.reel_reps.ui.steps

import com.example.reel_reps.core.game.GameConfig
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
        assertEquals("0 of ${GameConfig.Default.seaCastsPerDay}", castsTodayText(GameConfig.Default.stepsPerCast - 1))
        assertEquals("1 of ${GameConfig.Default.seaCastsPerDay}", castsTodayText(GameConfig.Default.stepsPerCast))
        assertEquals("${GameConfig.Default.seaCastsPerDay} of ${GameConfig.Default.seaCastsPerDay}", castsTodayText(30_000))
    }

    @Test
    fun namesTheNumbersOfTheRules() {
        assertTrue(rewardTexts()[0].startsWith("Every ${GameConfig.Default.stepsPerCast.grouped()} steps"))
        assertTrue(rewardTexts()[1].startsWith("Every 2,000 steps"))
    }
}
