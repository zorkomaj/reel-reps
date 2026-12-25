package com.example.reel_reps.steps

import android.content.Context
import java.time.LocalDate

/** The steps that other apps have written to Health Connect. Creating it reads nothing. */
class HealthConnectSteps(private val context: Context) : StepSource {
    override suspend fun access(): StepAccess = StepAccess.UNAVAILABLE

    override suspend fun stepsPerDay(from: LocalDate, to: LocalDate): Map<Long, Int> = emptyMap()
}
