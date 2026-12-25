package com.example.reel_reps.ui.measurements

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class MeasurementTextTest {
    @Test
    fun kindsReadAsWords() {
        val expected = mapOf(
            BODYWEIGHT to "Bodyweight",
            "fat_percent" to "Body fat",
            "left_bicep_cm" to "Left bicep",
            "waist_in" to "Waist",
            "some_New metric" to "Some New metric",
            "" to "(no name)",
        )
        assertEquals(expected.values.toList(), expected.keys.map(::metricLabel))
    }

    @Test
    fun valuesCarryTheirUnit() {
        assertEquals("80.5 kg", valueText(BODYWEIGHT, 80.5))
        assertEquals("14 %", valueText("fat_percent", 14.0))
        assertEquals("33.25 cm", valueText("neck_cm", 33.25))
        assertEquals("30 in", valueText("waist_in", 30.0))
        assertEquals("4", valueText("steps", 4.0))
    }

    @Test
    fun todayIsMeasuredNowAndAnotherDayAtNoon() {
        val now = ZonedDateTime.of(2026, 3, 29, 7, 5, 42, 9, ZoneId.of("Europe/Ljubljana"))
        assertEquals(now.withSecond(0).withNano(0).toInstant().toEpochMilli(), measuredAtMs(now.toLocalDate(), now))
        val before = LocalDate.of(2026, 3, 28)
        assertEquals(before.atTime(12, 0).atZone(now.zone).toInstant().toEpochMilli(), measuredAtMs(before, now))
    }

    @Test
    fun storedKindsCanBeEnteredTooIfTheirUnitIsKnown() {
        val kinds = enterableMetrics(listOf("lean_mass_kg", "steps", BODYWEIGHT))
        assertEquals(BODYWEIGHT, kinds.first())
        assertEquals("lean_mass_kg", kinds.last())
        assertEquals(kinds.distinct(), kinds)
        assertFalse("steps" in kinds)
    }
}
