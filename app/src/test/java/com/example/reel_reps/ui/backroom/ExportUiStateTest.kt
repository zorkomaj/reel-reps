package com.example.reel_reps.ui.backroom

import com.example.reel_reps.data.db.WorkoutSummary
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExportUiStateTest {
    private val zone = ZoneId.of("Asia/Tokyo")

    private fun workout(start: String, source: String = "APP"): WorkoutSummary {
        val atMs = LocalDateTime.parse(start).atZone(zone).toInstant().toEpochMilli()
        return WorkoutSummary(1, "W", atMs, atMs + 1, 0.0, 1, 1, source)
    }

    /** Newest first, as the database gives them. */
    private val finished = listOf(
        workout("2026-12-03T00:00"), workout("2026-12-02T23:59"), workout("2026-11-20T08:00", "HEVY"),
    )

    private fun state(from: LocalDate? = null, onlyLoggedHere: Boolean = true, all: List<WorkoutSummary> = finished) =
        exportUiState(all, from, onlyLoggedHere, otherLayout = false, zone)

    @Test
    fun startsAtTheFirstWorkoutLoggedHere() {
        assertEquals(ExportUiState(LocalDate.of(2026, 12, 2), true, false, 2), state())
    }

    @Test
    fun withImportedWorkoutsItStartsAtTheFirstOfAll() {
        assertEquals(ExportUiState(LocalDate.of(2026, 11, 20), false, false, 3), state(onlyLoggedHere = false))
    }

    @Test
    fun aChosenDayBeginsAtItsMidnight() {
        assertEquals(1, state(from = LocalDate.of(2026, 12, 3)).workouts)
        assertEquals(2, state(from = LocalDate.of(2026, 12, 2)).workouts)
        assertEquals(0, state(from = LocalDate.of(2026, 12, 4)).workouts)
        assertEquals(LocalDate.of(2026, 12, 4), state(from = LocalDate.of(2026, 12, 4)).from)
    }

    @Test
    fun withoutWorkoutsThereIsNoDate() {
        assertNull(state(all = emptyList()).from)
        assertNull(state(all = finished.takeLast(1)).from)
    }

    @Test
    fun theDateStepsByDayMonthAndYearButNotIntoTheFuture() {
        val latest = LocalDate.of(2026, 12, 25)
        val date = LocalDate.of(2026, 3, 31)
        assertEquals(LocalDate.of(2026, 4, 1), DatePart.DAY.step(date, 1, latest))
        assertEquals(LocalDate.of(2026, 2, 28), DatePart.MONTH.step(date, -1, latest))
        assertEquals(LocalDate.of(2025, 3, 31), DatePart.YEAR.step(date, -1, latest))
        assertNull(DatePart.YEAR.step(date, 1, latest))
        assertNull(DatePart.DAY.step(latest, 1, latest))
        assertNull(DatePart.DAY.step(LocalDate.of(2000, 1, 1), -1, latest))
    }
}
