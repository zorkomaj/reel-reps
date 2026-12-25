package com.example.reel_reps.ui.workout

import com.example.reel_reps.core.rest.RestState
import org.junit.Assert.assertEquals
import org.junit.Test

class PierSceneTest {
    /** 90 seconds from 0. */
    private val rest = RestState(endsAtMs = 90_000, totalSec = 90, workoutExerciseId = 1, setId = 1)

    @Test
    fun aFishShowsOnlyInTheLastMomentOfTheRest() {
        val times = listOf(0L, 450L, 88_899L, 88_900L, 89_999L, 90_000L)
        val before = listOf(Tackle.Flying(0.0), Tackle.Bobbing, Tackle.Bobbing)
        assertEquals(
            before + listOf(Tackle.Biting, Tackle.Biting, Tackle.Settled),
            times.map { tackleDuring(rest, it, hooked = true) },
        )
        assertEquals(before + List(3) { Tackle.Settled }, times.map { tackleDuring(rest, it, hooked = false) })
        assertEquals(Tackle.Hanging, tackleDuring(null, 0, hooked = true))
    }
}
