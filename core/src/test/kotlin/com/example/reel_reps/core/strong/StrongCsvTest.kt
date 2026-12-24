package com.example.reel_reps.core.strong

import com.example.reel_reps.core.hevy.readCsv
import com.example.reel_reps.core.logging.SetType
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

/** The workouts are invented, except in [publishedSample]. */
class StrongCsvTest {
    private val zone = ZoneId.of("Europe/Ljubljana")

    private fun at(utc: String) = Instant.parse(utc).toEpochMilli()

    private val start = at("2026-11-09T06:05:09Z")
    private val minute = 60_000L

    private fun set(kg: Double? = null, reps: Int? = null, seconds: Int? = null, type: SetType = SetType.NORMAL) =
        ExportSet(type, kg, reps, seconds)

    private fun workout(
        vararg exercises: ExportExercise,
        name: String = "Legs",
        startMs: Long = start,
        lengthMs: Long = 44 * minute,
        notes: String = "",
    ) = ExportWorkout(name, startMs, startMs + lengthMs, notes, exercises.toList())

    private fun rows(workout: ExportWorkout, layout: StrongLayout = StrongLayout.SEMICOLON) =
        StrongCsv.write(listOf(workout), zone, layout).removeSuffix("\n").split("\n").drop(1)

    private fun oneSet(set: ExportSet, layout: StrongLayout = StrongLayout.SEMICOLON) =
        rows(workout(ExportExercise("Squat", "", listOf(set))), layout).single()

    private fun duration(lengthMs: Long, layout: StrongLayout = StrongLayout.SEMICOLON): String {
        val row = rows(workout(ExportExercise("Squat", "", listOf(set(60.0, 5))), lengthMs = lengthMs), layout).single()
        return if (layout == StrongLayout.SEMICOLON) row.substringAfterLast(";") else row.split(",")[2]
    }

    @Test fun headerMatchesStrongExactly() {
        val header = "Date;Workout Name;Exercise Name;Set Order;Weight;Weight Unit;Reps;RPE;Distance;Distance Unit;" +
            "Seconds;Notes;Workout Notes;Workout Duration"
        val text = StrongCsv.write(listOf(workout(ExportExercise("Squat", "", listOf(set(60.0, 5))))), zone)
        assertEquals(header, text.substringBefore("\n"))
    }

    /** The published sample, whose second line leaves the empty notes unquoted. This writer always quotes them. */
    @Test fun publishedSample() {
        val utc = ZoneId.of("UTC")
        val sampleStart = at("2023-07-30T16:49:28Z")
        val exercise = ExportExercise("Bench Press (Dumbbell)", "", listOf(set(14.0, 8), set(12.0, 8)))
        val arms = workout(exercise, name = "Arms", startMs = sampleStart)
        val expected = """
            Date;Workout Name;Exercise Name;Set Order;Weight;Weight Unit;Reps;RPE;Distance;Distance Unit;Seconds;Notes;Workout Notes;Workout Duration
            2023-07-30 16:49:28;"Arms";"Bench Press (Dumbbell)";1;14;kg;8;;;;0;"";"";44m
            2023-07-30 16:49:28;"Arms";"Bench Press (Dumbbell)";2;12;kg;8;;;;0;"";"";44m

        """.trimIndent()
        assertEquals(expected, StrongCsv.write(listOf(arms), utc))
    }

    @Test fun oneRowPerSetInOrder() {
        val later = workout(
            ExportExercise("Squat", "Belt on", listOf(set(60.0, 5), set(50.0, 8))),
            ExportExercise("Skipped", "Never written", emptyList()),
            ExportExercise("Calf Raise", "", listOf(set(40.0, 12))),
            notes = "Tired",
        )
        val earlier = workout(ExportExercise("Row", "", listOf(set(30.0, 10))), name = "Back", startMs = start - 1_000)
        val expected = """
            2026-11-09 07:05:08;"Back";"Row";1;30;kg;10;;;;0;"";"";44m
            2026-11-09 07:05:09;"Legs";"Squat";1;60;kg;5;;;;0;"Belt on";"Tired";44m
            2026-11-09 07:05:09;"Legs";"Squat";2;50;kg;8;;;;0;"Belt on";"Tired";44m
            2026-11-09 07:05:09;"Legs";"Calf Raise";1;40;kg;12;;;;0;"";"Tired";44m

        """.trimIndent()
        assertEquals(expected, StrongCsv.write(listOf(later, earlier), zone).substringAfter("\n"))
    }

    @Test fun dateAndDurationFormats() {
        val squat = ExportExercise("Squat", "", listOf(set(60.0, 5)))
        val summer = workout(squat, startMs = at("2026-07-01T22:30:00Z"))
        assertEquals("2026-07-02 00:30:00", rows(summer).single().substringBefore(";"))

        assertEquals("0m", duration(0))
        assertEquals("0m", duration(minute - 1))
        assertEquals("0m", duration(-90 * minute))
        assertEquals("59m", duration(60 * minute - 1))
        assertEquals("1h 0m", duration(60 * minute))
        assertEquals("1h 5m", duration(65 * minute))
        assertEquals("25h 1m", duration((25 * 60 + 1) * minute))
    }

