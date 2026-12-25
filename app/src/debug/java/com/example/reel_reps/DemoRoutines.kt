package com.example.reel_reps

private const val DAY_MS = 86_400_000L
private const val HOUR_MS = 3_600_000L

/** Sample routines, for a demo's own container only. */
internal object DemoRoutines {
    private val PUSH = listOf(
        "machine_bench_press" to 4,
        "rr_chest_fly_machine" to 3,
        "machine_shoulder_military_press" to 3,
        "rr_lateral_raise_machine" to 3,
    )
    private val PULL = listOf("rr_lat_pulldown_cable" to 4, "rr_seated_row_machine" to 3, "pullups" to 3)
    private val LEGS = listOf("rr_horizontal_leg_press_machine" to 4, "leg_extensions" to 3, "seated_leg_curl" to 3)

    /** The first routine of a fresh database file. */
    const val FIRST_ID = 1L

    /** The routines on the mockup's Today screen. */
    suspend fun pushPullLegs(container: AppContainer) {
        container.addRoutine("Push", "machine_bench_press", "rr_chest_fly_machine", "machine_shoulder_military_press")
        container.addRoutine("Pull", "rr_lat_pulldown_cable", "rr_seated_row_machine", "hammer_curls")
        container.addRoutine("Legs", "rr_horizontal_leg_press_machine", "leg_extensions", "seated_leg_curl")
    }

    /** One more than fits beside the empty workout, so that the row scrolls. */
    suspend fun pushPullLegsAndFullBody(container: AppContainer) {
        pushPullLegs(container)
        container.addRoutine("Full body", "machine_bench_press", "rr_seated_row_machine", "rr_horizontal_leg_press_machine")
    }

    /** Other routines, and a workout done with each. */
    suspend fun threeDays(container: AppContainer) {
        val ids = listOf("Push day" to PUSH, "Pull day" to PULL, "Legs" to LEGS).map { (name, exercises) ->
            container.routines.create(name).also { container.routines.setExercises(it, exercises) }
        }
        check(ids.first() == FIRST_ID)
        container.exercises.setSettingsNote("machine_bench_press", "Seat 4 · Pin 7")
        ids.asReversed().forEachIndexed { index, id ->
            container.logWorkout(id, System.currentTimeMillis() - (ids.size - index) * 2 * DAY_MS)
        }
    }

    private suspend fun AppContainer.addRoutine(name: String, vararg exerciseIds: String) =
        routines.setExercises(routines.create(name), exerciseIds.map { it to 3 })

    private suspend fun AppContainer.logWorkout(routineId: Long, startedAtMs: Long) {
        val workoutId = workouts.start(routineId, "Last time", startedAtMs)
        var atMs = startedAtMs
        for (set in workouts.get(workoutId)!!.exercises.flatMap { it.sets }) {
            atMs += HOUR_MS / 12
            workouts.updateSet(set.id, 40.0, 10, null)
            workouts.setDone(set.id, atMs)
        }
        workouts.finish(workoutId, atMs)
    }
}
