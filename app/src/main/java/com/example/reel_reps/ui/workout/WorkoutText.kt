package com.example.reel_reps.ui.workout

import com.example.reel_reps.core.game.CastResult
import com.example.reel_reps.core.logging.NumberEntry
import com.example.reel_reps.core.logging.Outcome
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.core.logging.SetPerf
import com.example.reel_reps.core.rest.RestPhase
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/** `45 × 10`, `+5 × 10`, `25 × 8` or `40 s`; a dash when there is nothing. */
fun previousText(previous: SetPerf?): String {
    if (previous == null) return "–"
    val reps = "${previous.reps ?: 0}"
    val weight = previous.weightKg ?: 0.0
    return when (previous.kind) {
        SetKind.WEIGHT_REPS, SetKind.ASSISTED -> "${NumberEntry.formatKg(weight)} × $reps"
        SetKind.BODYWEIGHT_REPS -> if (weight == 0.0) reps else "+${NumberEntry.formatKg(weight)} × $reps"
        SetKind.TIMED -> "${previous.durationSec ?: 0} s"
    }
}

/** `3 × 10 @ 45 kg`: the number of sets, then the best of them. */
fun lastBestText(last: LastBest): String {
    val best = last.best
    val sets = "${last.sets} × "
    val weight = best.weightKg ?: 0.0
    return sets + when (best.kind) {
        SetKind.WEIGHT_REPS -> "${best.reps ?: 0} @ ${NumberEntry.formatKg(weight)} kg"
        SetKind.ASSISTED -> "${best.reps ?: 0} @ ${NumberEntry.formatKg(weight)} kg assist"
        SetKind.BODYWEIGHT_REPS ->
            "${best.reps ?: 0}" + if (weight == 0.0) "" else " @ +${NumberEntry.formatKg(weight)} kg"
        SetKind.TIMED -> "${best.durationSec ?: 0} s"
    }
}

/** `3 sets · last 3 × 12 @ 32 kg`. */
fun upNextText(block: ExerciseBlock): String {
    val count = block.sets.count { it.label != WARMUP_LABEL }
    val sets = if (count == 1) "1 set" else "$count sets"
    return if (block.lastBest == null) sets else "$sets · last ${lastBestText(block.lastBest)}"
}

/** `1,930 kg`, the same in every language. */
fun volumeText(kg: Double): String = DecimalFormat("#,##0.##", DecimalFormatSymbols(Locale.ROOT))
    .apply { roundingMode = RoundingMode.HALF_UP }
    .format(kg) + " kg"

/** `3:00`. */
fun restText(seconds: Int): String = "%d:%02d".format(Locale.ROOT, seconds / 60, seconds % 60)

/** Over the clock of the pier scene. Without a [phase] nobody is resting. [hooked]: a fish is on the line. */
fun restLabel(phase: RestPhase?, hooked: Boolean = false): String = when (phase) {
    null -> "Next rest"
    RestPhase.CASTING -> "Casting"
    RestPhase.RESTING -> "Rest"
    RestPhase.SETTLING -> if (hooked) "A bite!" else "Rest"
    RestPhase.OVER -> "Rest over"
}

/** `Set 2`, or `Warm-up set`: a warm-up has no number. */
fun setName(label: String): String = if (label == WARMUP_LABEL) "Warm-up set" else "Set $label"

/** What a done set says for itself, and a shorter way to say it on a narrow screen. */
fun outcomeTexts(outcome: Outcome, water: String): List<String> = when (outcome) {
    Outcome.RECORD -> listOf("New record! Big cast into the $water", "New record! The $water")
    Outcome.BEAT -> listOf("Beat your best · cast into the $water", "Beat your best · the $water")
    Outcome.MATCHED -> listOf("Matched your best · cast into the $water", "Matched your best · the $water")
    Outcome.BELOW -> listOf("Logged · cast into the $water", "Logged · the $water")
}

/** The message under a done set: what it was, until its cast has [landed] without a fish. */
fun stripTexts(outcome: Outcome, landed: CastResult?, water: String): List<String> = when (landed) {
    null, CastResult.FISH -> outcomeTexts(outcome, water)
    CastResult.NO_BITE -> listOf("Nothing bit")
    CastResult.FISHED_OUT -> listOf("The water is fished out")
    CastResult.NOT_CAST -> listOf("Logged")
}

/** Says so when logged sets go with the exercise. */
fun removeExerciseText(name: String, loggedSets: Int): String = when (loggedSets) {
    0 -> "Remove $name from this workout?"
    1 -> "Remove $name and its logged set?"
    else -> "Remove $name and its $loggedSets logged sets?"
}

/** `Open Chest Fly, 3 sets, last 3 × 12 @ 32 kg`: the whole row, for a screen reader. */
fun openText(block: ExerciseBlock): String = "Open ${block.name}, ${upNextText(block).replace(" · ", ", ")}"

/** Asked before finishing with [count] sets left un-ticked. */
fun untickedText(count: Int): String = when (count) {
    0 -> "Every set is ticked." // the last one while the question was open
    1 -> "1 set is not ticked and will be dropped."
    else -> "$count sets are not ticked and will be dropped."
}
