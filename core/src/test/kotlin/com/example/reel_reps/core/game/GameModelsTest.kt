package com.example.reel_reps.core.game

import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.library.waterName
import com.example.reel_reps.core.logging.Outcome
import com.example.reel_reps.core.logging.Xp
import org.junit.Assert.assertEquals
import org.junit.Test

class GameModelsTest {
    @Test
    fun everyMuscleGroupHasItsWater() {
        for (group in MuscleGroup.entries) assertEquals(group.waterName, Water.of(group).title)
        assertEquals(7, Water.home.size)
    }

    @Test
    fun aSetEarnsTheXpItIsShownWith() = assertEquals(Outcome.entries.map(Xp::forOutcome), GameConfig.Default.setXp)
}
