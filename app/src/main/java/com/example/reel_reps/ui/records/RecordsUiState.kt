package com.example.reel_reps.ui.records

import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.DatedSet
import com.example.reel_reps.core.logging.ExerciseRecords
import com.example.reel_reps.core.logging.RecordEntry
import com.example.reel_reps.core.logging.Records
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.data.db.ExerciseEntity
import com.example.reel_reps.ui.pixel.PixelMap
import com.example.reel_reps.ui.workout.volumeText
import java.time.ZoneId

/** The most workouts a chart shows, so that its steps stay wide enough to be seen. */
private const val CARD_WORKOUTS = 12
private const val PAGE_WORKOUTS = 36
const val PAGE_CHART_WIDTH = 180
const val PAGE_CHART_HEIGHT = 60

/** A small heading with what stands below it. */
data class Caption(val label: String, val text: String)

data class RecordCard(
    val exerciseId: String,
    val name: String,
    val group: MuscleGroup,
    val figureLabel: String,
    val figure: Figure,
    val chart: PixelMap,
    /** Where the chart starts: `40 kg in May`. */
    val since: String?,
    /** The heaviest weight, or what comes nearest to it. Null for holds and plain bodyweight. */
    val heaviest: Caption?,
    val bestSet: String,
)

data class RecordsUiState(
    val filter: MuscleGroup?,
    val cards: List<RecordCard>,
    /** No exercise of any group has a record. */
    val nothingLogged: Boolean,
)

/** One record on an exercise's page. */
data class Fact(val label: String, val value: String, val set: String?, val date: String)

data class RepsAtWeight(val weight: String, val reps: String, val date: String)

data class ExerciseRecordsUiState(
    val name: String,
    /** Null when no workout with the exercise is left. */
    val card: RecordCard?,
    val facts: List<Fact> = emptyList(),
    /** Heaviest first, and one for each weight as it is shown. */
    val repsAtWeights: List<RepsAtWeight> = emptyList(),
)

/** Null for an exercise of which only warm-ups were ever done. */
fun recordCard(exercise: ExerciseEntity, sets: List<DatedSet>, nowMs: Long, zone: ZoneId): RecordCard? =
    recordCard(exercise, sets, Records.compute(sets), nowMs, zone, CARD_WORKOUTS, TrendArt.WIDTH, TrendArt.HEIGHT)

private fun recordCard(
    exercise: ExerciseEntity,
    sets: List<DatedSet>,
    records: ExerciseRecords,
    nowMs: Long,
    zone: ZoneId,
    maxWorkouts: Int,
    chartWidth: Int,
    chartHeight: Int,
): RecordCard? {
    val best = Records.bestFigure(sets) ?: return null
    val shown = Records.figureTrend(sets).takeLast(maxWorkouts)
    return RecordCard(
        exerciseId = exercise.id,
        name = exercise.name,
        group = exercise.grp,
        figureLabel = figureLabel(exercise.kind),
        figure = figureOf(exercise.kind, best.value),
        chart = TrendArt.chart(chartSteps(exercise.kind, shown.map { it.value }), chartWidth, chartHeight),
        since = shown.firstOrNull()?.let { "${figureOf(exercise.kind, it.value)} in ${monthText(it.atMs, nowMs, zone)}" },
        heaviest = heaviest(exercise.kind, records, best)?.let { (label, entry) -> Caption(label, setText(entry.perf)) },
        bestSet = setText((records.bestScore ?: best).perf),
    )
}

/** How high the chart stands for each of [figures]. Less assistance is harder, so there it is turned upside down. */
internal fun chartSteps(kind: SetKind, figures: List<Double>): List<Double> {
    if (kind != SetKind.ASSISTED || figures.isEmpty()) return figures
    val ends = figures.min() + figures.max()
    return figures.map { ends - it }
}

private fun heaviest(kind: SetKind, records: ExerciseRecords, best: RecordEntry): Pair<String, RecordEntry>? =
    when (kind) {
        SetKind.WEIGHT_REPS -> records.heaviest?.let { "Heaviest" to it }
        SetKind.BODYWEIGHT_REPS -> records.bestRepsAtWeight.maxByOrNull { it.key }
            ?.takeIf { it.key > 0 }
            ?.let { "Most added" to it.value }
        SetKind.ASSISTED -> "Least assist" to best
        SetKind.TIMED -> null
    }

/** The most recently trained exercise first. */
fun recordCards(history: List<Pair<ExerciseEntity, List<DatedSet>>>, nowMs: Long, zone: ZoneId): List<RecordCard> =
    history
        .sortedWith(
            compareByDescending<Pair<ExerciseEntity, List<DatedSet>>> { (_, sets) -> sets.maxOfOrNull { it.atMs } ?: 0L }
                .thenBy { (exercise, _) -> exercise.name },
        )
        .mapNotNull { (exercise, sets) -> recordCard(exercise, sets, nowMs, zone) }

fun recordsUiState(all: List<RecordCard>, filter: MuscleGroup?) = RecordsUiState(
    filter = filter,
    cards = if (filter == null) all else all.filter { it.group == filter },
    nothingLogged = all.isEmpty(),
)

fun exerciseRecordsUiState(
    exercise: ExerciseEntity,
    sets: List<DatedSet>,
    nowMs: Long,
    zone: ZoneId,
): ExerciseRecordsUiState {
    val kind = exercise.kind
    val records = Records.compute(sets)
    val best = Records.bestFigure(sets)
    val card = recordCard(exercise, sets, records, nowMs, zone, PAGE_WORKOUTS, PAGE_CHART_WIDTH, PAGE_CHART_HEIGHT)
    if (best == null || card == null) return ExerciseRecordsUiState(exercise.name, card = null)

    fun fact(label: String, entry: RecordEntry, value: String, set: String? = null) =
        Fact(label, value, set, dateText(entry.atMs, zone))
    return ExerciseRecordsUiState(
        name = exercise.name,
        card = card,
        facts = listOfNotNull(
            fact(card.figureLabel, best, "${card.figure}", setText(best.perf).takeIf { kind == SetKind.ASSISTED }),
            // The least assistance is the figure itself.
            heaviest(kind, records, best)?.takeIf { kind != SetKind.ASSISTED }?.let { (label, entry) -> fact(label, entry, setText(entry.perf)) },
            // The best hold is the longest one, which is there already.
            records.bestScore?.takeIf { kind != SetKind.TIMED }?.let { fact("Best set", it, setText(it.perf)) },
            records.bestSetVolume?.let { fact("Best set volume", it, volumeText(it.value), setText(it.perf)) },
            records.bestSessionVolume?.let { fact("Best session volume", it, volumeText(it.value)) },
        ),
        // Imported weights have more decimals than are shown.
        repsAtWeights = records.bestRepsAtWeight.entries.sortedByDescending { it.key }
            .groupBy({ weightText(kind, it.key) }, { it.value })
            .map { (weight, entries) ->
                val most = entries.sortedBy { it.atMs }.maxBy { it.value }
                RepsAtWeight(weight, repsText(most.value.toInt()), dateText(most.atMs, zone))
            },
    )
}
