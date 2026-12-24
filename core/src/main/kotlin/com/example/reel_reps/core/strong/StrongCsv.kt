package com.example.reel_reps.core.strong

import com.example.reel_reps.core.logging.NumberEntry
import com.example.reel_reps.core.logging.SetType
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** For an assisted exercise, [weightKg] is the assistance as a positive number. */
data class ExportSet(val type: SetType, val weightKg: Double?, val reps: Int?, val durationSec: Int?)

data class ExportExercise(val name: String, val notes: String, val sets: List<ExportSet>)

data class ExportWorkout(
    val name: String,
    val startMs: Long,
    val endMs: Long,
    val notes: String,
    val exercises: List<ExportExercise>,
)

/** [SEMICOLON] is the layout of Strong's own export. [COMMA] is a fallback in case Hevy refuses it. */
enum class StrongLayout { SEMICOLON, COMMA }

/** The name Hevy knows the exercise by, or [ownName], which Hevy imports as a custom exercise. */
fun exportName(exerciseId: String, ownName: String, hevyTitleById: Map<String, String>): String =
    hevyTitleById[exerciseId] ?: ownName

/** Writes workouts the way the Strong app exports them, which is the only file Hevy imports. */
object StrongCsv {
    private const val SEMICOLON_HEADER =
        "Date;Workout Name;Exercise Name;Set Order;Weight;Weight Unit;Reps;RPE;Distance;Distance Unit;" +
            "Seconds;Notes;Workout Notes;Workout Duration"
    private const val COMMA_HEADER =
        "Date,Workout Name,Duration,Exercise Name,Set Order,Weight,Reps,Distance,Seconds,Notes,Workout Notes,RPE"

    private val DATE_WITH_SECONDS = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss", Locale.ROOT)
    private val DATE_WITH_MINUTES = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm", Locale.ROOT)

    private val LINE_BREAKS = Regex("[\r\n]+")

    /** One row per set, oldest workout first. Dates are local times in [zone]. */
    fun write(
        workouts: List<ExportWorkout>,
        zone: ZoneId,
        layout: StrongLayout = StrongLayout.SEMICOLON,
    ): String {
        val header = when (layout) {
            StrongLayout.SEMICOLON -> SEMICOLON_HEADER
            StrongLayout.COMMA -> COMMA_HEADER
        }
        val rows = workouts.sortedBy { it.startMs }.flatMap(::setRows).map { row ->
            when (layout) {
                StrongLayout.SEMICOLON -> semicolonRow(row, zone)
                StrongLayout.COMMA -> commaRow(row, zone)
            }
        }
        return (listOf(header) + rows).joinToString(separator = "") { "$it\n" }
    }

    private class SetRow(
        val workout: ExportWorkout,
        val exercise: ExportExercise,
        val setOrder: String,
        val set: ExportSet,
    ) {
        val weight = NumberEntry.formatKg(set.weightKg ?: 0.0)
        val reps = set.reps ?: 0
    }

    private fun setRows(workout: ExportWorkout): List<SetRow> = workout.exercises.flatMap { exercise ->
        exercise.sets.mapIndexed { index, set -> SetRow(workout, exercise, setOrder(exercise.sets, index), set) }
    }

    /**
     * The only place that decides how a warm-up is written: as an ordinary numbered set, because no
     * known Strong export shows a marker for one.
     */
    private fun setOrder(sets: List<ExportSet>, index: Int): String = when (sets[index].type) {
        SetType.NORMAL, SetType.WARMUP -> (index + 1).toString()
    }

    private fun semicolonRow(row: SetRow, zone: ZoneId): String = listOf(
        date(row.workout, zone, DATE_WITH_SECONDS),
        quoted(row.workout.name),
        quoted(row.exercise.name),
        row.setOrder,
        row.weight,
        "kg",
        row.reps,
        "",
        "",
        "",
        row.set.durationSec ?: 0,
        quoted(row.exercise.notes),
        quoted(row.workout.notes),
        hoursAndMinutes(row.workout),
    ).joinToString(";")

    private fun commaRow(row: SetRow, zone: ZoneId): String = listOf(
        date(row.workout, zone, DATE_WITH_MINUTES),
        quotedIfNeeded(row.workout.name),
        clockDuration(row.workout),
        quotedIfNeeded(row.exercise.name),
        row.setOrder,
        row.weight,
        row.reps,
        "",
        row.set.durationSec ?: "",
        quotedIfNeeded(row.exercise.notes),
        quotedIfNeeded(row.workout.notes),
        "",
    ).joinToString(",")

    private fun date(workout: ExportWorkout, zone: ZoneId, format: DateTimeFormatter): String =
        format.format(Instant.ofEpochMilli(workout.startMs).atZone(zone))

    private fun wholeMinutes(workout: ExportWorkout): Long =
        ((workout.endMs - workout.startMs) / 60_000).coerceAtLeast(0)

    /** "44m", "1h 5m". */
    private fun hoursAndMinutes(workout: ExportWorkout): String {
        val minutes = wholeMinutes(workout)
        return if (minutes < 60) "${minutes}m" else "${minutes / 60}h ${minutes % 60}m"
    }

    /** "01:05:00". */
    private fun clockDuration(workout: ExportWorkout): String {
        val minutes = wholeMinutes(workout)
        return "${twoDigits(minutes / 60)}:${twoDigits(minutes % 60)}:00"
    }

    private fun twoDigits(number: Long): String = number.toString().padStart(2, '0')

    private fun quoted(text: String): String = "\"" + oneLine(text).replace("\"", "\"\"") + "\""

    /** Line breaks become spaces, so only commas and quotes are left to protect. */
    private fun quotedIfNeeded(text: String): String =
        if (text.any { it == ',' || it == '"' }) quoted(text) else oneLine(text)

    private fun oneLine(text: String): String = text.replace(LINE_BREAKS, " ")
}
