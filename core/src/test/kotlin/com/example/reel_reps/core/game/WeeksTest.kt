package com.example.reel_reps.core.game

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class WeeksTest {
    /** Marks of the weeks from 100 on. */
    private fun keptUp(vararg marks: Int, current: Int = marks.size) =
        Weeks.keptUp(marks.withIndex().filter { it.value > 0 }.associate { 100L + it.index to it.value }, 100L + current, needed = 3)

    @Test
    fun aWeekRunsFromMondayToSunday() {
        fun week(date: String) = Weeks.of(LocalDate.parse(date).toEpochDay())
        assertEquals(week("2026-12-21"), week("2026-12-27"))
        assertEquals(week("2026-12-27") + 1, week("2026-12-28"))
        assertEquals(week("2026-12-28"), week("2027-01-03"))
        assertEquals(-1L, week("1969-12-28"))
    }

    @Test
    fun everyWeekWithEnoughMarksAddsOne() {
        assertEquals(0, keptUp())
        assertEquals(1, keptUp(3))
        assertEquals(3, keptUp(3, 25, 4))
    }

    @Test
    fun aMissedWeekTakesTwoButNeverAll() {
        assertEquals(3, keptUp(3, 3, 3, 3, 3, 2))
        assertEquals(1, keptUp(3, 3, 3, 3, 3, 0, 0, 0, 0))
        assertEquals(1, keptUp(3, 0))
        assertEquals(2, keptUp(3, 0, 3))
    }

    @Test
    fun nothingIsLostBeforeTheFirstKeptWeek() {
        assertEquals(0, keptUp(1, 0, 2))
        assertEquals(1, keptUp(1, 0, 3))
    }

    @Test
    fun theCurrentWeekAddsAsSoonAsItCanAndIsNeverMissed() {
        assertEquals(2, keptUp(3, 3, 2, current = 2))
        assertEquals(3, keptUp(3, 3, 3, current = 2))
        assertEquals(2, keptUp(3, 3, 0, current = 2))
        assertEquals(1, keptUp(3, current = 0))
    }

    @Test
    fun marksOfLaterWeeksDoNotCountYet() {
        assertEquals(1, keptUp(3, 0, 3, 3, current = 1))
        assertEquals(0, keptUp(0, 0, 3, current = 1))
    }
}
