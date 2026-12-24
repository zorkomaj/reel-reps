package com.example.reel_reps.core.library

import com.example.reel_reps.core.logging.SetKind
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Checks the files the app really ships. */
class LibraryAssetTest {
    private val libraryText by lazy { File("../app/src/main/assets/exercises.json").readText() }
    private val library by lazy { LibraryJson.decodeLibrary(libraryText) }
    private val aliases by lazy {
        LibraryJson.decodeAliases(File("../app/src/main/assets/hevy_aliases.json").readText())
    }

    /** Checklist machine -> the part of a machine or cable exercise's name that identifies it. */
    private val checklist = mapOf(
        "assisted pull-up" to "Assisted Pull-Up (Machine)",
        "chest press" to "Leverage Chest Press",
        "incline chest press" to "Leverage Incline Chest Press",
        "pec deck" to "Butterfly",
        "rear-delt fly" to "Reverse Machine Flyes",
        "shoulder press" to "Machine Shoulder (Military) Press",
        "lateral raise" to "Lateral Raise (Machine)",
        "lat pulldown" to "Lat Pulldown (Cable)",
        "seated row" to "Seated Row (Machine)",
        "low row" to "Low Row (Machine)",
        "high row" to "Leverage High Row",
        "assisted dip" to "Assisted Dip (Machine)",
        "biceps curl" to "Machine Bicep Curl",
        "preacher curl" to "Machine Preacher Curls",
        "triceps extension" to "Machine Triceps Extension",
        "leg press" to "Horizontal Leg Press (Machine)",
        "hack squat" to "Hack Squat",
        "leg extension" to "Leg Extensions",
        "lying leg curl" to "Lying Leg Curls",
        "seated leg curl" to "Seated Leg Curl",
        "standing leg curl" to "Standing Leg Curl",
        "hip adduction" to "Thigh Adductor",
        "hip abduction" to "Thigh Abductor",
        "glute kickback" to "Glute Kickback (Machine)",
        "hip thrust" to "Hip Thrust (Machine)",
        "standing calf raise" to "Standing Calf Raises",
        "seated calf raise" to "Seated Calf Raise",
        "ab crunch" to "Ab Crunch Machine",
        "torso rotation" to "Torso Rotation (Machine)",
        "back extension" to "Back Extension (Machine)",
        "Smith machine squat" to "Smith Machine Squat",
        "Smith machine bench" to "Smith Machine Bench Press",
        "cable crossover" to "Cable Crossover",
        // The source's name for a one-arm cable raise out to the side.
        "cable lateral raise" to "Standing Low-Pulley Deltoid Raise",
        "face pull" to "Face Pull",
        "rope triceps pushdown" to "Triceps Pushdown - Rope Attachment",
        "bar triceps pushdown" to "Triceps Pushdown - V-Bar Attachment",
        "straight-arm pulldown" to "Straight-Arm Pulldown",
    )

    private val hevyTitles = listOf(
        "Bench Press (Dumbbell)",
        "Lat Pulldown (Cable)",
        "Incline Bench Press (Dumbbell)",
        "Seated Cable Row - V Grip (Cable)",
        "Seated Cable Row - Bar Grip",
        "Leg Extension (Machine)",
        "Leg Press Horizontal (Machine)",
        "Straight Arm Lat Pulldown (Cable)",
        "Bicep Curl (Dumbbell)",
        "Single Arm Lateral Raise (Cable)",
        "Preacher Curl (Machine)",
        "Chest Fly (Machine)",
        "Lying Leg Curl (Machine)",
        "Triceps Rope Pushdown",
        "Iso-Lateral Chest Press (Machine)",
        "Pull Up (Assisted)",
        "Seated Shoulder Press (Machine)",
        "Triceps Pushdown",
        "Butterfly (Pec Deck)",
        "Crunch (Machine)",
        "Chest Press (Machine)",
        "Hip Adduction (Machine)",
        "Hip Abduction (Machine)",
        "Face Pull",
        "Front Raise (Dumbbell)",
        "Bicep Curl (Machine)",
        "Lateral Raise (Dumbbell)",
        "Preacher Curl (Barbell)",
        "Chest Supported T Bar Row",
        "Standing Leg Curls",
        "Iso-Lateral Row (Machine)",
        "Iso-Lateral Low Row",
        "Overhead Triceps Extension (Cable)",
    )

    @Test fun atLeast600Exercises() { assertTrue("${library.size} exercises", library.size >= 600) }

    @Test fun idsAreUnique() { assertEquals(emptySet<String>(), repeated(library.map { it.id })) }

    @Test fun noExerciseHasImages() { assertFalse(libraryText.contains("\"images\"")) }

    @Test fun everyChecklistMachineIsPresent() {
        val gymStations = library.filter { it.equipment == "machine" || it.equipment == "cable" }
        val missing = checklist.filterValues { part -> gymStations.none { it.name.contains(part, ignoreCase = true) } }
        assertEquals(emptyMap<String, String>(), missing)
    }

    @Test fun all33HevyTitlesResolveToAnExistingId() {
        assertEquals(33, hevyTitles.toSet().size)
        val ids = library.map { it.id }.toSet()
        assertEquals(emptyList<String>(), hevyTitles.filter { aliases[it] !in ids })
    }

    @Test fun aliasesAreOneToOne() { assertEquals(emptySet<String>(), repeated(aliases.values)) }

    @Test fun pullUpAssistedIsAssisted() {
        assertEquals(SetKind.ASSISTED, library.single { it.id == aliases["Pull Up (Assisted)"] }.kind)
    }

    private fun repeated(ids: Collection<String>) = ids.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
}
