package com.example.reel_reps.core.logging

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Locale

class NumberEntryTest {
    private fun assertKg(expected: Double, text: String) = assertEquals(text, expected, NumberEntry.parseKg(text))

    private fun assertNoKg(vararg texts: String) =
        texts.forEach { assertNull("\"$it\"", NumberEntry.parseKg(it)) }

    private fun assertNoReps(vararg texts: String) =
        texts.forEach { assertNull("\"$it\"", NumberEntry.parseReps(it)) }

    @Test fun kgTakesDotOrComma() {
        assertKg(47.5, "47.5")
        assertKg(47.5, "47,5")
        assertKg(47.25, "47,25")
        assertKg(47.0, "47")
    }

    @Test fun kgIgnoresSpaceAround() = assertKg(45.0, " 45 ")

    @Test fun kgRangeIsZeroTo999() {
        assertKg(0.0, "0")
        assertKg(999.0, "999")
        assertKg(999.0, "999.00")
        assertNoKg("999.5", "999.01", "1000")
    }

    @Test fun kgRefusesEmptyAndWords() = assertNoKg("", "  ", "abc", "NaN", "45kg")

    @Test fun kgRefusesSigns() = assertNoKg("-5", "+5", "-0")

    @Test fun kgRefusesExponents() = assertNoKg("1e2", "1E2")

    @Test fun kgRefusesSpaceInside() = assertNoKg("4 5", "47 .5", "47. 5")

    @Test fun kgRefusesTwoSeparators() = assertNoKg("4.7.5", "4,7,5", "4.7,5", "4..5")

    @Test fun kgRefusesLeadingOrTrailingSeparator() = assertNoKg(".5", ",5", "5.", "5,", ".")

    @Test fun kgRefusesMoreThanTwoDecimals() = assertNoKg("47.125", "47,500")

    @Test fun kgRefusesNonAsciiDigits() = assertNoKg("\u0664\u0665", "\uFF14\uFF15")

    @Test fun repsAreWholeNumbersTo999() {
        assertEquals(10, NumberEntry.parseReps("10"))
        assertEquals(10, NumberEntry.parseReps(" 10 "))
        assertEquals(0, NumberEntry.parseReps("0"))
        assertEquals(999, NumberEntry.parseReps("999"))
        assertNoReps("1000", "10.5", "10,5", "10.", "-1", "+1", "", "abc", "1 0", "1e2", "\u0661\u0660")
    }

    @Test fun formatDropsTrailingZeros() {
        assertEquals("45", NumberEntry.formatKg(45.0))
        assertEquals("47.5", NumberEntry.formatKg(47.5))
        assertEquals("47.25", NumberEntry.formatKg(47.25))
        assertEquals("0", NumberEntry.formatKg(0.0))
        assertEquals("100", NumberEntry.formatKg(100.0))
    }

    @Test fun formatRoundsHalfUpToTwoDecimals() {
        assertEquals("47.13", NumberEntry.formatKg(47.125))
        assertEquals("1.01", NumberEntry.formatKg(1.005))
        assertEquals("47.12", NumberEntry.formatKg(47.1249))
        assertEquals("0.3", NumberEntry.formatKg(0.1 + 0.2))
        assertEquals("48", NumberEntry.formatKg(47.999))
    }

    @Test fun formatNeverUsesAnExponent() {
        assertEquals("0", NumberEntry.formatKg(0.0001))
        assertEquals("20000000", NumberEntry.formatKg(2.0e7))
    }

    @Test fun formatIgnoresTheMachinesLocale() {
        val before = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMANY)
            assertEquals("47.5", NumberEntry.formatKg(47.5))
            assertEquals("1234.5", NumberEntry.formatKg(1234.5))
        } finally {
            Locale.setDefault(before)
        }
    }

    @Test fun everyQuarterKiloSurvivesFormatAndParse() {
        for (quarters in 0..999 * 4) {
            val kg = quarters / 4.0
            assertKg(kg, NumberEntry.formatKg(kg))
        }
    }
}
