package com.example.reel_reps.ui.pixel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KeypadEntryTest {
    /** Presses keys: digits and the comma as themselves, `<` for delete. */
    private fun typed(keys: String, initial: String = "45") = keys.fold(KeypadEntry(initial)) { entry, key ->
        when (key) {
            ',' -> entry.comma()
            '<' -> entry.backspace()
            else -> entry.digit(key)
        }
    }.text

    private fun stepped(from: String, up: Boolean, mode: KeypadMode = KeypadMode.Kg) =
        KeypadEntry(from).stepped(mode, up).text

    @Test
    fun theFirstDigitReplacesTheOldValue() {
        assertEquals("4", typed("4"))
        assertEquals("47,5", typed("47,5"))
        assertEquals("0,5", typed(",5"))
        assertEquals("5", typed("05"))
    }

    @Test
    fun deleteKeepsTheRestOfTheOldValue() {
        assertEquals("4", typed("<"))
        assertEquals("48", typed("<8"))
        assertEquals("", typed("<<<"))
    }

    @Test
    fun nothingThatCouldNotBeSavedCanBeTyped() {
        assertEquals("123", typed("1234"))
        assertEquals("1,25", typed("1,257"))
        assertEquals("1,2", typed("1,,2"))
        assertEquals("47.55", typed("<55", initial = "47.5"))
    }

    @Test
    fun stepsGoBothWaysAndStopAtTheLimits() {
        assertEquals("42.5", stepped("45", up = false))
        assertEquals("50", stepped("47,5", up = true))
        assertEquals("0", stepped("1", up = false))
        assertEquals("999", stepped("998", up = true))
        assertEquals("11", stepped("10", up = true, KeypadMode.Reps))
        assertEquals("35", stepped("40", up = false, KeypadMode.Seconds))
    }

    @Test
    fun aStepUnderstandsUnfinishedNumbers() {
        assertEquals("49.5", stepped("47,", up = true))
        assertEquals("2.5", stepped("", up = true))
    }

    @Test
    fun aStepIsReplacedByTheNextDigit() {
        assertEquals("6", KeypadEntry("45").stepped(KeypadMode.Kg, up = true).digit('6').text)
    }

    @Test
    fun onlyKilosHaveDecimals() {
        assertEquals(47.5, KeypadMode.Kg.parse("47,5")!!, 0.0)
        assertNull(KeypadMode.Reps.parse("47,5"))
        assertNull(KeypadMode.Kg.parse("47,"))
        assertNull(KeypadMode.Kg.parse(""))
    }
}
