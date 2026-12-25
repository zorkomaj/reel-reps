package com.example.reel_reps.ui.workout

import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.DatedSet
import com.example.reel_reps.core.logging.Outcome
import com.example.reel_reps.core.logging.Records
import com.example.reel_reps.core.logging.Reference
import com.example.reel_reps.core.logging.Scoring
import com.example.reel_reps.core.logging.Session
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.core.logging.SetPerf
import com.example.reel_reps.core.logging.SetType
import com.example.reel_reps.core.logging.Xp
import com.example.reel_reps.data.db.SetEntryEntity
import com.example.reel_reps.data.db.WorkoutExerciseWithSets
import com.example.reel_reps.data.db.WorkoutWithExercises

const val WARMUP_LABEL = "W"

data class SetRow(
    val id: Long,
    /** [WARMUP_LABEL] for a warm-up, else the number among the normal sets, from "1". */
    val label: String,
    val previous: SetPerf?,
    val perf: SetPerf,
    val done: Boolean,
    /** Only for a done normal set. */
    val outcome: Outcome?,
    val xp: Int,
)

/** The previous values of an exercise's normal sets, summed up. */
data class LastBest(
    /** How many normal sets have a previous value. */
    val sets: Int,
    /** The highest-scoring of those values. */
    val best: SetPerf,
)

data class ExerciseBlock(
    val workoutExerciseId: Long,
    val exerciseId: String,
    val name: String,
    val group: MuscleGroup,
    val kind: SetKind,
    val settingsNote: String,
    val restSec: Int,
    val note: String,
    val sets: List<SetRow>,
    /** Null without recent history. */
    val lastBest: LastBest?,
)

/** A workout, in progress or finished. Warm-ups count in none of the totals. */
data class WorkoutUiState(
    val workoutId: Long,
    val title: String,
    val startedAtMs: Long,
    /** Of the done weight × reps sets. */
    val volumeKg: Double,
    val doneSets: Int,
    val totalSets: Int,
    val xp: Int,
    val exercises: List<ExerciseBlock>,
    /** The first exercise with an un-ticked set, or the last one when there is none. */
    val currentIndex: Int,
    /** The set whose tick, or edit once done, was refused because the values are incomplete. */
    val askValueSetId: Long? = null,
)

/** What the owner was asked, and said yes to, before a set is removed. */
sealed interface Confirmed {
    data object LoggedSet : Confirmed

    /** The exercise of the set, which is its last one. [loggedSets] is how many the question said would go too. */
    data class Exercise(val loggedSets: Int) : Confirmed
}

enum class Removal {
    /** The set is gone, or was already. */
    Removed,

    /** Nothing was removed: [Confirmed.LoggedSet] is needed. */
    AskAboutLoggedSet,

    /** Nothing was removed: [Confirmed.Exercise] is needed. */
    AskAboutExercise,

    /** Nothing was removed, and will not be: a finished workout is deleted as a whole, not emptied. */
    LastOfWorkout,

    /** Nothing was removed, because what was confirmed is not so any more. It may be tried without. */
    Changed,
}

sealed interface FinishResult {
    /** [doneSets] leaves warm-ups out, so it is 0 when nothing else was ticked. */
    data class Finished(val doneSets: Int, val workoutId: Long) : FinishResult

    data object NothingDone : FinishResult
}

/**
 * What the screen shows for [workout]. [history] holds the finished sessions of each of its
 * exercises. Everything is compared as of the start of the workout, so that the previous values
 * stay the same while it lasts.
 */
fun workoutUiState(
    workout: WorkoutWithExercises,
    history: Map<String, List<Session>>,
    askValueSetId: Long?,
): WorkoutUiState {
    val startedAtMs = workout.workout.startedAtMs
    val sets = workout.exercises.flatMap { exercise -> exercise.sets.map { it to it.perf(exercise.exercise.kind) } }
    val normal = sets.filter { (set, _) -> set.type == SetType.NORMAL }
    val done = normal.filter { (set, _) -> set.doneAtMs != null }
    val blocks = workout.exercises.map { exerciseBlock(it, history[it.exercise.id].orEmpty(), startedAtMs) }
    val firstOpen = blocks.indexOfFirst { block -> block.sets.any { !it.done } }
    return WorkoutUiState(
        workoutId = workout.workout.id,
        title = workout.workout.title,
        startedAtMs = startedAtMs,
        volumeKg = done.map { (_, perf) -> perf }
            .filter { it.kind == SetKind.WEIGHT_REPS }
            .sumOf { (it.weightKg ?: 0.0) * (it.reps ?: 0) },
        doneSets = done.size,
        totalSets = normal.size,
        xp = blocks.sumOf { block -> block.sets.sumOf { it.xp } },
        exercises = blocks,
        currentIndex = if (firstOpen >= 0) firstOpen else blocks.lastIndex.coerceAtLeast(0),
        askValueSetId = askValueSetId?.takeIf { asked -> sets.any { (set, _) -> set.id == asked } },
    )
}

/**
 * The same for a finished workout that is being edited. Its sets are not news, so they have no outcome.
 * [history] may hold sessions that came later; they were nobody's previous ones then.
 */
fun finishedWorkoutUiState(
    workout: WorkoutWithExercises,
    history: Map<String, List<Session>>,
    askValueSetId: Long?,
): WorkoutUiState {
    val earlier = history.mapValues { (_, sessions) -> sessions.filter { it.endedAtMs <= workout.workout.startedAtMs } }
    val state = workoutUiState(workout, earlier, askValueSetId)
    return state.copy(
        xp = 0,
        exercises = state.exercises.map { block -> block.copy(sets = block.sets.map { it.copy(outcome = null, xp = 0) }) },
    )
}

private fun exerciseBlock(item: WorkoutExerciseWithSets, history: List<Session>, startedAtMs: Long): ExerciseBlock {
    val kind = item.exercise.kind
    val records = Records.compute(history.flatMap { it.datedSets() })
    var number = 0
    val references = mutableListOf<SetPerf>()
    val rows = item.sets.map { set ->
        val perf = set.perf(kind)
        val done = set.doneAtMs != null
        if (set.type == SetType.WARMUP) {
            SetRow(set.id, WARMUP_LABEL, Reference.warmupReference(history, startedAtMs), perf, done, outcome = null, xp = 0)
        } else {
            number++
            val previous = Reference.referenceFor(number, history, startedAtMs)
            previous?.let(references::add)
            val outcome = if (!done) null else Scoring.outcome(
                current = Scoring.score(perf),
                reference = previous?.let(Scoring::score),
                allTimeBest = records.bestScore?.value,
                sessionNumber = records.sessionCount + 1,
            )
            SetRow(set.id, "$number", previous, perf, done, outcome, outcome?.let(Xp::forOutcome) ?: 0)
        }
    }
    return ExerciseBlock(
        workoutExerciseId = item.entry.id,
        exerciseId = item.exercise.id,
        name = item.exercise.name,
        group = item.exercise.grp,
        kind = kind,
        settingsNote = item.exercise.settingsNote,
        restSec = item.exercise.restSec,
        note = item.entry.note,
        sets = rows,
        lastBest = references.maxByOrNull(Scoring::score)?.let { LastBest(references.size, it) },
    )
}

internal fun SetEntryEntity.perf(kind: SetKind) = SetPerf(kind, weightKg, reps, durationSec)

/** For the best score and the session count only, which do not look at the time. */
private fun Session.datedSets(): List<DatedSet> = sets.map { DatedSet(workoutId, endedAtMs, it.type, it.perf) }
