package com.example.reel_reps.core.hevy

import com.example.reel_reps.core.logging.SetType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

/** All workouts here are invented. */
class HevyCsvTest {
    private val header =
        """"title","start_time","end_time","description","exercise_title","superset_id","exercise_notes",""" +
            """"set_index","set_type","weight_kg","reps","distance_km","duration_seconds","rpe""""

    private val twoWorkouts = """
        $header
        "Test Day B","9 Nov 2026, 07:05","9 Nov 2026, 08:00","second","Kettle Toss",,"",0,"normal",20,8,,,
        "Test Day A","2 Nov 2026, 18:00","2 Nov 2026, 19:10","first","Rope Climb",,"",0,"normal",,3,,,
        "Test Day A","2 Nov 2026, 18:00","2 Nov 2026, 19:10","first","Rope Climb",,"slow",1,"normal",,2,,,
        "Test Day A","2 Nov 2026, 18:00","2 Nov 2026, 19:10","first","Anchor Row",1,"",0,"normal",31.5,12,,,9.5
    """.trimIndent()

    private fun row(
        title: String = "Test Day",
        start: String = "9 Nov 2026, 07:05",
        end: String = "9 Nov 2026, 08:00",
        description: String = "",
        exercise: String = "Anchor Row",
        notes: String = "",
        index: String = "0",
        type: String = "normal",
        weight: String = "",
        reps: String = "",
        distance: String = "",
        duration: String = "",
        superset: String = "",
        rpe: String = "",
    ) = """"$title","$start","$end","$description","$exercise",$superset,"$notes",""" +
        """$index,"$type",$weight,$reps,$distance,$duration,$rpe"""

    private fun parse(text: String) = HevyCsv.parse(text, ZoneOffset.UTC)

    private fun parseRows(vararg rows: String) = parse((listOf(header) + rows).joinToString("\n"))

    private fun setOf(row: String): HevySet = parseRows(row).single().exercises.single().sets.single()

    private fun messageFor(text: String): String? =
        assertThrows(HevyCsvException::class.java) { parse(text) }.message

    private fun utc(year: Int, month: Int, day: Int, hour: Int, minute: Int) =
        LocalDateTime.of(year, month, day, hour, minute).toInstant(ZoneOffset.UTC).toEpochMilli()

    @Test fun parsesTwoWorkoutsOldestFirst() {
        val workouts = parse(twoWorkouts)
        assertEquals(listOf("Test Day A", "Test Day B"), workouts.map { it.title })
        assertEquals(listOf("first", "second"), workouts.map { it.description })
        assertEquals(listOf(utc(2026, 11, 2, 18, 0), utc(2026, 11, 9, 7, 5)), workouts.map { it.startMs })
        assertEquals(listOf(utc(2026, 11, 2, 19, 10), utc(2026, 11, 9, 8, 0)), workouts.map { it.endMs })
    }

    @Test fun groupsSetsIntoExercisesInOrder() {
        val expected = listOf(
            HevyExercise(
                "Rope Climb",
                "slow",
                listOf(
                    HevySet(SetType.NORMAL, null, 3, null, null),
                    HevySet(SetType.NORMAL, null, 2, null, null),
                ),
            ),
            HevyExercise(
                "Anchor Row",
                "",
                listOf(HevySet(SetType.NORMAL, 31.5, 12, null, null, hasRpe = true)),
                inSuperset = true,
            ),
        )
        assertEquals(expected, parse(twoWorkouts).first().exercises)
    }

    @Test fun aSetIndexThatDoesNotGoUpStartsTheExerciseAgain() {
        val exercises = parseRows(
            row(exercise = "Rope Climb", index = "0", reps = "1"),
            row(exercise = "Anchor Row", index = "0", reps = "10", notes = "first"),
            row(exercise = "Anchor Row", index = "2", reps = "11"),
            row(exercise = "Rope Climb", index = "1", reps = "2"),
            row(exercise = "Anchor Row", index = "0", reps = "12", notes = "again"),
            row(exercise = "Anchor Row", index = "1", reps = "13"),
            row(exercise = "Anchor Row", index = "1", reps = "14"),
        ).single().exercises
        assertEquals(
            listOf(
                Triple("Rope Climb", "", listOf(1, 2)),
                Triple("Anchor Row", "first", listOf(10, 11)),
                Triple("Anchor Row", "again", listOf(12, 13)),
                Triple("Anchor Row", "", listOf(14)),
            ),
            exercises.map { exercise -> Triple(exercise.title, exercise.notes, exercise.sets.map { it.reps }) },
        )
    }

    @Test fun aSetWithoutAnIndexStaysWithTheEntryBeforeIt() {
        val sets = parseRows(
            row(index = "", reps = "1"),
            row(index = "0", reps = "2"),
            row(index = "", reps = "3"),
            row(index = "1", reps = "4"),
        ).single().exercises.single().sets
        assertEquals(listOf(1, 2, 3, 4), sets.map { it.reps })
    }

