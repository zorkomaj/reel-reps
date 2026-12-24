package com.example.reel_reps.core.hevy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

/** All measurements here are invented. */
class HevyMeasurementsTest {
    private val zone = ZoneId.of("Europe/Ljubljana")

    private fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int) =
        LocalDateTime.of(year, month, day, hour, minute).atZone(zone).toInstant().toEpochMilli()

    private fun messageFor(text: String): String? =
        assertThrows(HevyCsvException::class.java) { HevyMeasurements.parse(text, zone) }.message

    @Test fun oneRowPerNonEmptyMetric() {
        val text = """
            "date","weight_kg","fat_percent","neck_cm"
            "9 Nov 2026, 07:05",70.5,,33
            "18 Oct 2026, 18:22",,12.25,
        """.trimIndent()
        val expected = listOf(
            MeasurementRow(at(2026, 11, 9, 7, 5), "weight_kg", 70.5),
            MeasurementRow(at(2026, 11, 9, 7, 5), "neck_cm", 33.0),
            MeasurementRow(at(2026, 10, 18, 18, 22), "fat_percent", 12.25),
        )
        assertEquals(expected, HevyMeasurements.parse(text, zone))
    }

    @Test fun allEmptyRowGivesNothing() {
        val text = "\"date\",\"weight_kg\",\"neck_cm\"\n\"9 Nov 2026, 07:05\",,\n"
        assertEquals(emptyList<MeasurementRow>(), HevyMeasurements.parse(text, zone))
    }

    @Test fun metricNamesAreHeaderNames() {
        val text = """
            "left_bicep_cm","date","some_New metric"
            30,"9 Nov 2026, 07:05",4
        """.trimIndent()
        assertEquals(listOf("left_bicep_cm", "some_New metric"), HevyMeasurements.parse(text, zone).map { it.metric })
    }

    // Beyond the plan's list.

    @Test fun badInputThrows() {
        assertEquals("missing column: date", messageFor("\"weight_kg\"\n70\n"))
        assertEquals(
            """line 2: cannot read date "2026-11-09"""",
            messageFor("\"date\",\"weight_kg\"\n\"2026-11-09\",70\n"),
        )
        assertEquals(
            """line 3: cannot read number "heavy"""",
            messageFor("\"date\",\"weight_kg\"\n\"9 Nov 2026, 07:05\",70\n\"9 Nov 2026, 07:06\",heavy\n"),
        )
    }
}
