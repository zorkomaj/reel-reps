package com.example.reel_reps.core.logging

data class RecordEntry(val value: Double, val perf: SetPerf, val atMs: Long)

/** The personal records of one exercise. */
data class ExerciseRecords(
    /** Highest weight in kg, for [SetKind.WEIGHT_REPS] only. At the same weight, the set with more reps. */
    val heaviest: RecordEntry?,
    /** Highest [Scoring.score]: the estimated one-rep max for [SetKind.WEIGHT_REPS]. */
    val bestScore: RecordEntry?,
    /** Most reps for each weight, added weight or assistance. */
    val bestRepsAtWeight: Map<Double, RecordEntry>,
    /** Weight × reps of one set. */
    val bestSetVolume: RecordEntry?,
    /** Weight × reps summed over one workout. The perf is that workout's best set. */
    val bestSessionVolume: RecordEntry?,
    val sessionCount: Int,
)

/** Personal records of one exercise. Warm-ups never count, and ties go to the earliest set. */
object Records {
    fun compute(sets: List<DatedSet>): ExerciseRecords {
        val normal = sets.filter { it.type == SetType.NORMAL }
        val withReps = normal.filter { (it.perf.reps ?: 0) > 0 }
        val weighted = withReps.filter { it.perf.kind == SetKind.WEIGHT_REPS && it.perf.weightKg != null }
        return ExerciseRecords(
            heaviest = weighted.sortedBy { it.atMs }
                .map { it.entry(it.perf.weightKg ?: 0.0) }
                .maxWithOrNull(compareBy<RecordEntry> { it.value }.thenBy { it.perf.reps ?: 0 }),
            bestScore = normal.map { it.entry(Scoring.score(it.perf)) }.filter { it.value > 0 }.best(),
            bestRepsAtWeight = bestRepsAtWeight(withReps),
            bestSetVolume = weighted.map { it.entry(volume(it.perf)) }.best(),
            bestSessionVolume = weighted.groupBy { it.workoutId }.values.mapNotNull(::sessionVolume).best(),
            sessionCount = normal.distinctBy { it.workoutId }.size,
        )
    }

    /**
     * The one number an exercise is known by, with the set that holds it: the estimated one-rep max,
     * the most reps, the longest hold, or the lowest assistance, since less help is harder. Between
     * equal numbers the better set counts, then the earliest.
     */
    fun bestFigure(sets: List<DatedSet>): RecordEntry? = figureTrend(sets).hardest()

    /** The best figure of each workout, as [bestFigure] understands it, oldest first. */
    fun figureTrend(sets: List<DatedSet>): List<RecordEntry> =
        sets.filter { it.type == SetType.NORMAL && it.perf.wasDone() }
            .groupBy { it.workoutId }.values
            .mapNotNull { workout -> workout.map { it.entry(figure(it.perf)) }.sortedBy { it.atMs }.hardest() }
            .sortedBy { it.atMs }

    private fun List<RecordEntry>.hardest(): RecordEntry? = maxWithOrNull(
        compareBy<RecordEntry> { if (it.perf.kind == SetKind.ASSISTED) -it.value else it.value }
            .thenBy { Scoring.score(it.perf) },
    )

    /** The time and best score of each workout, oldest first. */
    fun trend(sets: List<DatedSet>): List<Pair<Long, Double>> =
        sets.filter { it.type == SetType.NORMAL }
            .groupBy { it.workoutId }.values
            .map { workout -> workout.maxOf { it.atMs } to workout.maxOf { Scoring.score(it.perf) } }
            .sortedBy { it.first }

    private fun figure(p: SetPerf): Double = when (p.kind) {
        SetKind.WEIGHT_REPS, SetKind.TIMED -> Scoring.score(p)
        SetKind.BODYWEIGHT_REPS -> (p.reps ?: 0).toDouble()
        SetKind.ASSISTED -> p.weightKg ?: 0.0
    }

    private fun SetPerf.wasDone(): Boolean = ((if (kind == SetKind.TIMED) durationSec else reps) ?: 0) > 0

    private fun bestRepsAtWeight(withReps: List<DatedSet>): Map<Double, RecordEntry> {
        val byWeight = mutableMapOf<Double, MutableList<RecordEntry>>()
        for (set in withReps) {
            val weight = weightKey(set.perf) ?: continue
            byWeight.getOrPut(weight) { mutableListOf() } += set.entry((set.perf.reps ?: 0).toDouble())
        }
        return byWeight.mapValues { (_, entries) -> entries.best()!! }
    }

    private fun weightKey(p: SetPerf): Double? = when (p.kind) {
        SetKind.WEIGHT_REPS -> p.weightKg
        SetKind.BODYWEIGHT_REPS, SetKind.ASSISTED -> p.weightKg ?: 0.0
        SetKind.TIMED -> null
    }

    private fun sessionVolume(workout: List<DatedSet>): RecordEntry? {
        val bestSet = workout.map { it.entry(volume(it.perf)) }.best() ?: return null
        return RecordEntry(workout.sumOf { volume(it.perf) }, bestSet.perf, workout.maxOf { it.atMs })
    }

    private fun volume(p: SetPerf): Double = (p.weightKg ?: 0.0) * (p.reps ?: 0)

    private fun DatedSet.entry(value: Double) = RecordEntry(value, perf, atMs)

    /** The highest value. Sorting is stable and maxBy keeps the first, so ties go to the earliest. */
    private fun List<RecordEntry>.best(): RecordEntry? = sortedBy { it.atMs }.maxByOrNull { it.value }
}
