package com.example.reel_reps.ui.backroom

import com.example.reel_reps.data.BackupSummary
import com.example.reel_reps.data.RestoreResult
import com.example.reel_reps.ui.pixel.jerseyCanDraw
import com.example.reel_reps.ui.records.dateText
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

internal fun backupFileName(today: LocalDate) = "reel-reps-backup-$today.json"

internal fun exportFileName(today: LocalDate) = "reel-reps-for-hevy-$today.csv"

/** `24 Dec 2026, 07:05`. */
internal fun momentText(atMs: Long, zone: ZoneId): String {
    val time = Instant.ofEpochMilli(atMs).atZone(zone)
    return "${dateText(atMs, zone)}, ${"%02d:%02d".format(Locale.ROOT, time.hour, time.minute)}"
}

/** The folder is not named, because the system does not tell the app which one it is. */
internal fun savedText(name: String?): String {
    val shown = name?.map { if (jerseyCanDraw(it)) it else '?' }?.joinToString("")
    return if (shown == null) "Saved in the folder you picked." else "Saved as $shown in the folder you picked."
}

/** What went wrong with a new file, and what became of the place it was to go to. */
internal fun failureText(failure: String, fileLeft: Boolean, olderLost: Boolean): String = listOfNotNull(
    failure,
    if (olderLost) "The older file you picked is gone." else null,
    if (fileLeft) "An unfinished file may be left in the folder you picked." else null,
).joinToString(" ")

internal fun workoutsText(count: Int) = if (count == 1) "1 workout" else "$count workouts"

internal fun contents(summary: BackupSummary, zone: ZoneId): List<Pair<String, String>> = buildList {
    add("Saved on" to momentText(summary.createdAtMs, zone))
    addAll(counts(summary.workouts, summary.sets, summary.routines, summary.customExercises, summary.measurements))
    if (summary.hasWorkoutInProgress) add("Workout in progress" to "Yes")
}

internal fun contents(result: RestoreResult): List<Pair<String, String>> =
    counts(result.workouts, result.sets, result.routines, result.customExercises, result.measurements)

private fun counts(workouts: Int, sets: Int, routines: Int, ownExercises: Int, measurements: Int) = listOf(
    "Workouts" to "$workouts",
    "Sets" to "$sets",
    "Routines" to "$routines",
    "Own exercises" to "$ownExercises",
    "Measurements" to "$measurements",
)

/** [workoutInProgress] is the title of the one in the app now, if there is one. */
internal fun replaceQuestion(summary: BackupSummary, workoutInProgress: String?, zone: ZoneId): String = listOfNotNull(
    "Everything in the app is replaced with the backup of ${momentText(summary.createdAtMs, zone)}, " +
        "which holds ${workoutsText(summary.workouts)}.",
    workoutInProgress?.let { "The workout in progress, $it, is lost too." },
    "This cannot be undone.",
).joinToString(" ")
