package com.example.reel_reps.core.backup

import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.core.logging.SetType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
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

    private val deepArray = "[".repeat(DEPTH) + "]".repeat(DEPTH)

    private fun refusal(text: String): BackupFormatException =
        assertThrows(text.take(60), BackupFormatException::class.java) { BackupJson.decode(text) }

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
            listOf(whole.dropLast(1), whole.take(whole.length / 2), "$whole x") +
            listOf(deepArray, """{"format": 1, "fromLater": $deepArray}""")
        texts.forEach { text -> assertTrue(text.take(60), refusal(text).message.orEmpty().isNotBlank()) }
    }

    // Beyond the plan's list.

    /** Nested too deeply to read, whether that shows while parsing or while decoding a known field. */
    @Test fun tooDeeplyNestedTextIsRefusedWithTheCause() {
        val deepObject = "{\"a\":".repeat(DEPTH) + "1" + "}".repeat(DEPTH)
        listOf("workouts", "meta", "createdAtMs", "fromLater").forEach { field ->
            assertNotNull(field, refusal("""{"format": 1, "$field": $deepArray}""").cause)
        }
        listOf("workouts", "meta", "createdAtMs").forEach { field ->
            assertNotNull(field, refusal("""{"format": 1, "$field": $deepObject}""").cause)
        }
    }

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

    /** A file from before a field existed lacks that field, so inside the lists all but the identity fields may be missing. */
    @Test fun missingFieldsTakeTheirDefaults() {
        val text = """
            {"format": 1, "createdAtMs": 0, "meta": {},
             "exercises": [{"id": "custom_1", "group": "CORE"}],
             "exerciseSettings": [{"exerciseId": "a"}],
             "routines": [{"id": 7, "exercises": [{"exerciseId": "a"}]}, {"id": 8}],
             "workouts": [{}, {"exercises": [{"exerciseId": "a", "sets": [{}]}, {"exerciseId": "b"}]}],
             "measurements": [{"atMs": 5, "metric": "neck_cm"}]}
        """.trimIndent()
        val emptySet = BackupSet(SetType.NORMAL, weightKg = null, reps = null, durationSec = null, doneAtMs = null)
        val emptyWorkout = BackupWorkout(
            title = "",
            startedAtMs = 0,
            endedAtMs = null,
            note = "",
            status = BackupWorkoutStatus.IN_PROGRESS,
            routineId = null,
            source = BackupWorkoutSource.APP,
            importKey = null,
            exercises = emptyList(),
        )
        val expected = Backup(
            format = 1,
            createdAtMs = 0,
            exercises = listOf(
                BackupExercise(
                    id = "custom_1",
                    name = "",
                    group = MuscleGroup.CORE,
                    equipment = null,
                    kind = SetKind.WEIGHT_REPS,
                    instructions = emptyList(),
                ),
            ),
            exerciseSettings = listOf(BackupExerciseSettings("a", settingsNote = "", restSec = 180, archived = false)),
            routines = listOf(
                BackupRoutine(id = 7, name = "", exercises = listOf(BackupRoutineExercise("a", targetSets = 3))),
                BackupRoutine(id = 8, name = "", exercises = emptyList()),
            ),
            workouts = listOf(
                emptyWorkout,
                emptyWorkout.copy(
                    exercises = listOf(
                        BackupWorkoutExercise("a", note = "", sets = listOf(emptySet)),
                        BackupWorkoutExercise("b", note = "", sets = emptyList()),
                    ),
                ),
            ),
            measurements = listOf(BackupMeasurement(atMs = 5, metric = "neck_cm", value = 0.0)),
            meta = emptyMap(),
        )
        assertEquals(expected, BackupJson.decode(text))
    }

    /** An app that wrote a file wrote all of these, so a file without one is not whole. */
    @Test fun aFileWithoutOneOfItsListsIsRefusedByName() {
        val keys = listOf("createdAtMs", "exercises", "exerciseSettings", "routines", "workouts", "measurements", "meta")
        val whole = Json.parseToJsonElement(BackupJson.encode(Backup())).jsonObject
        assertEquals(keys.toSet() + "format", whole.keys)
        for (key in keys) {
            val message = refusal(JsonObject(whole - key).toString()).message.orEmpty()
            assertTrue("$key: $message", message.endsWith("it lacks $key."))
        }
        val message = refusal("""{"format": 1}""").message.orEmpty()
        assertTrue(message, keys.all { it in message })
    }

    /**
     * The exact text, with every class, field and enum constant a file can hold. If this fails after
     * a rename, files already on disk would lose that value: keep the old name in the file.
     */
    @Test fun theWrittenTextNeverChanges() {
        val text = """
            {
                "format": 1,
                "createdAtMs": 5,
                "exercises": [
                    {
                        "id": "custom_1",
                        "name": "Move 1",
                        "group": "LEGS",
                        "equipment": "rope",
                        "kind": "WEIGHT_REPS",
                        "instructions": [
                            "Hold on.",
                            "Pull."
                        ]
                    },
                    {
                        "id": "custom_2",
                        "name": "Move 2",
                        "group": "BACK",
                        "equipment": null,
                        "kind": "BODYWEIGHT_REPS",
                        "instructions": []
                    },
                    {
                        "id": "custom_3",
                        "name": "Move 3",
                        "group": "CHEST",
                        "equipment": null,
                        "kind": "TIMED",
                        "instructions": []
                    },
                    {
                        "id": "custom_4",
                        "name": "Move 4",
                        "group": "SHOULDERS",
                        "equipment": null,
                        "kind": "ASSISTED",
                        "instructions": []
                    },
                    {
                        "id": "custom_5",
                        "name": "Move 5",
                        "group": "ARMS",
                        "equipment": null,
                        "kind": "WEIGHT_REPS",
                        "instructions": []
                    },
                    {
                        "id": "custom_6",
                        "name": "Move 6",
                        "group": "CORE",
                        "equipment": null,
                        "kind": "TIMED",
                        "instructions": []
                    }
                ],
                "exerciseSettings": [
                    {
                        "exerciseId": "bundled",
                        "settingsNote": "Seat 3",
                        "restSec": 90,
                        "archived": true
                    }
                ],
                "routines": [
                    {
                        "id": 7,
                        "name": "Push",
                        "exercises": [
                            {
                                "exerciseId": "bundled",
                                "targetSets": 4
                            }
                        ]
                    }
                ],
                "workouts": [
                    {
                        "title": "Morning",
                        "startedAtMs": 1000,
                        "endedAtMs": 2000,
                        "note": "Good",
                        "status": "FINISHED",
                        "routineId": 7,
                        "source": "HEVY",
                        "importKey": "key-1",
                        "exercises": [
                            {
                                "exerciseId": "bundled",
                                "note": "Slow",
                                "sets": [
                                    {
                                        "type": "WARMUP",
                                        "weightKg": 20.0,
                                        "reps": 12,
                                        "durationSec": null,
                                        "doneAtMs": 1100
                                    },
                                    {
                                        "type": "NORMAL",
                                        "weightKg": 47.5,
                                        "reps": 8,
                                        "durationSec": null,
                                        "doneAtMs": 1200
                                    }
                                ]
                            }
                        ]
                    },
                    {
                        "title": "Now",
                        "startedAtMs": 3000,
                        "endedAtMs": null,
                        "note": "",
                        "status": "IN_PROGRESS",
                        "routineId": null,
                        "source": "APP",
                        "importKey": null,
                        "exercises": [
                            {
                                "exerciseId": "custom_3",
                                "note": "",
                                "sets": [
                                    {
                                        "type": "NORMAL",
                                        "weightKg": null,
                                        "reps": null,
                                        "durationSec": 60,
                                        "doneAtMs": null
                                    }
                                ]
                            }
                        ]
                    }
                ],
                "measurements": [
                    {
                        "atMs": 500,
                        "metric": "neck_cm",
                        "value": 33.25
                    }
                ],
                "meta": {
                    "library_version": "12-ab"
                }
            }
        """.trimIndent()
        val backup = Backup(
            createdAtMs = 5,
            exercises = listOf(
                BackupExercise("custom_1", "Move 1", MuscleGroup.LEGS, "rope", SetKind.WEIGHT_REPS, listOf("Hold on.", "Pull.")),
                BackupExercise("custom_2", "Move 2", MuscleGroup.BACK, null, SetKind.BODYWEIGHT_REPS, emptyList()),
                BackupExercise("custom_3", "Move 3", MuscleGroup.CHEST, null, SetKind.TIMED, emptyList()),
                BackupExercise("custom_4", "Move 4", MuscleGroup.SHOULDERS, null, SetKind.ASSISTED, emptyList()),
                BackupExercise("custom_5", "Move 5", MuscleGroup.ARMS, null, SetKind.WEIGHT_REPS, emptyList()),
                BackupExercise("custom_6", "Move 6", MuscleGroup.CORE, null, SetKind.TIMED, emptyList()),
            ),
            exerciseSettings = listOf(BackupExerciseSettings("bundled", "Seat 3", restSec = 90, archived = true)),
            routines = listOf(BackupRoutine(7, "Push", listOf(BackupRoutineExercise("bundled", targetSets = 4)))),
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
                            exerciseId = "bundled",
                            note = "Slow",
                            sets = listOf(
                                BackupSet(SetType.WARMUP, weightKg = 20.0, reps = 12, doneAtMs = 1_100),
                                BackupSet(SetType.NORMAL, weightKg = 47.5, reps = 8, doneAtMs = 1_200),
                            ),
                        ),
                    ),
                ),
                BackupWorkout(
                    title = "Now",
                    startedAtMs = 3_000,
                    exercises = listOf(BackupWorkoutExercise("custom_3", sets = listOf(BackupSet(durationSec = 60)))),
                ),
            ),
            measurements = listOf(BackupMeasurement(atMs = 500, metric = "neck_cm", value = 33.25)),
            meta = mapOf("library_version" to "12-ab"),
        )
        assertEquals(text, BackupJson.encode(backup))
        assertEquals(backup, BackupJson.decode(text))
    }

    /** A new constant has to be added to the pinned text above. */
    @Test fun thePinnedTextHoldsEveryEnumConstant() {
        assertEquals(listOf("LEGS", "BACK", "CHEST", "SHOULDERS", "ARMS", "CORE"), MuscleGroup.entries.map { it.name })
        assertEquals(listOf("WEIGHT_REPS", "BODYWEIGHT_REPS", "TIMED", "ASSISTED"), SetKind.entries.map { it.name })
        assertEquals(listOf("NORMAL", "WARMUP"), SetType.entries.map { it.name })
        assertEquals(listOf("IN_PROGRESS", "FINISHED"), BackupWorkoutStatus.entries.map { it.name })
        assertEquals(listOf("APP", "HEVY"), BackupWorkoutSource.entries.map { it.name })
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

    private companion object {
        const val DEPTH = 100_000
    }
}
