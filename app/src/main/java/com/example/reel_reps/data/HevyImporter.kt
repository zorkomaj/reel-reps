package com.example.reel_reps.data

import androidx.room.withTransaction
import com.example.reel_reps.core.hevy.HevyCsv
import com.example.reel_reps.core.hevy.HevyCsvException
import com.example.reel_reps.core.hevy.HevyExercise
import com.example.reel_reps.core.hevy.HevyMeasurements
import com.example.reel_reps.core.hevy.HevySet
import com.example.reel_reps.core.hevy.HevyWorkout
import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.data.db.AppDatabase
import com.example.reel_reps.data.db.ExerciseEntity
import com.example.reel_reps.data.db.SetEntryEntity
import com.example.reel_reps.data.db.WorkoutEntity
import com.example.reel_reps.data.db.WorkoutExerciseEntity
import com.example.reel_reps.data.db.WorkoutSource
import com.example.reel_reps.data.db.WorkoutSpan
import com.example.reel_reps.data.db.WorkoutStatus
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class MatchSource { ALIAS, NAME }

/** The exercise that a Hevy title was found to mean, and how. */
data class TitleMatch(
    val title: String,
    val exerciseId: String,
    val exerciseName: String,
    /** Decides which values of a set are stored. */
    val kind: SetKind,
    val source: MatchSource,
)

/**
 * What an import would do. [workouts] and [sets] count the whole file, [alreadyImported] the
 * workouts of it that are here already and would be skipped. [unmatchedTitles], [warnings] and
 * [overlapping] leave those out: about them there is nothing to decide.
 */
data class ImportPreview(
    val workouts: Int,
    val sets: Int,
    val alreadyImported: Int,
    /** Titles that need a [Resolution] before the file can be imported. */
    val unmatchedTitles: List<String>,
    val matches: List<TitleMatch> = emptyList(),
    /** What will be left out, in words. Says nothing yet of values an unmatched title may lose. */
    val warnings: List<String> = emptyList(),
    /** New workouts during another one, which may be the same one renamed. They are imported too. */
    val overlapping: List<String> = emptyList(),
)

data class ImportResult(val workoutsAdded: Int, val setsAdded: Int, val skipped: Int)

/** [leftOut] counts negative values. */
data class MeasurementsImportResult(val stored: Int, val leftOut: Int)

/** The owner's answer to what a Hevy title means. */
sealed interface Resolution {
    data class UseExisting(val exerciseId: String) : Resolution

    /** Named like the Hevy title. A custom exercise that is already exactly this is used again. */
    data class CreateCustom(val group: MuscleGroup, val kind: SetKind) : Resolution
}

/**
 * Copies Hevy's exports into the database: all of a file or, on any error, nothing of it. Writing
 * takes its turn in [writes], after every change to the workout in progress asked for before it.
 * [aliases] gives the exercise id for a Hevy title, and is asked off the main thread.
 */
