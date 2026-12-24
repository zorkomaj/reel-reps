package com.example.reel_reps.core.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MuscleMappingTest {
    @Test fun all17SourceMusclesMap() {
        val expected = mapOf(
            "chest" to MuscleGroup.CHEST,
            "lats" to MuscleGroup.BACK,
            "middle back" to MuscleGroup.BACK,
            "lower back" to MuscleGroup.BACK,
            "traps" to MuscleGroup.BACK,
            "quadriceps" to MuscleGroup.LEGS,
            "hamstrings" to MuscleGroup.LEGS,
            "glutes" to MuscleGroup.LEGS,
            "calves" to MuscleGroup.LEGS,
            "adductors" to MuscleGroup.LEGS,
            "abductors" to MuscleGroup.LEGS,
            "shoulders" to MuscleGroup.SHOULDERS,
            "neck" to MuscleGroup.SHOULDERS,
            "biceps" to MuscleGroup.ARMS,
            "triceps" to MuscleGroup.ARMS,
            "forearms" to MuscleGroup.ARMS,
            "abdominals" to MuscleGroup.CORE,
        )
        assertEquals(17, expected.size)
        assertEquals(expected, expected.mapValues { (muscle, _) -> MuscleMapping.groupFor(muscle) })
    }

    @Test fun unknownMuscleMapsToNull() { assertNull(MuscleMapping.groupFor("gills")) }
}
