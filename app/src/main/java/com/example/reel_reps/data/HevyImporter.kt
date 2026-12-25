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

/** [ANSWER] is a [Resolution], which goes before the other two. */
enum class MatchSource { ALIAS, NAME, ANSWER }

/** The exercise that a Hevy title was found to mean, and how. */
data class TitleMatch(
    val title: String,
    /** Null for a custom exercise that the import would create. */
    val exerciseId: String?,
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
    /** What will be left out, in words. For a title in [unmatchedTitles] the lost values are not known yet. */
    val warnings: List<String> = emptyList(),
    /** New workouts during another one, which may be the same one renamed. They are imported too. */
    val overlapping: List<String> = emptyList(),
)

data class ImportResult(
    val workoutsAdded: Int,
    val setsAdded: Int,
    val skipped: Int,
    /** What was left out of the workouts that were added, in the words of [ImportPreview.warnings]. */
    val warnings: List<String> = emptyList(),
)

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

    /**
     * Says what [import] would do with the same [resolutions], and writes nothing. Preview again when
     * the owner has answered: the answers decide which values are left out. Throws like [import],
     * except that a title without an answer is only listed.
     */
    suspend fun preview(
        text: String,
        zone: ZoneId,
        resolutions: Map<String, Resolution> = emptyMap(),
    ): ImportPreview = withContext(Dispatchers.Default) {
        val workouts = HevyCsv.parse(text, zone)
        val plan = plan(workouts, zone, aliases(), resolutions)
        ImportPreview(
            workouts = workouts.size,
            sets = workouts.sumOf { it.setCount },
            alreadyImported = workouts.size - plan.new.size,
            unmatchedTitles = plan.unmatchedTitles,
            matches = workouts.titles().mapNotNull { title -> plan.targets[title]?.toMatch(title) },
            warnings = plan.warnings,
            overlapping = plan.overlapping,
        )
    }

    /**
     * Adds the workouts that are not there yet. [resolutions] go by Hevy title; one for a title that
     * has a match replaces the match. Throws [HevyCsvException] if the file cannot be read, and
     * [IllegalArgumentException] if a title of a new workout has neither match nor resolution, or if
     * a resolution names an exercise that does not exist.
     */
    suspend fun import(text: String, zone: ZoneId, resolutions: Map<String, Resolution>): ImportResult =
        withContext(Dispatchers.Default) {
            val workouts = HevyCsv.parse(text, zone)
            val aliases = aliases()
            writes.addAndAwait {
                db.withTransaction {
                    val plan = plan(workouts, zone, aliases, resolutions)
                    require(plan.unmatchedTitles.isEmpty()) {
                        "Not yet known which exercise is meant by: ${plan.unmatchedTitles.joinToString()}"
                    }
                    val exerciseByTitle = exercisesFor(plan)
                    plan.new.forEach { insert(it, exerciseByTitle) }
                    ImportResult(
                        workoutsAdded = plan.new.size,
                        setsAdded = plan.new.sumOf { it.setCount },
                        skipped = workouts.size - plan.new.size,
                        warnings = plan.warnings,
                    )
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

    /** The one place that decides what an import does, for [preview] and [import] alike. */
    private suspend fun plan(
        workouts: List<HevyWorkout>,
        zone: ZoneId,
        aliases: Map<String, String>,
        resolutions: Map<String, Resolution>,
    ): Plan {
        val present = Present(db.workoutDao().spans(), zone)
        val new = workouts.filterNot(present::has)
        val library = Library(db.exerciseDao().all(), aliases)
        val targets = mutableMapOf<String, Target?>()
        for (title in new.titles() + workouts.titles()) {
            targets.getOrPut(title) {
                val planned = targets.values.filterIsInstance<Target.Create>()
                library.target(title, resolutions[title], planned)
            }
        }
        return Plan(
            new = new,
            targets = targets,
            unmatchedTitles = new.titles().filter { targets[it] == null },
            warnings = importWarnings(new) { targets[it]?.kind },
            overlapping = new.mapNotNull(present::overlap),
        )
    }

    /** The exercise of every title in a new workout. Creates the ones that are planned. */
    private suspend fun exercisesFor(plan: Plan): Map<String, ExerciseEntity> {
        val created = mutableMapOf<Target.Create, ExerciseEntity>()
        return plan.new.titles().associateWith { title ->
            when (val target = plan.targets.getValue(title)!!) {
                is Target.Existing -> target.exercise
                is Target.Create -> created.getOrPut(target) {
                    exercises.get(exercises.createCustom(target.name, target.group, target.kind))!!
                }
            }
        }
    }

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

    private class Plan(
        val new: List<HevyWorkout>,
        /** By title, for the whole file. Null for a title that nothing is known about. */
        val targets: Map<String, Target?>,
        val unmatchedTitles: List<String>,
        val warnings: List<String>,
        val overlapping: List<String>,
    )

    /** The exercise that the sets of a title go to. */
    private sealed interface Target {
        val kind: SetKind

        fun toMatch(title: String): TitleMatch

        class Existing(val exercise: ExerciseEntity, private val source: MatchSource) : Target {
            override val kind get() = exercise.kind

            override fun toMatch(title: String) = TitleMatch(title, exercise.id, exercise.name, kind, source)
        }

        data class Create(val name: String, val group: MuscleGroup, override val kind: SetKind) : Target {
            override fun toMatch(title: String) = TitleMatch(title, null, name, kind, MatchSource.ANSWER)
        }
    }

    /** Every exercise there is, custom ones included, to look Hevy's titles up in. */
    private class Library(all: List<ExerciseEntity>, private val aliases: Map<String, String>) {
        private val byId = all.associateBy { it.id }

        private val customs = all.filter { it.isCustom }

        // Of equal names the first one counts, and a bundled exercise comes before a custom one.
        private val byName = all.sortedBy { it.isCustom }.asReversed().associateBy { it.name.lowercase() }

        /** Null if there is neither an [answer] nor a match. [planned] are the exercises to be created so far. */
        fun target(title: String, answer: Resolution?, planned: List<Target.Create>): Target? = when (answer) {
            null -> match(title)
            is Resolution.UseExisting -> Target.Existing(
                requireNotNull(byId[answer.exerciseId]) {
                    "There is no exercise ${answer.exerciseId} to use for \"$title\""
                },
                MatchSource.ANSWER,
            )
            is Resolution.CreateCustom -> custom(title, answer, planned)
        }

        private fun match(title: String): Target? =
            byId[aliases[title]]?.let { Target.Existing(it, MatchSource.ALIAS) }
                ?: byName[title.lowercase()]?.let { Target.Existing(it, MatchSource.NAME) }

        /** A custom exercise that is already exactly what is wanted is used again, also a planned one. */
        private fun custom(title: String, wanted: Resolution.CreateCustom, planned: List<Target.Create>): Target {
            val existing = customs.firstOrNull {
                it.name.equals(title, ignoreCase = true) && it.grp == wanted.group && it.kind == wanted.kind
            }
            return existing?.let { Target.Existing(it, MatchSource.ANSWER) }
                ?: planned.firstOrNull {
                    it.name.equals(title, ignoreCase = true) && it.group == wanted.group && it.kind == wanted.kind
                }
                ?: Target.Create(title, wanted.group, wanted.kind)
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
