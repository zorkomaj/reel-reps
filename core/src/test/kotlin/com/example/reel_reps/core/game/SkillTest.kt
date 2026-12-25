package com.example.reel_reps.core.game

import org.junit.Assert.assertEquals
import org.junit.Test

class SkillTest {
    @Test
    fun aLevelBeginsExactlyAtItsXp() {
        assertEquals(1, Skill.level(0))
        for (level in 2..60) {
            val start = 60 * level * (level - 1)
            assertEquals(level - 1, Skill.level(start - 1))
            assertEquals(level, Skill.level(start))
        }
        assertEquals(5983, Skill.level(Int.MAX_VALUE))
    }

    @Test
    fun progressRunsFrom0ToTheNextLevel() {
        assertEquals(0f, Skill.progress(0), 0f)
        assertEquals(.5f, Skill.progress(60), 1e-6f)
        assertEquals(0f, Skill.progress(120), 0f)
        assertEquals(.25f, Skill.progress(180), 1e-6f)
    }
}