class HevyImporter(
    private val db: AppDatabase,
    private val writes: WriteQueue,
    private val aliases: () -> Map<String, String>,
) {
    private val exercises = ExerciseRepository(db)

    /** Writes nothing. Throws [HevyCsvException] if the file cannot be read. */
    suspend fun preview(text: String, zone: ZoneId): ImportPreview = withContext(Dispatchers.Default) {
        val workouts = HevyCsv.parse(text, zone)
        val library = Library(db.exerciseDao().all(), aliases())
        val present = Present(db.workoutDao().spans(), zone)
        val new = workouts.filterNot(present::has)
        ImportPreview(
            workouts = workouts.size,
            sets = workouts.sumOf { it.setCount },
            alreadyImported = workouts.size - new.size,
            unmatchedTitles = new.titles().filter { library.match(it) == null },
            matches = workouts.titles().mapNotNull(library::match),
            warnings = importWarnings(new) { library.match(it)?.kind },
            overlapping = new.mapNotNull(present::overlap),
        )
    }

    /**
     * Adds the workouts that are not there yet. [resolutions] go by Hevy title; one for a title that
     * has a match replaces the match. Throws [HevyCsvException] if the file cannot be read, and
     * [IllegalArgumentException] if a title of a new workout has neither match nor resolution.
     */
    suspend fun import(text: String, zone: ZoneId, resolutions: Map<String, Resolution>): ImportResult =
        withContext(Dispatchers.Default) {
            val workouts = HevyCsv.parse(text, zone)
            val aliases = aliases()
            writes.addAndAwait {
                db.withTransaction {
                    val present = Present(db.workoutDao().spans(), zone)
                    val new = workouts.filterNot(present::has)
                    val exerciseByTitle = resolve(new.titles(), aliases, resolutions)
                    new.forEach { insert(it, exerciseByTitle) }
                    ImportResult(new.size, new.sumOf { it.setCount }, skipped = workouts.size - new.size)
                }
            }
        }

    /** A value that is already there for its time is replaced. Negative ones are left out. */
    suspend fun importMeasurements(text: String, zone: ZoneId): MeasurementsImportResult =
        withContext(Dispatchers.Default) {
            val (rows, negative) = HevyMeasurements.parse(text, zone).partition { it.value >= 0 }
            writes.addAndAwait {
                db.withTransaction { rows.forEach { db.measurementDao().upsert(it.atMs, it.metric, it.value) } }
            }
            MeasurementsImportResult(stored = rows.size, leftOut = negative.size)
        }

    private suspend fun resolve(
        titles: List<String>,
        aliases: Map<String, String>,
        resolutions: Map<String, Resolution>,
    ): Map<String, ExerciseEntity> {
        val library = Library(db.exerciseDao().all(), aliases)
        val found = titles.associateWith { title ->
            when (val resolution = resolutions[title]) {
                null -> library.match(title)?.let { library.byId[it.exerciseId] }
                is Resolution.UseExisting -> requireNotNull(library.byId[resolution.exerciseId]) {
                    "There is no exercise ${resolution.exerciseId} to use for \"$title\""
                }
                is Resolution.CreateCustom -> null
            }
        }
        val missing = found.filter { (title, exercise) -> exercise == null && title !in resolutions }.keys
        require(missing.isEmpty()) { "Not yet known which exercise is meant by: ${missing.joinToString()}" }

        val customs = library.customs.toMutableList()
        return found.mapValues { (title, exercise) ->
            exercise ?: customLike(title, resolutions.getValue(title) as Resolution.CreateCustom, customs)
        }
    }

    /** One of [customs] that is exactly what is wanted, or else a new one, which is added to them. */
    private suspend fun customLike(
        title: String,
        wanted: Resolution.CreateCustom,
        customs: MutableList<ExerciseEntity>,
    ): ExerciseEntity = customs.firstOrNull {
        it.name.equals(title, ignoreCase = true) && it.grp == wanted.group && it.kind == wanted.kind
    } ?: exercises.get(exercises.createCustom(title, wanted.group, wanted.kind))!!.also { customs += it }

    private suspend fun insert(workout: HevyWorkout, exerciseByTitle: Map<String, ExerciseEntity>) {
        val workoutId = db.workoutDao().insert(
            WorkoutEntity(
                title = workout.title,
                startedAtMs = workout.startMs,
                endedAtMs = workout.endMs,
                note = workout.description,
                status = WorkoutStatus.FINISHED,
                source = WorkoutSource.HEVY,
                importKey = workout.importKey,
            ),
        )
        workout.exercises.forEachIndexed { index, item ->
            val exercise = exerciseByTitle.getValue(item.title)
            val entryId = db.workoutDao().insertExercise(
                WorkoutExerciseEntity(
                    workoutId = workoutId,
                    exerciseId = exercise.id,
                    position = index,
                    note = item.notes,
                ),
            )
            db.workoutDao().insertSets(
                item.sets.mapIndexed { setIndex, set -> set.toEntity(entryId, setIndex, exercise.kind, workout.endMs) },
            )
        }
    }

    private fun HevySet.toEntity(entryId: Long, position: Int, kind: SetKind, doneAtMs: Long): SetEntryEntity {
        val perf = perf(kind)
        return SetEntryEntity(
            workoutExerciseId = entryId,
            position = position,
            type = type,
            weightKg = perf.weightKg,
            reps = perf.reps,
            durationSec = perf.durationSec,
            doneAtMs = doneAtMs,
        )
    }

    private val HevyWorkout.setCount get() = exercises.sumOf { it.sets.size }

    private fun List<HevyWorkout>.titles(): List<String> =
        flatMap { it.exercises }.map(HevyExercise::title).distinct()

    /** Every exercise there is, custom ones included, to look Hevy's titles up in. */
    private class Library(all: List<ExerciseEntity>, private val aliases: Map<String, String>) {
        val byId = all.associateBy { it.id }

        val customs = all.filter { it.isCustom }

        // Of equal names the first one counts, and a bundled exercise comes before a custom one.
        private val byName = all.sortedBy { it.isCustom }.asReversed().associateBy { it.name.lowercase() }

        fun match(title: String): TitleMatch? {
            byId[aliases[title]]?.let { return TitleMatch(title, it.id, it.name, it.kind, MatchSource.ALIAS) }
            return byName[title.lowercase()]?.let { TitleMatch(title, it.id, it.name, it.kind, MatchSource.NAME) }
        }
    }

    /** The workouts in the database, to find those of a file among them. */
    private class Present(private val spans: List<WorkoutSpan>, private val zone: ZoneId) {
        private val keys = spans.mapNotNull { it.importKey }.toSet()
        private val starts = spans.map { it.title.comparable() to it.startMinute() }.toSet()

        /**
         * The key finds an import again under any time zone. The title and minute find a workout that
         * was logged here, exported, and comes back from Hevy, which has no seconds.
         */
        fun has(workout: HevyWorkout): Boolean =
            workout.importKey in keys || (workout.title.comparable() to workout.startLocal) in starts

        /** Names [workout], and the one here that it starts together with or during, if there is one. */
        fun overlap(workout: HevyWorkout): String? = spans.firstOrNull { span ->
            span.startMinute() == workout.startLocal ||
                workout.startMs >= span.startedAtMs && workout.startMs < (span.endedAtMs ?: span.startedAtMs)
        }?.let {
            "${workoutName(workout.title, workout.startLocal)}: overlaps ${workoutName(it.title, it.startMinute())}"
        }

        private fun WorkoutSpan.startMinute(): LocalDateTime =
            Instant.ofEpochMilli(startedAtMs).atZone(zone).toLocalDateTime().truncatedTo(ChronoUnit.MINUTES)

        private fun String.comparable() = trim().lowercase()
    }

    private companion object {
        val KEY_DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm", Locale.ROOT)

        /** The start as the file has it, so that a change of time zone does not make it another workout. */
        val HevyWorkout.importKey get() = "hevy:$title|${KEY_DATE.format(startLocal)}"
    }
}
