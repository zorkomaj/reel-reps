package com.example.reel_reps.core.backup

import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.core.logging.SetType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every field of the full backup differs from its default, so a field that is lost shows. */
class BackupModelTest {
    private val full = Backup(
        createdAtMs = 1_700_000_000_000,
        exercises = listOf(
            BackupExercise(
                id = "custom_1",
                name = "Dock \"Pull\"\nčšž",
                group = MuscleGroup.BACK,
                equipment = "rope",
                kind = SetKind.ASSISTED,
                instructions = listOf("Hold on.", "Pull."),
            ),
        ),
        exerciseSettings = listOf(
            BackupExerciseSettings("custom_1", settingsNote = "Pin 4", restSec = 0, archived = true),
            BackupExerciseSettings("Bundled_Press", settingsNote = "Seat 3", restSec = 90, archived = true),
        ),
        routines = listOf(
            BackupRoutine(
                id = 7,
                name = "Push",
                exercises = listOf(
                    BackupRoutineExercise("Bundled_Press", targetSets = 4),
                    BackupRoutineExercise("custom_1", targetSets = 2),
                ),
            ),
        ),
        workouts = listOf(
            BackupWorkout(
                title = "Morning",
                startedAtMs = 1_000,
                endedAtMs = 2_000,
                note = "Good",
                status = BackupWorkoutStatus.FINISHED,
                routineId = 7,
                source = BackupWorkoutSource.HEVY,
                importKey = "key-1",
                exercises = listOf(
                    BackupWorkoutExercise(
                        exerciseId = "Bundled_Press",
                        note = "Slow",
                        sets = listOf(
                            BackupSet(SetType.WARMUP, weightKg = 20.0, reps = 12, doneAtMs = 1_100),
                            BackupSet(SetType.NORMAL, weightKg = 47.5, reps = 8, doneAtMs = 1_200),
                        ),
                    ),
                    BackupWorkoutExercise("custom_1", sets = listOf(BackupSet(durationSec = 60, doneAtMs = 1_300))),
                ),
            ),
            BackupWorkout(
                title = "Now",
                startedAtMs = 3_000,
                status = BackupWorkoutStatus.IN_PROGRESS,
                exercises = listOf(BackupWorkoutExercise("custom_1", sets = listOf(BackupSet(weightKg = 5.0, reps = 6)))),
            ),
        ),
        measurements = listOf(BackupMeasurement(atMs = 500, metric = "neck_cm", value = 33.25)),
        meta = mapOf("library_version" to "12-ab"),
    )

    private fun refusal(text: String): BackupFormatException =
        assertThrows(text, BackupFormatException::class.java) { BackupJson.decode(text) }

    private fun decodedSetWeight(kg: Double): Double? {
        val sets = listOf(BackupSet(weightKg = kg))
        val workout = BackupWorkout(exercises = listOf(BackupWorkoutExercise("a", sets = sets)))
        val decoded = BackupJson.decode(BackupJson.encode(Backup(workouts = listOf(workout))))
        return decoded.workouts.single().exercises.single().sets.single().weightKg
    }

    @Test fun roundTripIsIdentical() {
        assertEquals(full, BackupJson.decode(BackupJson.encode(full)))
        assertEquals(Backup(), BackupJson.decode(BackupJson.encode(Backup())))
    }

    @Test fun unknownFieldsAreIgnored() {
        // An unknown field at the start of every object, however deep.
        val text = BackupJson.encode(full).replace("{\n", "{\n\"fromLater\": {\"a\": [1, null]},\n")
        // The meta map keeps every key, so it is the one place where nothing can be unknown.
        val withoutMeta = text.substringBeforeLast("\"meta\"") + "\"meta\": {\"library_version\": \"12-ab\"}}"
        assertEquals(full, BackupJson.decode(withoutMeta))
    }

    @Test fun newerFormatIsRefused() {
        val message = refusal("""{"format": 2, "createdAtMs": 5}""").message.orEmpty()
        assertTrue(message, "format 2" in message && "format 1" in message)
    }

    @Test fun garbageIsRefused() {
        val whole = BackupJson.encode(full)
        val texts = listOf("garbage", "", "  ", "null", "[]", "[{\"format\": 1}]", "12", "\"text\"", "{", "}{") +
            listOf(whole.dropLast(1), whole.take(whole.length / 2), "$whole x")
        texts.forEach { text -> assertTrue(text, refusal(text).message.orEmpty().isNotBlank()) }
    }

    // Beyond the plan's list.

