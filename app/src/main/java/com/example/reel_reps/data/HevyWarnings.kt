package com.example.reel_reps.data

import com.example.reel_reps.core.hevy.HevySet
import com.example.reel_reps.core.hevy.HevyWorkout
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.core.logging.SetPerf
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM uuuu HH:mm", Locale.ENGLISH)

/** How a workout is named to the owner. */
internal fun workoutName(title: String, start: LocalDateTime): String = "$title, ${DATE.format(start)}"

/** What is stored of a set: the values its kind uses, and of those none that is negative. */
internal fun HevySet.perf(kind: SetKind): SetPerf {
    val timed = kind == SetKind.TIMED
    return SetPerf(
        kind = kind,
        weightKg = weightKg?.takeIf { !timed && it >= 0 },
        reps = reps?.takeIf { !timed && it >= 0 },
        durationSec = durationSec?.takeIf { timed && it >= 0 },
    )
}

/**
 * What an import of [workouts] would leave out. Years of history have to fit on a screen, so there
 * is one line for all sets alike, and a line for a single set only when it has a negative value or
 * would be stored with no value at all. [kindOf] is null for a title that is not resolved yet.
 */
internal fun importWarnings(workouts: List<HevyWorkout>, kindOf: (title: String) -> SetKind?): List<String> =
    discardedValues(workouts, kindOf) + lostDetails(workouts) + workouts.flatMap { singleSets(it, kindOf) }

private fun discardedValues(workouts: List<HevyWorkout>, kindOf: (String) -> SetKind?): List<String> =
    workouts.flatMap { it.exercises }.groupBy { it.title }.flatMap { (title, exercises) ->
        val kind = kindOf(title) ?: return@flatMap emptyList()
        exercises.flatMap { it.sets }.map { it.discardedBy(kind) }.filter { it.isNotEmpty() }
            .groupingBy { it }.eachCount()
            .map { (values, count) ->
                "$title: ${values.joinToString(" and ")} left out on ${counted(count, "set")} (${kind.words()})"
            }
    }

private fun lostDetails(workouts: List<HevyWorkout>): List<String> {
    val exercises = workouts.flatMap { it.exercises }
    val sets = exercises.flatMap { it.sets }
    val distances = sets.count { (it.distanceKm ?: 0.0) > 0 }
    val rpes = sets.count { it.hasRpe }
    val supersets = exercises.count { it.inSuperset }
    val types = sets.mapNotNull { it.unknownType }.groupingBy { it }.eachCount()
    return listOfNotNull(
        "Distance left out on ${counted(distances, "set")}".takeIf { distances > 0 },
        "RPE left out on ${counted(rpes, "set")}".takeIf { rpes > 0 },
        "Superset left out on ${counted(supersets, "exercise")}".takeIf { supersets > 0 },
        "Stored as normal sets: ${types.map { (type, count) -> "$count $type" }.joinToString()}"
            .takeIf { types.isNotEmpty() },
    )
}

private fun singleSets(workout: HevyWorkout, kindOf: (String) -> SetKind?): List<String> =
    workout.exercises.flatMap { exercise ->
        val kind = kindOf(exercise.title)
        exercise.sets.flatMapIndexed { index, set ->
            val name = "${workoutName(workout.title, workout.startLocal)}, ${exercise.title}, set ${index + 1}"
            val negative = set.negativeValues()
            listOfNotNull(
                "$name: negative ${negative.joinToString()} left out".takeIf { negative.isNotEmpty() },
                "$name: stored without any value".takeIf { kind != null && set.perf(kind) == SetPerf(kind) },
            )
        }
    }

private fun HevySet.negativeValues(): List<String> = listOfNotNull(
    "weight".takeIf { (weightKg ?: 0.0) < 0 },
    "reps".takeIf { (reps ?: 0) < 0 },
    "duration".takeIf { (durationSec ?: 0) < 0 },
    "distance".takeIf { (distanceKm ?: 0.0) < 0 },
)

/** The values that are left out only because of [kind]. A zero says nothing, so nothing is lost with it. */
private fun HevySet.discardedBy(kind: SetKind): List<String> {
    val kept = perf(kind)
    return listOfNotNull(
        "weight".takeIf { (weightKg ?: 0.0) > 0 && kept.weightKg == null },
        "reps".takeIf { (reps ?: 0) > 0 && kept.reps == null },
        "duration".takeIf { (durationSec ?: 0) > 0 && kept.durationSec == null },
    )
}

private fun SetKind.words(): String = when (this) {
    SetKind.WEIGHT_REPS -> "weight exercise"
    SetKind.BODYWEIGHT_REPS -> "bodyweight exercise"
    SetKind.TIMED -> "timed exercise"
    SetKind.ASSISTED -> "assisted exercise"
}

private fun counted(count: Int, noun: String): String = if (count == 1) "1 $noun" else "$count ${noun}s"
