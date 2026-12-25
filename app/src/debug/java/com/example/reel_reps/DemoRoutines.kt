package com.example.reel_reps

/** The routines on the mockup's Today screen, for a demo's own container only. */
internal object DemoRoutines {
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

    private suspend fun AppContainer.addRoutine(name: String, vararg exerciseIds: String) =
        routines.setExercises(routines.create(name), exerciseIds.map { it to 3 })
}
