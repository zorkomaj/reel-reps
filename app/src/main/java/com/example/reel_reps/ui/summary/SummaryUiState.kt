package com.example.reel_reps.ui.summary

import com.example.reel_reps.core.game.CastResult
import com.example.reel_reps.core.game.CastSource
import com.example.reel_reps.core.game.CastState
import com.example.reel_reps.core.game.GameConfig
import com.example.reel_reps.core.game.Water
import com.example.reel_reps.core.game.Weeks
import com.example.reel_reps.core.logging.Outcome
import com.example.reel_reps.core.logging.Scoring
import com.example.reel_reps.core.logging.SetType
import com.example.reel_reps.core.roster.Species
import com.example.reel_reps.data.db.GameCastEntity
import com.example.reel_reps.data.db.WorkoutSummary
import com.example.reel_reps.data.db.WorkoutWithExercises
import com.example.reel_reps.data.game.RevealedFish
import com.example.reel_reps.data.game.WaterOverview
import com.example.reel_reps.ui.history.HistoryRow
import com.example.reel_reps.ui.history.historyRow
import com.example.reel_reps.ui.journal.cmText
import com.example.reel_reps.ui.records.setText
import com.example.reel_reps.ui.workout.LastBest
import com.example.reel_reps.ui.workout.lastBestText
import com.example.reel_reps.ui.workout.perf
import java.time.ZoneId

sealed interface SummaryUiState {
    /** The workout was deleted, or a restored backup does not have it. */
    data object Gone : SummaryUiState

    /** [brought] is null until the game has answered, which takes longer than the figures. */
    data class Finished(
        val figures: HistoryRow,
        val lifted: List<LiftedRow>,
        val brought: Brought?,
    ) : SummaryUiState
}

/** An exercise with its working sets: `3 × 10 @ 45 kg`. */
data class LiftedRow(val id: Long, val name: String, val sets: String)

/** A set that beat the owner's best, or was a record: `45 kg × 11`, as in the records. */
data class BestRow(val setId: Long, val exercise: String, val value: String)

data class CatchRow(
    val catchId: Long,
    val species: Species,
    val length: String,
    /** The first of its species. */
    val isNew: Boolean,
    val shiny: Boolean,
    val trophy: Boolean,
)

data class WeeksRow(val water: Water, val weeks: Int)

/** What the game made of the workout. */
data class Brought(
    /** Whether any set of the workout was a cast. Without one, the rest has nothing to say. */
    val hasCasts: Boolean,
    val records: List<BestRow>,
    val beaten: List<BestRow>,
    /** How many sets matched the owner's best. */
    val matched: Int,
    /** Only those whose reveal was closed, in the order they were landed. */
    val catches: List<CatchRow>,
    /** Below the [catches], or in their place. */
    val catchNote: String?,
    /** The waters in which this workout made the week count. */
    val weeks: List<WeeksRow>,
)

fun finishedUiState(summary: WorkoutSummary, workout: WorkoutWithExercises, brought: Brought?, zone: ZoneId) =
    SummaryUiState.Finished(historyRow(summary, zone), liftedRows(workout), brought)

/** Without the exercises that had nothing but warm-ups. */
internal fun liftedRows(workout: WorkoutWithExercises): List<LiftedRow> = workout.exercises.mapNotNull { item ->
    val sets = item.sets.filter { it.doneAtMs != null && it.type == SetType.NORMAL }.map { it.perf(item.exercise.kind) }
    sets.maxByOrNull(Scoring::score)?.let { best ->
        LiftedRow(item.entry.id, item.exercise.name, lastBestText(LastBest(sets.size, best)))
    }
}

/** [weekCasts]: those of this workout and of the others around it. [today] is an epoch day. */
internal fun brought(
    workout: WorkoutWithExercises,
    weekCasts: List<GameCastEntity>,
    catches: List<RevealedFish>,
    waters: List<WaterOverview>,
    today: Long,
): Brought {
    val casts = weekCasts.filter { it.workoutId == workout.workout.id && it.state != CastState.WITHDRAWN }
    val (seen, unseen) = catches.partition { it.catch.seen }
    return Brought(
        hasCasts = casts.isNotEmpty(),
        records = bestRows(workout, casts, Outcome.RECORD),
        beaten = bestRows(workout, casts, Outcome.BEAT),
        matched = casts.count { it.outcome == Outcome.MATCHED },
        catches = seen.map(::catchRow),
        catchNote = catchNote(casts, shown = seen.size, unseen = unseen.size),
        weeks = weeksRows(weekCasts, workout.workout.id, waters, today),
    )
}

/** In the order of the workout. */
private fun bestRows(workout: WorkoutWithExercises, casts: List<GameCastEntity>, outcome: Outcome): List<BestRow> {
    val setIds = casts.filter { it.outcome == outcome }.mapNotNullTo(mutableSetOf()) { it.setId }
    return workout.exercises.flatMap { item ->
        item.sets.filter { it.id in setIds }
            .map { BestRow(it.id, item.exercise.name, setText(it.perf(item.exercise.kind))) }
    }
}

private fun catchRow(fish: RevealedFish) = CatchRow(
    catchId = fish.catch.id,
    species = fish.species,
    length = cmText(fish.catch.lengthMm),
    isNew = fish.catch.bestBeforeMm == null,
    shiny = fish.catch.shiny,
    trophy = fish.catch.trophy,
)

/** What there is to say besides the [shown] catches. Those [unseen] are told of, but not what they are. */
internal fun catchNote(casts: List<GameCastEntity>, shown: Int, unseen: Int): String? {
    val noBites = casts.count { it.result == CastResult.NO_BITE }
    return when {
        unseen > 0 && shown > 0 -> "$unseen more still on the line"
        unseen > 0 || casts.any { it.state == CastState.WAITING } -> "Something is still on the line"
        shown > 0 -> null
        casts.isEmpty() -> null
        casts.any { it.result == CastResult.FISH } -> "The journal does not know this animal"
        noBites == 1 -> "1 cast, and nothing bit this time"
        noBites > 1 -> "$noBites casts, and nothing bit this time"
        else -> "The water is fished out for today"
    }
}

/**
 * A water's week counts from its [GameConfig.weekSets]th working set on. It grew here if that set was one
 * of this workout. Of an earlier week nothing is said, because [waters] only tells how it is now.
 */
internal fun weeksRows(
    weekCasts: List<GameCastEntity>,
    workoutId: Long,
    waters: List<WaterOverview>,
    today: Long,
    config: GameConfig = GameConfig.Default,
): List<WeeksRow> {
    val byWater = weekCasts
        .filter { it.source == CastSource.SET && it.state != CastState.WITHDRAWN && Weeks.of(it.epochDay) == Weeks.of(today) }
        .groupBy { it.water }
    return waters.filter { it.weeksKeptUp > 0 }.mapNotNull { water ->
        val deciding = byWater[water.water]?.sortedBy { it.serial }?.getOrNull(config.weekSets - 1)
        if (deciding?.workoutId == workoutId) WeeksRow(water.water, water.weeksKeptUp) else null
    }
}

internal fun matchedText(count: Int): String = when (count) {
    0 -> "Nothing beaten this time"
    1 -> "1 set matched your best"
    else -> "$count sets matched your best"
}

internal fun weeksText(weeks: Int): String = if (weeks == 1) "1 week" else "$weeks weeks"
