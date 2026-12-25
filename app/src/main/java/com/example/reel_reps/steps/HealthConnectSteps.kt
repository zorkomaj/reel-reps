package com.example.reel_reps.steps

import android.content.Context
import android.util.Log
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Period
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The only permission the app asks Health Connect for. */
val STEPS_PERMISSION: String = HealthPermission.getReadPermission(StepsRecord::class)

/** One bucket of an answer. [steps] is null if it holds no data. */
internal data class StepBucket(val start: LocalDateTime, val steps: Long?)

/** The calls to Health Connect, each of which may throw. */
internal interface HealthConnectCalls {
    /** One of the `HealthConnectClient.SDK_` values. */
    fun sdkStatus(): Int
    suspend fun grantedPermissions(): Set<String>

    /** One bucket a day. [until] is not included. */
    suspend fun dailySteps(from: LocalDateTime, until: LocalDateTime): List<StepBucket>
}

/**
 * The steps that other apps have written to Health Connect. Creating it reads nothing. An error is
 * logged and never thrown.
 */
class HealthConnectSteps internal constructor(
    private val calls: HealthConnectCalls,
    private val onError: (Exception) -> Unit,
) : StepSource {
    constructor(context: Context) : this(
        ClientCalls(context.applicationContext),
        onError = { Log.e("ReelReps", "Could not read from Health Connect", it) },
    )

    override suspend fun access(): StepAccess = guarded(StepAccess.UNAVAILABLE) {
        when {
            calls.sdkStatus() != HealthConnectClient.SDK_AVAILABLE -> StepAccess.UNAVAILABLE
            STEPS_PERMISSION in calls.grantedPermissions() -> StepAccess.GRANTED
            else -> StepAccess.NOT_ASKED_OR_DENIED
        }
    }

    override suspend fun stepsPerDay(from: LocalDate, to: LocalDate): Map<Long, Int> =
        (look(from, to) as? StepLook.Days)?.steps.orEmpty()

    /** Access is looked at every time, because the owner can withdraw it at any time. */
    override suspend fun look(from: LocalDate, to: LocalDate): StepLook = guarded(StepLook.Failed) {
        when (calls.sdkStatus()) {
            HealthConnectClient.SDK_AVAILABLE ->
                if (STEPS_PERMISSION in calls.grantedPermissions()) {
                    val buckets = calls.dailySteps(from.atStartOfDay(), to.plusDays(1).atStartOfDay())
                    StepLook.Days(stepsByDay(buckets, from, to))
                } else {
                    StepLook.NoAccess
                }
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> StepLook.NeedsUpdate
            else -> StepLook.Unavailable
        }
    }

    private suspend fun <T> guarded(onFailure: T, read: suspend () -> T): T = withContext(Dispatchers.IO) {
        try {
            read()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            onError(e)
            onFailure
        }
    }
}

/** By the day each bucket starts on, whatever their number and order: days without data have none. */
internal fun stepsByDay(buckets: List<StepBucket>, from: LocalDate, to: LocalDate): Map<Long, Int> =
    buckets
        .filter { it.steps != null && it.start.toLocalDate() in from..to }
        .groupBy({ it.start.toLocalDate().toEpochDay() }, { it.steps!! })
        .mapValues { (_, steps) -> steps.sum().coerceIn(0, Int.MAX_VALUE.toLong()).toInt() }

private class ClientCalls(private val context: Context) : HealthConnectCalls {
    override fun sdkStatus() = HealthConnectClient.getSdkStatus(context)

    override suspend fun grantedPermissions() =
        HealthConnectClient.getOrCreate(context).permissionController.getGrantedPermissions()

    /** Slices of a period need local times. The total leaves out what two apps have counted twice. */
    override suspend fun dailySteps(from: LocalDateTime, until: LocalDateTime) =
        HealthConnectClient.getOrCreate(context).aggregateGroupByPeriod(
            AggregateGroupByPeriodRequest(
                metrics = setOf(StepsRecord.COUNT_TOTAL),
                timeRangeFilter = TimeRangeFilter.between(from, until),
                timeRangeSlicer = Period.ofDays(1),
            ),
        ).map { StepBucket(it.startTime, it.result[StepsRecord.COUNT_TOTAL]) }
}
