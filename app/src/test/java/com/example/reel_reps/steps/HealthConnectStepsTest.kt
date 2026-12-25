package com.example.reel_reps.steps

import androidx.health.connect.client.HealthConnectClient
import java.io.IOException
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class HealthConnectStepsTest {
    private val to = LocalDate.of(2026, 3, 30)
    private val from = to.minusDays(27)
    private val errors = mutableListOf<Exception>()

    private class FakeCalls : HealthConnectCalls {
        var status = HealthConnectClient.SDK_AVAILABLE
        var granted = setOf(STEPS_PERMISSION)
        var buckets = emptyList<StepBucket>()
        var permissionsFail: Exception? = null
        var readingFails: Exception? = null
        val asked = mutableListOf<Pair<LocalDateTime, LocalDateTime>>()

        override fun sdkStatus() = status

        override suspend fun grantedPermissions(): Set<String> {
            permissionsFail?.let { throw it }
            return granted
        }

        override suspend fun dailySteps(from: LocalDateTime, until: LocalDateTime): List<StepBucket> {
            asked += from to until
            readingFails?.let { throw it }
            return buckets
        }
    }

    private val calls = FakeCalls()
    private val steps = HealthConnectSteps(calls) { errors += it }

    private fun look() = runBlocking { steps.look(from, to) }
    private fun access() = runBlocking { steps.access() }
    private fun perDay() = runBlocking { steps.stepsPerDay(from, to) }

    @Test
    fun asksOnlyForTheStepsPermission() = assertEquals("android.permission.health.READ_STEPS", STEPS_PERMISSION)

    @Test
    fun readsWholeLocalDaysInOneCall() {
        calls.buckets = listOf(StepBucket(from.atStartOfDay(), 7_000), StepBucket(to.atStartOfDay(), 1_930))
        assertEquals(mapOf(from.toEpochDay() to 7_000, to.toEpochDay() to 1_930), perDay())
        assertEquals(listOf(from.atStartOfDay() to to.plusDays(1).atStartOfDay()), calls.asked)
        assertEquals(StepAccess.GRANTED, access())
    }

    @Test
    fun withoutHealthConnectNothingElseIsCalled() {
        calls.status = HealthConnectClient.SDK_UNAVAILABLE
        calls.permissionsFail = IllegalStateException("must not be asked")
        assertEquals(StepLook.Unavailable, look())
        assertEquals(StepAccess.UNAVAILABLE, access())
        assertTrue(perDay().isEmpty())
        assertTrue(errors.isEmpty())
    }

    @Test
    fun saysThatHealthConnectNeedsAnUpdate() {
        calls.status = HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED
        assertEquals(StepLook.NeedsUpdate, look())
        assertEquals(StepAccess.UNAVAILABLE, access())
    }

    @Test
    fun withoutThePermissionNothingIsRead() {
        calls.granted = setOf("android.permission.health.READ_DISTANCE")
        assertEquals(StepLook.NoAccess, look())
        assertEquals(StepAccess.NOT_ASKED_OR_DENIED, access())
        assertTrue(perDay().isEmpty())
        assertTrue(calls.asked.isEmpty())
    }

    @Test
    fun everyErrorOfAReadingIsLoggedAndNotThrown() {
        val failures = listOf(SecurityException(), IllegalStateException(), IOException(), UnsupportedOperationException())
        for (failure in failures) {
            calls.readingFails = failure
            assertEquals(StepLook.Failed, look())
            assertTrue(perDay().isEmpty())
        }
        assertEquals(failures.flatMap { listOf(it, it) }, errors)
    }

    @Test
    fun anErrorWhileLookingAtTheAccessIsNotARefusal() {
        calls.permissionsFail = IOException()
        assertEquals(StepLook.Failed, look())
        assertEquals(StepAccess.UNAVAILABLE, access())
    }

    @Test
    fun aCancelledReadingIsNoError() {
        calls.readingFails = CancellationException("left the page")
        assertThrows(CancellationException::class.java) { look() }
        assertTrue(errors.isEmpty())
    }

    @Test
    fun goesByTheDayOfEachBucket() {
        val buckets = listOf(
            StepBucket(to.atStartOfDay(), 100),
            StepBucket(from.minusDays(1).atStartOfDay(), 1),
            StepBucket(from.plusDays(3).atStartOfDay(), null),
            StepBucket(from.atTime(1, 0), 20),
            StepBucket(from.atTime(13, 0), 30),
            StepBucket(to.plusDays(1).atStartOfDay(), 1),
            StepBucket(to.minusDays(1).atStartOfDay(), Long.MAX_VALUE),
        )
        assertEquals(
            mapOf(from.toEpochDay() to 50, to.toEpochDay() - 1 to Int.MAX_VALUE, to.toEpochDay() to 100),
            stepsByDay(buckets, from, to),
        )
    }

    @Test
    fun otherSourcesSayWhatTheyHave() = runBlocking {
        assertEquals(StepLook.Unavailable, NoSteps.look(from, to))
        val days = mapOf(to.toEpochDay() to 5, to.toEpochDay() + 1 to 6)
        assertEquals(StepLook.Days(mapOf(to.toEpochDay() to 5)), FixedSteps(days).look(from, to))
    }
}
