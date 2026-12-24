package com.example.reel_reps

import android.content.Context
import androidx.room.Room
import com.example.reel_reps.data.ExerciseRepository
import com.example.reel_reps.data.LibrarySeeder
import com.example.reel_reps.data.MeasurementRepository
import com.example.reel_reps.data.RoutineRepository
import com.example.reel_reps.data.WorkoutRepository
import com.example.reel_reps.data.db.AppDatabase

/** The app's single instances, wired by hand. Creating it opens no file. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: AppDatabase =
        Room.databaseBuilder(appContext, AppDatabase::class.java, "reel_reps.db").build()

    val exercises by lazy { ExerciseRepository(database) }
    val routines by lazy { RoutineRepository(database) }
    val workouts by lazy { WorkoutRepository(database) }
    val measurements by lazy { MeasurementRepository(database) }

    val librarySeeder by lazy {
        LibrarySeeder(database) { appContext.assets.open("exercises.json").use { it.readBytes() } }
    }
}
