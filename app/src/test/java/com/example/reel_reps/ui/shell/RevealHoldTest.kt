package com.example.reel_reps.ui.shell

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RevealHoldTest {
    private val hold = RevealHold()

    @Test
    fun nobodyHoldsAtFirst() = assertFalse(hold.held)

    @Test
    fun twoHoldersEachLetGoOfTheirOwn() {
        hold.hold()
        hold.hold()
        assertTrue(hold.held)
        hold.release()
        assertTrue(hold.held)
        hold.release()
        assertFalse(hold.held)
    }

    @Test
    fun aDialogAfterAnotherHoldsAgain() {
        hold.hold()
        hold.release()
        hold.hold()
        assertTrue(hold.held)
    }
}
