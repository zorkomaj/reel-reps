package com.example.reel_reps.ui.history

import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.core.logging.SetType
import com.example.reel_reps.data.db.WorkoutExerciseWithSets
import com.example.reel_reps.data.db.WorkoutSummary
import com.example.reel_reps.data.db.WorkoutWithExercises
import com.example.reel_reps.ui.records.dateText
import com.example.reel_reps.ui.workout.WARMUP_LABEL
import com.example.reel_reps.ui.workout.perf
import com.example.reel_reps.ui.workout.previousText
import com.example.reel_reps.ui.workout.setName
import com.example.reel_reps.ui.workout.volumeText
import java.time.ZoneId
import java.util.Locale

/** One finished workout, as the list and the top of its page show it. */
data class HistoryRow(
    val workoutId: Long,
    val title: String,
    val date: String,
    val duration: String,
    val volume: String,
    val sets: String,
)

data class LoggedSetRow(val id: Long, val name: String, val value: String)

data class LoggedExercise(
    val id: Long,
    val name: String,
    /** What the values of the sets are: `KG × Reps`. */
    val heading: String,
    val note: String,
    val sets: List<LoggedSetRow>,
)

data class WorkoutDetailUiState(
    val summary: HistoryRow,
    val note: String,
    val exercises: List<LoggedExercise>,
    /** What a routine made from the workout now would be called. */
    val routineName: String,
)

/** `1h 05m`, or `48m` below one hour. */
fun durationText(ms: Long): String {
    val minutes = maxOf(0, ms) / 60_000
    return if (minutes < 60) "${minutes}m" else "%dh %02dm".format(Locale.ROOT, minutes / 60, minutes % 60)
}

/** To be reconciled with the limit that the routines screen sets, once both are on one branch. */
private const val MAX_ROUTINE_NAME = 20

/** [title] cut to a routine's length, with a number behind it if a routine in [taken] has that name. */
internal fun routineName(title: String, taken: Collection<String>): String {
    // An emoji is two characters. Half of one is dropped.
    fun cut(length: Int) = title.trim().take(length).let { if (it.lastOrNull()?.isHighSurrogate() == true) it.dropLast(1) else it }.trim()
    val name = cut(MAX_ROUTINE_NAME)
    if (name !in taken) return name
    return generateSequence(2) { it + 1 }.map { " $it" }.map { cut(MAX_ROUTINE_NAME - it.length) + it }.first { it !in taken }
}

fun historyRow(workout: WorkoutSummary, zone: ZoneId) = HistoryRow(
    workoutId = workout.id,
    title = workout.title,
    date = dateText(workout.startedAtMs, zone),
    duration = durationText(workout.endedAtMs - workout.startedAtMs),
    volume = volumeText(workout.volumeKg),
    sets = "${workout.doneSets}",
)

fun workoutDetailUiState(
    summary: WorkoutSummary,
    workout: WorkoutWithExercises,
    routineNames: List<String>,
    zone: ZoneId,
) = WorkoutDetailUiState(
    summary = historyRow(summary, zone),
    note = workout.workout.note,
    exercises = workout.exercises.map(::loggedExercise),
    routineName = routineName(summary.title, routineNames),
)

private fun loggedExercise(item: WorkoutExerciseWithSets): LoggedExercise {
    val kind = item.exercise.kind
    var number = 0
    return LoggedExercise(
        id = item.entry.id,
        name = item.exercise.name,
        heading = when (kind) {
            SetKind.WEIGHT_REPS -> "KG × Reps"
            SetKind.BODYWEIGHT_REPS -> "+KG × Reps"
            SetKind.ASSISTED -> "Assist × Reps"
            SetKind.TIMED -> "Sec"
        },
        note = item.entry.note,
        sets = item.sets.filter { it.doneAtMs != null }.map { set ->
            val label = if (set.type == SetType.WARMUP) WARMUP_LABEL else "${++number}"
            LoggedSetRow(set.id, setName(label), previousText(set.perf(kind)))
        },
    )
}
