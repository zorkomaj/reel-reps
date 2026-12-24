package com.example.reel_reps.core.library

import com.example.reel_reps.core.logging.SetKind
import org.junit.Assert.assertEquals
import org.junit.Test

class KindRulesTest {
    private fun check(kind: SetKind, name: String, equipment: String?) =
        assertEquals(name, kind, KindRules.kindFor(name, equipment))

    @Test fun assisted() { check(SetKind.ASSISTED, "Band Assisted Pull-Up", "other") }
    @Test fun assistedWinsOverBodyOnly() { check(SetKind.ASSISTED, "Assisted Dip", "body only") }
    @Test fun plankIsTimed() { check(SetKind.TIMED, "Plank", "body only") }
    @Test fun deadHangIsTimed() { check(SetKind.TIMED, "Dead Hang", "body only") }
    @Test fun bodyOnlyIsBodyweight() { check(SetKind.BODYWEIGHT_REPS, "Pushups", "body only") }
    @Test fun hangingLegRaiseIsCountedInReps() { check(SetKind.BODYWEIGHT_REPS, "Hanging Leg Raise", "body only") }
    @Test fun machineIsWeighted() { check(SetKind.WEIGHT_REPS, "Leg Extensions", "machine") }
    @Test fun hangCleanIsWeighted() { check(SetKind.WEIGHT_REPS, "Hang Clean", "barbell") }
    @Test fun missingEquipmentIsWeighted() { check(SetKind.WEIGHT_REPS, "Log Lift", null) }
    @Test fun caseIsIgnored() {
        check(SetKind.ASSISTED, "ASSISTED PULL-UP", "machine")
        check(SetKind.TIMED, "WALL SIT", "Body Only")
        check(SetKind.TIMED, "l-SIT", "Body Only")
        check(SetKind.BODYWEIGHT_REPS, "PUSHUPS", "BODY ONLY")
    }
}