    @Test fun whatTheAppCannotStoreIsMarked() {
        assertEquals("dropset", setOf(row(type = "dropset")).unknownType)
        assertEquals("failure", setOf(row(type = "failure")).unknownType)
        for (type in listOf("normal", "warmup", "WarmUp", "")) assertEquals(null, setOf(row(type = type)).unknownType)
        assertEquals(listOf(true, false), listOf("8.5", "").map { setOf(row(rpe = it)).hasRpe })
        assertEquals(
            listOf(true, false),
            listOf("0", "").map { parseRows(row(superset = it)).single().exercises.single().inSuperset },
        )
    }

    @Test fun theLocalStartIsTheSameInEveryZone() {
        val text = "$header\n" + row(start = "09 Sept 2026, 07:05")
        for (zone in listOf(ZoneOffset.UTC, ZoneId.of("Asia/Tokyo"))) {
            assertEquals(LocalDateTime.of(2026, 9, 9, 7, 5), HevyCsv.parse(text, zone).single().startLocal)
        }
    }

    @Test fun warmupType() {
        assertEquals(SetType.WARMUP, setOf(row(type = "warmup")).type)
        assertEquals(SetType.WARMUP, setOf(row(type = "WarmUp")).type)
    }

    @Test fun unknownSetTypeIsNormal() {
        for (type in listOf("failure", "dropset", "normal", "")) {
            assertEquals(type, SetType.NORMAL, setOf(row(type = type)).type)
        }
    }

    @Test fun emptyNumbersAreNull() {
        assertEquals(HevySet(SetType.NORMAL, null, null, null, null), setOf(row()))
    }

    @Test fun decimalWeight() {
        assertEquals(
            HevySet(SetType.NORMAL, 47.5, 6, 1.25, 90),
            setOf(row(weight = "47.5", reps = "6", distance = "1.25", duration = "90")),
        )
    }

    @Test fun dateUsesGivenZone() {
        val zone = ZoneId.of("Europe/Ljubljana")
        val text = "$header\n" + row(start = "18 Dec 2026, 18:22", end = "18 Jul 2027, 09:03")
        val workout = HevyCsv.parse(text, zone).single()
        assertEquals(LocalDateTime.of(2026, 12, 18, 18, 22).atZone(zone).toInstant().toEpochMilli(), workout.startMs)
        assertEquals(LocalDateTime.of(2027, 7, 18, 9, 3).atZone(zone).toInstant().toEpochMilli(), workout.endMs)
    }

    @Test fun emojiAndCommaInTitle() {
        assertEquals("Pull, then row 🎣", parseRows(row(title = "Pull, then row 🎣")).single().title)
    }

    @Test fun doubledQuoteInNotes() {
        val notes = parseRows(row(notes = """the ""wide"" grip""")).single().exercises.single().notes
        assertEquals("""the "wide" grip""", notes)
    }

    @Test fun lineBreakInsideQuotedDescription() {
        for (lineBreak in listOf("\n", "\r\n", "\r")) {
            val description = "one${lineBreak}two"
            assertEquals(description, parseRows(row(description = description)).single().description)
        }
    }

    @Test fun toleratesByteOrderMark() {
        assertEquals(parse(twoWorkouts), parse("\uFEFF$twoWorkouts"))
    }

    @Test fun columnsInDifferentOrder() {
        val text = """
            reps,weight_kg,set_type,set_index,exercise_notes,exercise_title,description,end_time,start_time,title,duration_seconds,distance_km
            5,60,warmup,0,careful,Anchor Row,easy,"9 Nov 2026, 08:00","9 Nov 2026, 07:05",Test Day,30,2
        """.trimIndent()
        val sets = listOf(HevySet(SetType.WARMUP, 60.0, 5, 2.0, 30))
        val expected = HevyWorkout(
            "Test Day",
            LocalDateTime.of(2026, 11, 9, 7, 5),
            utc(2026, 11, 9, 7, 5),
            utc(2026, 11, 9, 8, 0),
            "easy",
            listOf(HevyExercise("Anchor Row", "careful", sets)),
        )
        assertEquals(listOf(expected), parse(text))
    }

    @Test fun missingColumnThrows() {
        assertEquals("missing column: reps", messageFor(header.replace(""""reps",""", "")))
    }

    /** A file that is something else should be called that, whatever its rows look like. */
    @Test fun aMissingColumnIsFoundBeforeTheRowsAreRead() {
        assertEquals("missing column: title", messageFor("name,age\nx\n\"never closed"))
    }

    @Test fun badDateThrowsWithLineNumber() {
        assertEquals(
            """line 3: cannot read date "32 Foo 2026, 10:00"""",
            messageFor("$header\n${row()}\n${row(start = "32 Foo 2026, 10:00")}"),
        )
        assertEquals(
            """line 2: cannot read date "31 Feb 2026, 10:00"""",
            messageFor("$header\n${row(end = "31 Feb 2026, 10:00")}"),
        )
    }