    @Test fun formatIsCheckedBeforeTheRest() {
        val message = refusal("""{"workouts": "moved elsewhere", "format": 9}""").message.orEmpty()
        assertTrue(message, "format 9" in message)
    }

    @Test fun missingOrUnusableFormatIsRefused() {
        listOf("{}", """{"createdAtMs": 5}""", """{"format": null}""", """{"format": "1"}""")
            .plus(listOf("""{"format": 1.5}""", """{"format": {}}""", """{"format": 0}""", """{"format": -1}"""))
            .forEach { text ->
                val message = refusal(text).message.orEmpty()
                assertTrue("$text: $message", "no usable format number" in message)
            }
    }

    @Test fun fieldsOfTheWrongShapeAreRefusedWithTheCause() {
        listOf(
            """{"format": 1, "workouts": 3}""",
            """{"format": 1, "workouts": null}""",
            """{"format": 1, "createdAtMs": "soon"}""",
            """{"format": 1, "routines": [{"name": "No id"}]}""",
            """{"format": 1, "workouts": [{"status": "PAUSED"}]}""",
            """{"format": 1, "measurements": [{"atMs": 1, "metric": "neck_cm", "value": 1e999}]}""",
        ).forEach { assertNotNull(it, refusal(it).cause) }
        assertNotNull(refusal("garbage {").cause)
    }

    /** A file from before a field existed lacks that field, so all but the identity fields may be missing. */
    @Test fun missingFieldsTakeTheirDefaults() {
        val text = """
            {"format": 1,
             "exercises": [{"id": "custom_1", "group": "CORE"}],
             "exerciseSettings": [{"exerciseId": "a"}],
             "routines": [{"id": 7, "exercises": [{"exerciseId": "a"}]}],
             "workouts": [{}, {"exercises": [{"exerciseId": "a", "sets": [{}]}]}],
             "measurements": [{"atMs": 5, "metric": "neck_cm"}]}
        """.trimIndent()
        val expected = Backup(
            exercises = listOf(BackupExercise(id = "custom_1", group = MuscleGroup.CORE)),
            exerciseSettings = listOf(BackupExerciseSettings("a", settingsNote = "", restSec = 180, archived = false)),
            routines = listOf(BackupRoutine(id = 7, exercises = listOf(BackupRoutineExercise("a")))),
            workouts = listOf(
                BackupWorkout(),
                BackupWorkout(exercises = listOf(BackupWorkoutExercise("a", sets = listOf(BackupSet())))),
            ),
            measurements = listOf(BackupMeasurement(atMs = 5, metric = "neck_cm")),
        )
        assertEquals(expected, BackupJson.decode(text))
    }

    /** The exact text, because files in this shape have to stay readable forever. */
    @Test fun everyFieldIsWrittenReadably() {
        val backup = Backup(
            createdAtMs = 5,
            routines = listOf(BackupRoutine(id = 7)),
            workouts = listOf(
                BackupWorkout(exercises = listOf(BackupWorkoutExercise("a", sets = listOf(BackupSet(weightKg = 47.5))))),
            ),
        )
        val expected = """
            {
                "format": 1,
                "createdAtMs": 5,
                "exercises": [],
                "exerciseSettings": [],
                "routines": [
                    {
                        "id": 7,
                        "name": "",
                        "exercises": []
                    }
                ],
                "workouts": [
                    {
                        "title": "",
                        "startedAtMs": 0,
                        "endedAtMs": null,
                        "note": "",
                        "status": "IN_PROGRESS",
                        "routineId": null,
                        "source": "APP",
                        "importKey": null,
                        "exercises": [
                            {
                                "exerciseId": "a",
                                "note": "",
                                "sets": [
                                    {
                                        "type": "NORMAL",
                                        "weightKg": 47.5,
                                        "reps": null,
                                        "durationSec": null,
                                        "doneAtMs": null
                                    }
                                ]
                            }
                        ]
                    }
                ],
                "measurements": [],
                "meta": {}
            }
        """.trimIndent()
        assertEquals(expected, BackupJson.encode(backup))
    }

    @Test fun doublesRoundTripExactly() {
        listOf(47.5, 0.1 + 0.2, 999.0, 0.0, 1.0 / 3).forEach { assertEquals(it, decodedSetWeight(it)) }
    }

    @Test fun valuesThatAreNotNumbersAreNotWritten() {
        listOf(Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY).forEach { value ->
            assertThrows(IllegalArgumentException::class.java) { decodedSetWeight(value) }
            val measured = Backup(measurements = listOf(BackupMeasurement(1, "neck_cm", value)))
            assertThrows(IllegalArgumentException::class.java) { BackupJson.encode(measured) }
        }
    }
}
