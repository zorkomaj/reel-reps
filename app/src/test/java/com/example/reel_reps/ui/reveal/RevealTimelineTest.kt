package com.example.reel_reps.ui.reveal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The table of UI spec 4.5. */
class RevealTimelineTest {
    private fun at(ms: Int) = RevealTimeline.at(ms)

    @Test
    fun silhouetteGrowsThenFlashesThenFishIsThere() {
        for ((ms, index) in listOf(0 to 0, 149 to 0, 150 to 1, 300 to 2, 450 to 3, 619 to 3)) {
            assertEquals("$ms", StageStep.Silhouette(index), at(ms).stage)
        }
        assertEquals(StageStep.Flash, at(620).stage)
        assertEquals(StageStep.Flash, at(719).stage)
        assertEquals(StageStep.Fish(burst = 0.0), at(720).stage)
    }

    @Test
    fun burstFliesOutTwelveTimesASecondAndIsGoneAfter1400() {
        assertEquals(StageStep.Fish(burst = 0.0), at(802).stage)
        assertEquals(StageStep.Fish(burst = 5.81), at(803).stage)
        assertTrue((at(1_399).stage as StageStep.Fish).burst != null)
        assertEquals(StageStep.Fish(burst = null), at(1_400).stage)
    }

    @Test
    fun panelDropsInFiveSteps() {
        assertEquals(listOf(-120, -120, -96, -72, -48, -24, 0, 0), listOf(0, 49, 50, 100, 150, 200, 250, 1_900).map { at(it).panelY })
    }

    @Test
    fun bannerSlamsInFourSteps() {
        assertNull(at(0).bannerY)
        assertNull(at(824).bannerY)
        assertEquals(listOf(-67.5f, -45f, -22.5f, 0f, 0f), listOf(825, 900, 975, 1_050, 1_900).map { at(it).bannerY })
    }

    @Test
    fun textAppearsPartByPart() {
        assertFalse(at(799).name)
        assertTrue(at(800).name)
        assertFalse(at(1_349).length)
        assertTrue(at(1_350).length)
        assertFalse(at(1_599).button)
        assertTrue(at(1_600).button)
    }

    @Test
    fun theEndIsTheFinalState() = assertEquals(
        RevealMoment(StageStep.Fish(null), panelY = 0, bannerY = 0f, name = true, length = true, button = true),
        at(RevealTimeline.END_MS),
    )

    @Test
    fun numberCountsUpFromNothingToTheLength() {
        assertEquals("0", RevealTimeline.countedLength(310, 0))
        assertEquals("0", RevealTimeline.countedLength(310, 1_350))
        assertEquals("16", RevealTimeline.countedLength(310, 1_625))
        assertEquals("31", RevealTimeline.countedLength(310, 1_900))
        assertEquals("31", RevealTimeline.countedLength(314, 9_000))
    }

    @Test
    fun aSmallOneCountsInMillimetres() {
        assertEquals("0.0", RevealTimeline.countedLength(74, 1_350))
        assertEquals("3.7", RevealTimeline.countedLength(74, 1_625))
        assertEquals("7.4", RevealTimeline.countedLength(74, 1_900))
        assertEquals("8", RevealTimeline.countedLength(80, 1_900))
    }
}
