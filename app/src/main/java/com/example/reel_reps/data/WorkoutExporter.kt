package com.example.reel_reps.data

import com.example.reel_reps.core.strong.ExportExercise
import com.example.reel_reps.core.strong.ExportSet
import com.example.reel_reps.core.strong.ExportWorkout
import com.example.reel_reps.core.strong.StrongCsv
import com.example.reel_reps.core.strong.StrongLayout
import com.example.reel_reps.core.strong.exportName
import com.example.reel_reps.data.db.WorkoutExerciseWithSets
import com.example.reel_reps.data.db.WorkoutSource
import com.example.reel_reps.data.db.WorkoutStatus
import com.example.reel_reps.data.db.WorkoutWithExercises
import java.io.OutputStream
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Writes finished workouts to a file that Hevy should import, in the format of the Strong app.
 * [aliases] gives the exercise id for a Hevy title, and is asked off the main thread.
 */
class WorkoutExporter(private val workouts: WorkoutRepository, private val aliases: () -> Map<String, String>) {
    /**
     * Returns the number of workouts written: those started at [fromMs] or later, and with
     * [onlyLoggedHere] none that came from Hevy. Leaves [out] open.
     */
    suspend fun export(
        out: OutputStream,
        fromMs: Long?,
        onlyLoggedHere: Boolean,
        layout: StrongLayout = StrongLayout.SEMICOLON,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Int = withContext(Dispatchers.IO) {
        val hevyTitleById = aliases().entries.associate { (title, id) -> id to title }
        val exported = workouts.all()
            .filter { it.workout.status == WorkoutStatus.FINISHED }
            .filter { fromMs == null || it.workout.startedAtMs >= fromMs }
            .filter { !onlyLoggedHere || it.workout.source != WorkoutSource.HEVY }
            .map { it.toExport(hevyTitleById) }
            .filter { it.exercises.isNotEmpty() }
        out.write(StrongCsv.write(exported, zone, layout).encodeToByteArray())
        out.flush()
        exported.size
    }

    private fun WorkoutWithExercises.toExport(hevyTitleById: Map<String, String>) = ExportWorkout(
        name = workout.title,
        startMs = workout.startedAtMs,
        endMs = workout.endedAtMs ?: workout.startedAtMs,
        notes = workout.note,
        exercises = exercises.map { it.toExport(hevyTitleById) }.filter { it.sets.isNotEmpty() },
    )

    private fun WorkoutExerciseWithSets.toExport(hevyTitleById: Map<String, String>) = ExportExercise(
        name = exportName(exercise.id, exercise.name, hevyTitleById),
        notes = entry.note,
        sets = sets.filter { it.doneAtMs != null }.map { ExportSet(it.type, it.weightKg, it.reps, it.durationSec) },
    )
}
