package com.example.reel_reps.ui.workout

import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.core.logging.SetPerf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TickRuleTest {
    @Test
    fun weightRepsNeedsBothValues() {
        accepted(SetPerf(SetKind.WEIGHT_REPS, 45.0, 10))
        accepted(SetPerf(SetKind.WEIGHT_REPS, 0.0, 1))
        refused(SetPerf(SetKind.WEIGHT_REPS))
        refused(SetPerf(SetKind.WEIGHT_REPS, weightKg = 45.0))
        refused(SetPerf(SetKind.WEIGHT_REPS, reps = 10))
        refused(SetPerf(SetKind.WEIGHT_REPS, 45.0, 0))
        refused(SetPerf(SetKind.WEIGHT_REPS, -1.0, 10))
        refused(SetPerf(SetKind.WEIGHT_REPS, 45.0, -1))
    }

    @Test
    fun bodyweightNeedsOnlyReps() {
        accepted(SetPerf(SetKind.BODYWEIGHT_REPS, reps = 1))
        accepted(SetPerf(SetKind.BODYWEIGHT_REPS, 10.0, 8))
        refused(SetPerf(SetKind.BODYWEIGHT_REPS))
        refused(SetPerf(SetKind.BODYWEIGHT_REPS, weightKg = 10.0))
        refused(SetPerf(SetKind.BODYWEIGHT_REPS, reps = 0))
        refused(SetPerf(SetKind.BODYWEIGHT_REPS, -5.0, 8))
    }

    @Test
    fun timedNeedsSeconds() {
        accepted(SetPerf(SetKind.TIMED, durationSec = 1))
        refused(SetPerf(SetKind.TIMED))
        refused(SetPerf(SetKind.TIMED, durationSec = 0))
        refused(SetPerf(SetKind.TIMED, durationSec = -30))
        refused(SetPerf(SetKind.TIMED, weightKg = 10.0, reps = 5))
        refused(SetPerf(SetKind.TIMED, weightKg = -10.0, durationSec = 30))
    }

    @Test
    fun assistedNeedsBothValues() {
        accepted(SetPerf(SetKind.ASSISTED, 0.0, 1))
        accepted(SetPerf(SetKind.ASSISTED, 20.0, 6))
        refused(SetPerf(SetKind.ASSISTED, reps = 6))
        refused(SetPerf(SetKind.ASSISTED, 20.0, 0))
        refused(SetPerf(SetKind.ASSISTED, -20.0, 6))
    }

    /** The red mark names exactly the values that keep a set from being ticked. */
    @Test
    fun namesTheFieldsThatAreLacking() {
        assertLacks(SetPerf(SetKind.WEIGHT_REPS), SetField.WEIGHT, SetField.REPS)
        assertLacks(SetPerf(SetKind.WEIGHT_REPS, 45.0, 0), SetField.REPS)
        assertLacks(SetPerf(SetKind.WEIGHT_REPS, -1.0, 10), SetField.WEIGHT)
        assertLacks(SetPerf(SetKind.WEIGHT_REPS, 45.0, 10))
        assertLacks(SetPerf(SetKind.ASSISTED, reps = 6), SetField.WEIGHT)
        assertLacks(SetPerf(SetKind.BODYWEIGHT_REPS), SetField.REPS)
        assertLacks(SetPerf(SetKind.BODYWEIGHT_REPS, -5.0, 8), SetField.WEIGHT)
        assertLacks(SetPerf(SetKind.TIMED), SetField.SECONDS)
        assertLacks(SetPerf(SetKind.TIMED, durationSec = 40))
    }

    @Test
    fun aLoggedSetKeepsTheValuesItNeeds() {
        val logged = SetPerf(SetKind.WEIGHT_REPS, 45.0, 10)
        assertTrue(logged.mayBecome(logged.copy(weightKg = 50.0)))
        assertFalse(logged.mayBecome(logged.copy(reps = 0)))
        assertFalse(logged.mayBecome(logged.copy(weightKg = null)))
    }

    /** An import can bring a set without values. They are entered one after the other. */
    @Test
    fun aLoggedSetWithoutValuesIsFilledInOneByOne() {
        val empty = SetPerf(SetKind.WEIGHT_REPS)
        val half = SetPerf(SetKind.WEIGHT_REPS, weightKg = 40.0)
        assertTrue(empty.mayBecome(half))
        assertTrue(half.mayBecome(half.copy(reps = 9)))
        assertFalse(half.mayBecome(empty))
    }

    private fun assertLacks(perf: SetPerf, vararg fields: SetField) {
        assertEquals("$perf", fields.toList(), SetField.entries.filter(perf::lacks))
        assertEquals("$perf", fields.isEmpty(), perf.canBeTicked())
    }

    private fun accepted(perf: SetPerf) = assertTrue("$perf", perf.canBeTicked())

    private fun refused(perf: SetPerf) = assertFalse("$perf", perf.canBeTicked())
}
