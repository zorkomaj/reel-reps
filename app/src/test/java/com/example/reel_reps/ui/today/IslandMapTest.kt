package com.example.reel_reps.ui.today

import org.junit.Assert.assertEquals
import org.junit.Test

class IslandMapTest {
    @Test
    fun aLabelThatItsNameFitsKeepsTheMockupsWidth() {
        assertEquals(212, labelWidthPx(ownPx = 212, nameEndPx = 204, insetPx = 4, artPx = 4))
        assertEquals(212, labelWidthPx(ownPx = 212, nameEndPx = 212, insetPx = 4, artPx = 4))
    }

    @Test
    fun aGrownLabelHasRoomBesideItsNameInWholeArtPixels() {
        assertEquals(290, labelWidthPx(ownPx = 265, nameEndPx = 282, insetPx = 5, artPx = 5))
        assertEquals(290, labelWidthPx(ownPx = 265, nameEndPx = 285, insetPx = 5, artPx = 5))
    }
}
