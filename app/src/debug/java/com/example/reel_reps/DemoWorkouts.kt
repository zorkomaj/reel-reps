package com.example.reel_reps

import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.core.logging.SetPerf
import com.example.reel_reps.core.logging.SetType
import kotlinx.coroutines.flow.first

private const val DAY_MS = 86_400_000L

/** 24:10, the time on the mockup's workout. */
private const val ELAPSED_MS = (24 * 60 + 10) * 1_000L

private const val MOCKUP_REST_SEC = 90

/** Sample workouts in progress, for a demo's own container only. */
internal object DemoWorkouts {
    private const val CHEST_PRESS = "machine_bench_press"
    private const val CHEST_FLY = "rr_chest_fly_machine"
    private const val PULL_UPS = "pullups"
    private const val ASSISTED_DIP = "rr_assisted_dip_machine"
    private const val PLANK = "plank"

    /** The mockup's own sample: UI spec 6.2. */
    suspend fun pushDay(container: AppContainer) {
        val pushdown = container.exercises.createCustom("Triceps Rope Pushdown", MuscleGroup.ARMS, SetKind.WEIGHT_REPS)
        val lastTime = listOf(CHEST_PRESS to kg(45.0, 10), CHEST_FLY to kg(32.0, 12), pushdown to kg(20.0, 12))
        container.logPastWorkout(lastTime.map { (id, perf) -> id to List(3) { SetType.NORMAL to perf } })
        container.exercises.setSettingsNote(CHEST_PRESS, "Seat 4 · Pin 7")
        container.exercises.setRestSec(CHEST_PRESS, MOCKUP_REST_SEC)
        container.startWorkout("Push day", lastTime.map { it.first })
    }

    /** The same after its first set, which beat the last one, with the rest nearly at the mockup's 0:17. */
    suspend fun pushDayResting(container: AppContainer) {
        pushDay(container)
        val exercise = container.workouts.observeInProgress().first()!!.exercises.first()
        val set = exercise.sets.first()
        val tickedAtMs = System.currentTimeMillis() - (MOCKUP_REST_SEC - 25) * 1_000L
        container.workouts.updateSet(set.id, 45.0, 11, null)
        container.workouts.setDone(set.id, tickedAtMs)
        val timer = container.restTimer
        container.workoutWrites.addAndAwait { timer.start(MOCKUP_REST_SEC, exercise.entry.id, set.id, tickedAtMs) }
    }

    /** The same with every set done, the first one like in the mockup's rest, and finished. */
    suspend fun pushDayFinished(container: AppContainer) {
        pushDay(container)
        val workout = container.workouts.observeInProgress().first()!!
        val now = System.currentTimeMillis()
        val sets = workout.exercises.flatMap { it.sets }
        container.workouts.updateSet(sets.first().id, 45.0, 11, null)
        for (set in sets) container.workouts.setDone(set.id, now)
        container.workouts.finish(workout.workout.id, now)
    }

    /** One exercise of every kind the mockup does not show. A warm-up and a few sets are ticked. */
    suspend fun otherKinds(container: AppContainer) {
        val pullUps = listOf(
            SetType.WARMUP to SetPerf(SetKind.BODYWEIGHT_REPS, reps = 5),
            SetType.NORMAL to SetPerf(SetKind.BODYWEIGHT_REPS, weightKg = 5.0, reps = 10),
            SetType.NORMAL to SetPerf(SetKind.BODYWEIGHT_REPS, reps = 10),
        )
        val dips = List(2) { SetType.NORMAL to SetPerf(SetKind.ASSISTED, weightKg = 25.0, reps = 8) }
        val plank = List(2) { SetType.NORMAL to SetPerf(SetKind.TIMED, durationSec = 40) }
        container.logPastWorkout(listOf(PULL_UPS to pullUps, ASSISTED_DIP to dips, PLANK to plank))

        val workoutId = container.startWorkout("Mixed day", listOf(PULL_UPS, ASSISTED_DIP, PLANK))
        val workouts = container.workouts
        val now = System.currentTimeMillis()
        workouts.addSet(workouts.get(workoutId)!!.exercises.first().entry.id, SetType.WARMUP, now)
        val (bodyweight, assisted, timed) = workouts.get(workoutId)!!.exercises.map { it.sets }
        for (set in bodyweight.take(2) + assisted.take(1) + timed.take(1)) workouts.setDone(set.id, now)
    }

    private fun kg(weightKg: Double, reps: Int) = SetPerf(SetKind.WEIGHT_REPS, weightKg, reps)

    /** One session only: with three, an extra rep would be a record instead of the mockup's "beat". */
    private suspend fun AppContainer.logPastWorkout(exercises: List<Pair<String, List<Pair<SetType, SetPerf>>>>) {
        val endedAtMs = System.currentTimeMillis() - 2 * DAY_MS
        val workoutId = workouts.start(routineId = null, "Last time", endedAtMs - ELAPSED_MS)
        for ((exerciseId, sets) in exercises) {
            val entryId = workouts.addExercise(workoutId, exerciseId, endedAtMs)
            workouts.get(workoutId)!!.exercises.single { it.entry.id == entryId }.sets.forEach { workouts.removeSet(it.id) }
            for ((type, perf) in sets) {
                val setId = workouts.addSet(entryId, type, endedAtMs)
                workouts.updateSet(setId, perf.weightKg, perf.reps, perf.durationSec)
                workouts.setDone(setId, endedAtMs)
            }
        }
        workouts.finish(workoutId, endedAtMs)
    }

    private suspend fun AppContainer.startWorkout(title: String, exerciseIds: List<String>): Long {
        val startedAtMs = System.currentTimeMillis() - ELAPSED_MS
        val workoutId = workouts.start(routineId = null, title, startedAtMs)
        for (id in exerciseIds) workouts.addExercise(workoutId, id, startedAtMs)
        return workoutId
    }
}
