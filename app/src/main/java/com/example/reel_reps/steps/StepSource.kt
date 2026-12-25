package com.example.reel_reps.steps

import java.time.LocalDate

enum class StepAccess { GRANTED, NOT_ASKED_OR_DENIED, UNAVAILABLE }

/** What one look at the steps found. */
sealed interface StepLook {
    /** The phone has no Health Connect. */
    data object Unavailable : StepLook

    /** Health Connect is there, but too old or not complete. */
    data object NeedsUpdate : StepLook
    data object NoAccess : StepLook

    /** Health Connect answered with an error. */
    data object Failed : StepLook

    /** Steps by epoch day; days without data are absent. */
    data class Days(val steps: Map<Long, Int>) : StepLook
}

/** Where the day's steps come from. */
interface StepSource {
    suspend fun access(): StepAccess

    /** Steps by epoch day, both days included; days without data are absent. Empty without access. */
    suspend fun stepsPerDay(from: LocalDate, to: LocalDate): Map<Long, Int>

    /** Like [stepsPerDay], but says why there are none. */
    suspend fun look(from: LocalDate, to: LocalDate): StepLook = when (access()) {
        StepAccess.UNAVAILABLE -> StepLook.Unavailable
        StepAccess.NOT_ASKED_OR_DENIED -> StepLook.NoAccess
        StepAccess.GRANTED -> StepLook.Days(stepsPerDay(from, to))
    }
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