    @Test fun septemberMayHaveThreeOrFourLetters() {
        assertEquals(utc(2026, 9, 9, 7, 5), parseRows(row(start = "9 Sep 2026, 07:05")).single().startMs)
        assertEquals(utc(2026, 9, 9, 7, 5), parseRows(row(start = "9 Sept 2026, 07:05")).single().startMs)
        for (bad in listOf("Octt", "Se", "Septe", "September")) {
            assertEquals(
                "line 2: cannot read date \"9 $bad 2026, 07:05\"",
                messageFor("$header\n${row(start = "9 $bad 2026, 07:05")}"),
            )
        }
    }

    @Test fun aWorkoutIsOneHoweverItsStartIsSpelled() {
        val workouts = parseRows(
            row(start = "9 Sep 2026, 07:05", exercise = "Rope Climb"),
            row(start = "09 Sept 2026, 07:05", exercise = "Anchor Row"),
        )
        assertEquals(listOf("Rope Climb", "Anchor Row"), workouts.single().exercises.map { it.title })
    }

    @Test fun headerOnlyGivesEmptyList() {
        assertEquals(emptyList<HevyWorkout>(), parse(header))
        assertEquals(emptyList<HevyWorkout>(), parse("$header\r\n"))
    }

    // Beyond the plan's list.

    @Test fun acceptsEveryLineEnding() {
        for (lineBreak in listOf("\r\n", "\r")) {
            val text = twoWorkouts.replace("\n", lineBreak)
            assertEquals(parse(twoWorkouts), parse(text))
            assertEquals(parse(twoWorkouts), parse(text + lineBreak))
        }
    }

    @Test fun lineNumberIsWhereTheRecordStarts() {
        for (lineBreak in listOf("\n", "\r\n", "\r")) {
            val text = listOf(header, row(description = "a${lineBreak}b"), "", row(description = "c${lineBreak}d", reps = "x"))
                .joinToString(lineBreak)
            assertEquals("""line 5: cannot read number "x"""", messageFor(text))
        }
    }

    @Test fun shortRecordThrowsAndExtraFieldsAreIgnored() {
        assertEquals("line 2: expected 14 fields but found 2", messageFor("$header\n\"Test Day\",\"\""))
        assertEquals("line 2: expected 14 fields but found 1", messageFor("$header\n\"\""))
        assertEquals(7, setOf(row(reps = "7") + ",extra,").reps)
    }

    @Test fun wholeNumbersMayHaveAZeroFraction() {
        val set = setOf(row(index = "0.0", reps = "12.0", duration = "45.00"))
        assertEquals(12, set.reps)
        assertEquals(45, set.durationSec)
    }

    @Test fun badNumbersThrow() {
        for (bad in listOf("12.5", "99999999999", "1e2", "ten", " 1")) {
            assertEquals("""line 2: cannot read number "$bad"""", messageFor("$header\n${row(reps = bad)}"))
        }
        for (bad in listOf("NaN", "5f", "1.2.3")) {
            assertEquals("""line 2: cannot read number "$bad"""", messageFor("$header\n${row(weight = bad)}"))
        }
    }

    @Test fun rowsOfOneWorkoutNeedNotBeAdjacent() {
        val workouts = parseRows(
            row(title = "One", exercise = "Rope Climb", index = "0", reps = "2", description = "kept"),
            row(title = "Two", exercise = "Rope Climb", reps = "9"),
            row(title = "One", exercise = "Anchor Row", reps = "5", description = "ignored", end = "9 Nov 2026, 09:00"),
            row(title = "One", exercise = "Rope Climb", index = "1", reps = "1", notes = "later note"),
        )
        assertEquals(listOf("One", "Two"), workouts.map { it.title })
        val one = workouts.first()
        assertEquals("kept", one.description)
        assertEquals(utc(2026, 11, 9, 8, 0), one.endMs)
        assertEquals(listOf("Rope Climb", "Anchor Row"), one.exercises.map { it.title })
        assertEquals("later note", one.exercises.first().notes)
        assertEquals(listOf(2, 1), one.exercises.first().sets.map { it.reps })
    }

    @Test fun sameTitleAtAnotherTimeIsAnotherWorkout() {
        assertEquals(2, parseRows(row(), row(start = "8 Nov 2026, 07:05")).size)
    }

    @Test fun brokenQuotesThrow() {
        assertEquals("line 2: quoted field is never closed", messageFor("$header\n\"Test Day,1\n2\n"))
        assertEquals("line 2: unexpected text after a quoted field", messageFor("$header\n\"Test\" Day,1"))
    }

    @Test fun quoteAtTheEndOfTheFileClosesTheField() {
        val text = "$header\n${row(reps = "4")}\"8\"\"\""
        assertEquals(4, parse(text).single().exercises.single().sets.single().reps)
    }

    @Test fun quotedEmptyAndBareEmptyAreTheSame() {
        assertEquals(setOf(row()), setOf(row(weight = "\"\"", reps = "\"\"")))
    }
}
