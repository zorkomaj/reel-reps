package com.example.reel_reps.steps

import java.time.LocalDate

enum class StepAccess { GRANTED, NOT_ASKED_OR_DENIED, UNAVAILABLE }

/** Where the day's steps come from. */
interface StepSource {
    suspend fun access(): StepAccess

    /** Steps by epoch day, both days included; days without data are absent. Empty without access. */
    suspend fun stepsPerDay(from: LocalDate, to: LocalDate): Map<Long, Int>
}

/** For tests and demos, which must not read the phone's steps. */
object NoSteps : StepSource {
    override suspend fun access() = StepAccess.UNAVAILABLE
    override suspend fun stepsPerDay(from: LocalDate, to: LocalDate): Map<Long, Int> = emptyMap()
}

/** Always the same [days], by epoch day. */
class FixedSteps(private val days: Map<Long, Int>) : StepSource {
    override suspend fun access() = StepAccess.GRANTED
    override suspend fun stepsPerDay(from: LocalDate, to: LocalDate): Map<Long, Int> =
        days.filterKeys { it in from.toEpochDay()..to.toEpochDay() }
}
