package com.example.reel_reps.ui.backroom

import com.example.reel_reps.data.db.WorkoutSource
import com.example.reel_reps.data.db.WorkoutSummary
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

data class ExportUiState(
    /** Null if there is no workout to export at all. */
    val from: LocalDate?,
    val onlyLoggedHere: Boolean,
    val otherLayout: Boolean,
    /** How many finished workouts these choices let through. */
    val workouts: Int,
)

/** Until the owner has chosen a date, [from] is null and the first workout let through decides. */
fun exportUiState(
    finished: List<WorkoutSummary>,
    from: LocalDate?,
    onlyLoggedHere: Boolean,
    otherLayout: Boolean,
    zone: ZoneId,
): ExportUiState {
    val eligible = finished.filter { !onlyLoggedHere || it.source != WorkoutSource.HEVY.name }.map { it.startedAtMs }
    val first = eligible.minOrNull()?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }
    val shown = if (first == null) null else from ?: first
    return ExportUiState(
        from = shown,
        onlyLoggedHere = onlyLoggedHere,
        otherLayout = otherLayout,
        workouts = if (shown == null) 0 else eligible.count { it >= startOf(shown, zone) },
    )
}

internal fun startOf(day: LocalDate, zone: ZoneId): Long = day.atStartOfDay(zone).toInstant().toEpochMilli()

private val EARLIEST = LocalDate.of(2000, 1, 1)

/** What the two buttons of one row of the date form change. */
enum class DatePart(val label: String, private val unit: ChronoUnit) {
    DAY("Day", ChronoUnit.DAYS),
    MONTH("Month", ChronoUnit.MONTHS),
    YEAR("Year", ChronoUnit.YEARS);

    /** Null if that is after [latest], or before there were workouts to log. */
    fun step(date: LocalDate, by: Long, latest: LocalDate): LocalDate? =
        date.plus(by, unit).takeIf { it in EARLIEST..latest }
}
