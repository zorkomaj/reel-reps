package com.example.reel_reps.data

import android.content.Context
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.example.reel_reps.AppContainer
import com.example.reel_reps.core.logging.SetType
import com.example.reel_reps.data.db.AppDatabase
import com.example.reel_reps.rest.FakeRestAlarms
import com.example.reel_reps.rest.FakeRestNotifier

const val DAY_MS = 86_400_000L

/** An invented "now", far enough from zero for older sessions to fit before it. */
const val NOW = 1_000 * DAY_MS

fun targetContext(): Context = InstrumentationRegistry.getInstrumentation().targetContext

/** The app's own wiring on a file of the test's, but without the phone's alarm and notifications. */
fun testContainer(databaseName: String) =
    AppContainer(targetContext(), databaseName, FakeRestAlarms(), FakeRestNotifier())

fun inMemoryDatabase(): AppDatabase =
    Room.inMemoryDatabaseBuilder(targetContext(), AppDatabase::class.java).build()

/** Logs and finishes a workout with one exercise whose ticked sets are [sets], as kg to reps. */
suspend fun WorkoutRepository.logSession(exerciseId: String, endedAtMs: Long, vararg sets: Pair<Double, Int>): Long {
    val workoutId = start(null, "Session", endedAtMs - 1_000)
    logExercise(workoutId, exerciseId, endedAtMs - 500, *sets)
    finish(workoutId, endedAtMs)
    return workoutId
}

/** Adds an exercise whose sets are exactly [sets], all ticked at [atMs]. */
suspend fun WorkoutRepository.logExercise(
    workoutId: Long,
    exerciseId: String,
    atMs: Long,
    vararg sets: Pair<Double, Int>,
): Long {
    val entryId = addExercise(workoutId, exerciseId, atMs)
    setsOf(workoutId, entryId).forEach { removeSet(it.id) }
    for ((kg, reps) in sets) {
        val setId = addSet(entryId, SetType.NORMAL, atMs)
        updateSet(setId, kg, reps, null)
        setDone(setId, atMs)
    }
    return entryId
}

suspend fun WorkoutRepository.setsOf(workoutId: Long, workoutExerciseId: Long) =
    get(workoutId)!!.exercises.single { it.entry.id == workoutExerciseId }.sets
