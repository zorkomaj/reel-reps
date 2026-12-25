package com.example.reel_reps.ui.measurements

import java.time.LocalDate

private val EARLIEST: LocalDate = LocalDate.of(2000, 1, 1)

/** The parts of a date in the order they are written, each of which can be moved alone. */
internal enum class DateStep(val label: String) {
    DAY("Day"), MONTH("Month"), YEAR("Year");

    /** Stops at [today], and at a day before anything was measured. The 31st becomes a shorter month's last day. */
    fun moved(date: LocalDate, by: Long, today: LocalDate): LocalDate = when (this) {
        DAY -> date.plusDays(by)
        MONTH -> date.plusMonths(by)
        YEAR -> date.plusYears(by)
    }.coerceAtMost(today).coerceAtLeast(EARLIEST)

    /** `Dec` of `24 Dec 2026`. */
    fun partOf(dateText: String): String = dateText.split(' ')[ordinal]
}
