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
import com.example.reel_reps.data.db.WorkoutStatus
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class MatchSource { ALIAS, NAME }

/** The exercise that a Hevy title was found to mean, and how. */
data class TitleMatch(val title: String, val exerciseId: String, val exerciseName: String, val source: MatchSource)

/**
 * What an import would do. [workouts] and [sets] count the whole file, [alreadyImported] the
 * workouts of it that would be skipped. [unmatchedTitles] and [warnings] leave the skipped workouts
 * out: about those there is nothing to decide.
 */
data class ImportPreview(
    val workouts: Int,
    val sets: Int,
    val alreadyImported: Int,
    /** Titles that need a [Resolution] before the file can be imported. */
    val unmatchedTitles: List<String>,
    val matches: List<TitleMatch> = emptyList(),
    /** One line for each set with a value that will be left out. */
    val warnings: List<String> = emptyList(),
)

data class ImportResult(val workoutsAdded: Int, val setsAdded: Int, val skipped: Int)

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
        val imported = db.workoutDao().importKeys().toSet()
        val new = workouts.filter { it.importKey !in imported }
        ImportPreview(
            workouts = workouts.size,
            sets = workouts.sumOf { it.setCount },
            alreadyImported = workouts.size - new.size,
            unmatchedTitles = new.titles().filter { library.match(it) == null },
            matches = workouts.titles().mapNotNull(library::match),
            warnings = new.flatMap { it.warnings(zone) },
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
                    val imported = db.workoutDao().importKeys().toSet()
                    val new = workouts.filter { it.importKey !in imported }
                    val exerciseByTitle = resolve(new.titles(), aliases, resolutions)
                    new.forEach { insert(it, exerciseByTitle) }
                    ImportResult(new.size, new.sumOf { it.setCount }, skipped = workouts.size - new.size)
                }
            }
        }

    /** Returns the number of values in the file. One that is already there for its time is replaced. */
    suspend fun importMeasurements(text: String, zone: ZoneId): Int = withContext(Dispatchers.Default) {
        val rows = HevyMeasurements.parse(text, zone)
        writes.addAndAwait {
            db.withTransaction { rows.forEach { db.measurementDao().upsert(it.atMs, it.metric, it.value) } }
        }
        rows.size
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
                is Resolution.CreateCustom -> library.customLike(title, resolution) ?: create(title, resolution)
            }
        }
        val missing = found.filterValues { it == null }.keys
        require(missing.isEmpty()) { "Not yet known which exercise is meant by: ${missing.joinToString()}" }
        return found.mapValues { (_, exercise) -> exercise!! }
    }

    private suspend fun create(title: String, wanted: Resolution.CreateCustom): ExerciseEntity =
        exercises.get(exercises.createCustom(title, wanted.group, wanted.kind))!!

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

    /** Keeps the values that the kind uses, and of those only the ones that make sense. */
    private fun HevySet.toEntity(entryId: Long, position: Int, kind: SetKind, doneAtMs: Long): SetEntryEntity {
        val timed = kind == SetKind.TIMED
        return SetEntryEntity(
            workoutExerciseId = entryId,
            position = position,
            type = type,
            weightKg = weightKg?.takeIf { !timed && it >= 0 },
            reps = reps?.takeIf { !timed && it >= 0 },
            durationSec = durationSec?.takeIf { timed && it >= 0 },
            doneAtMs = doneAtMs,
        )
    }

    private fun HevyWorkout.warnings(zone: ZoneId): List<String> {
        val start = WARNING_DATE.format(Instant.ofEpochMilli(startMs).atZone(zone))
        return exercises.flatMap { exercise ->
            exercise.sets.mapIndexedNotNull { index, set ->
                val negative = set.negativeValues()
                if (negative.isEmpty()) return@mapIndexedNotNull null
                "$title, $start, ${exercise.title}, set ${index + 1}: negative ${negative.joinToString()} left out"
            }
        }
    }

    private fun HevySet.negativeValues(): List<String> = listOfNotNull(
        "weight".takeIf { (weightKg ?: 0.0) < 0 },
        "reps".takeIf { (reps ?: 0) < 0 },
        "duration".takeIf { (durationSec ?: 0) < 0 },
        "distance".takeIf { (distanceKm ?: 0.0) < 0 },
    )

    private val HevyWorkout.importKey get() = "hevy:$title|$startMs"

    private val HevyWorkout.setCount get() = exercises.sumOf { it.sets.size }

    private fun List<HevyWorkout>.titles(): List<String> =
        flatMap { it.exercises }.map(HevyExercise::title).distinct()

    /** Every exercise there is, custom ones included, to look Hevy's titles up in. */
    private class Library(all: List<ExerciseEntity>, private val aliases: Map<String, String>) {
        val byId = all.associateBy { it.id }

        private val customs = all.filter { it.isCustom }

        // Of equal names the first one counts, and a bundled exercise comes before a custom one.
        private val byName = all.sortedBy { it.isCustom }.asReversed().associateBy { it.name.lowercase() }

        fun match(title: String): TitleMatch? {
            byId[aliases[title]]?.let { return TitleMatch(title, it.id, it.name, MatchSource.ALIAS) }
            return byName[title.lowercase()]?.let { TitleMatch(title, it.id, it.name, MatchSource.NAME) }
        }

        fun customLike(title: String, wanted: Resolution.CreateCustom): ExerciseEntity? = customs.firstOrNull {
            it.name.equals(title, ignoreCase = true) && it.grp == wanted.group && it.kind == wanted.kind
        }
    }

    private companion object {
        val WARNING_DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM uuuu HH:mm", Locale.ENGLISH)
    }
}
