package com.example.reel_reps.ui.measurements

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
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
    fun withNothingStoredTheUsualKindsCanBeEntered() {
        val kinds = enterableMetrics(emptyList())
        assertEquals(BODYWEIGHT, kinds.first())
        assertEquals(13, kinds.size)
    }

    @Test
    fun storedKindsComeFirstAndBodyweightBeforeThem() {
        val kinds = enterableMetrics(listOf("steps", "lean_mass_kg", BODYWEIGHT))
        assertEquals(listOf(BODYWEIGHT, "lean_mass_kg", "steps", "fat_percent"), kinds.take(4))
        assertEquals(15, kinds.size)
    }

    /** Else one kind would become two series. */
    @Test
    fun aUsualKindIsNotOfferedBesideAStoredOneOfTheSameName() {
        val kinds = enterableMetrics(listOf("waist", "neck_in", "weight_lbs"))
        assertEquals(listOf("weight_lbs", "neck_in", "waist"), kinds.take(3))
        assertEquals(13, kinds.size)
        assertEquals(emptyList<String>(), listOf(BODYWEIGHT, "neck_cm", "waist_cm").filter { it in kinds })
    }

    /** The form starts at bodyweight, whatever it is called. */
    @Test
    fun oneOfTheKindsIsAlwaysBodyweight() {
        for (stored in listOf("BodyWeight_kg", "BODYWEIGHT", "bodyweight_lbs", "weight_kg", "waist_cm")) {
            assertEquals(stored, 1, enterableMetrics(listOf(stored)).count(::isBodyweight))
        }
        assertEquals("BodyWeight_kg", enterableMetrics(listOf("BodyWeight_kg", "arm")).first())
    }

    @Test
    fun kindsOfOneNameShowTheirUnit() {
        val kinds = listOf("waist_cm", "waist_in", "hips_cm", "neck", "neck_cm")
        assertEquals(listOf("Waist cm", "Waist in", "Hips", "Neck", "Neck cm"), kinds.map(metricLabels(kinds)::getValue))
    }

    @Test
    fun theKeypadShowsTheUnitOfEveryKind() {
        val kinds = listOf(BODYWEIGHT, "weight_lbs", "waist_cm", "waist_in", "fat_percent", "steps")
        assertEquals(listOf("kg", "lb", "cm", "in", "%", ""), kinds.map { keypadFor(it).unit })
    }
}