    @Test fun weightsInKgWithDotDecimal() {
        val before = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMANY)
            val prefix = "2026-11-09 07:05:09;\"Legs\";\"Squat\";1;"
            assertEquals("""${prefix}47.5;kg;8;;;;0;"";"";44m""", oneSet(set(47.5, 8)))
            assertEquals("""${prefix}47.25;kg;8;;;;0;"";"";44m""", oneSet(set(47.25, 8)))
            assertEquals("""${prefix}100;kg;8;;;;0;"";"";44m""", oneSet(set(100.0, 8)))
        } finally {
            Locale.setDefault(before)
        }
    }

    @Test fun missingValuesAreWrittenAsZero() {
        val prefix = "2026-11-09 07:05:09;\"Legs\";\"Squat\";1;"
        assertEquals("""${prefix}0;kg;10;;;;0;"";"";44m""", oneSet(set(reps = 10)))
        assertEquals("""${prefix}0;kg;0;;;;75;"";"";44m""", oneSet(set(seconds = 75)))
    }

    /** No source shows how Strong marks a warm-up, so it is an ordinary numbered set. */
    @Test fun warmupWrittenAsStrongWritesIt() {
        val sets = listOf(set(20.0, 12, type = SetType.WARMUP), set(60.0, 5))
        val expected = listOf(
            """2026-11-09 07:05:09;"Legs";"Squat";1;20;kg;12;;;;0;"";"";44m""",
            """2026-11-09 07:05:09;"Legs";"Squat";2;60;kg;5;;;;0;"";"";44m""",
        )
        assertEquals(expected, rows(workout(ExportExercise("Squat", "", sets))))
    }

    @Test fun fieldsWithCommasOrQuotesAreQuoted() {
        val awkward = workout(
            ExportExercise("Squat; \"low\" bar", "Slow,\r\nthen\nfast", listOf(set(60.0, 5))),
            name = "Legs, heavy",
            notes = "He said \"go\"",
        )
        assertEquals(
            listOf(
                "2026-11-09 07:05:09;\"Legs, heavy\";\"Squat; \"\"low\"\" bar\";1;60;kg;5;;;;0;" +
                    "\"Slow, then fast\";\"He said \"\"go\"\"\";44m",
            ),
            rows(awkward),
        )
    }

    @Test fun emptyListGivesHeaderOnly() {
        assertEquals(
            "Date;Workout Name;Exercise Name;Set Order;Weight;Weight Unit;Reps;RPE;Distance;Distance Unit;" +
                "Seconds;Notes;Workout Notes;Workout Duration\n",
            StrongCsv.write(emptyList(), zone),
        )
        assertEquals(
            "Date,Workout Name,Duration,Exercise Name,Set Order,Weight,Reps,Distance,Seconds,Notes,Workout Notes,RPE\n",
            StrongCsv.write(emptyList(), zone, StrongLayout.COMMA),
        )
    }

    @Test fun usesHevyTitleWhenAliased() {
        assertEquals("Squat (Barbell)", exportName("sq", "Barbell Squat", mapOf("sq" to "Squat (Barbell)")))
    }

    @Test fun usesOwnNameWhenNotAliased() {
        assertEquals("Barbell Squat", exportName("sq", "Barbell Squat", mapOf("other" to "Squat (Barbell)")))
    }

    // The fallback layout.

    @Test fun commaLayoutRows() {
        val sets = listOf(set(20.0, 12, type = SetType.WARMUP), set(47.5, 8), set(reps = 10), set(seconds = 75))
        val expected = """
            Date,Workout Name,Duration,Exercise Name,Set Order,Weight,Reps,Distance,Seconds,Notes,Workout Notes,RPE
            2026-11-09 07:05:09,Legs,1h 2m,Squat,1,20,12,,,Belt on,Tired,
            2026-11-09 07:05:09,Legs,1h 2m,Squat,2,47.5,8,,,Belt on,Tired,
            2026-11-09 07:05:09,Legs,1h 2m,Squat,3,0,10,,,Belt on,Tired,
            2026-11-09 07:05:09,Legs,1h 2m,Squat,4,0,0,,75,Belt on,Tired,

        """.trimIndent()
        val workout = workout(ExportExercise("Squat", "Belt on", sets), lengthMs = 62 * minute + 30_000, notes = "Tired")
        assertEquals(expected, StrongCsv.write(listOf(workout), zone, StrongLayout.COMMA))
    }

    @Test fun commaLayoutDurations() {
        assertEquals("0m", duration(-1, StrongLayout.COMMA))
        assertEquals("44m", duration(44 * minute, StrongLayout.COMMA))
        assertEquals("1h 0m", duration(60 * minute, StrongLayout.COMMA))
        assertEquals("1h 5m", duration(65 * minute, StrongLayout.COMMA))
    }

    @Test fun commaLayoutQuotesOnlyWhereNeeded() {
        val awkward = workout(
            ExportExercise("Squat; low", "Slow,\nthen fast", listOf(set(60.0, 5))),
            name = "Legs, heavy",
            notes = "He said \"go\"",
        )
        val text = StrongCsv.write(listOf(awkward), zone, StrongLayout.COMMA)
        assertEquals(
            "2026-11-09 07:05:09,\"Legs, heavy\",44m,Squat; low,1,60,5,,,\"Slow, then fast\",\"He said \"\"go\"\"\",\n",
            text.substringAfter("\n"),
        )
        val table = readCsv(text)
        assertEquals("Legs, heavy", table.rows.single()[table.column("Workout Name")])
        assertEquals("He said \"go\"", table.rows.single()[table.column("Workout Notes")])
    }
}
