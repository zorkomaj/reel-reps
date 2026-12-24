package com.example.reel_reps

import android.content.Context
import androidx.room.Room
import com.example.reel_reps.core.library.LibraryJson
import com.example.reel_reps.data.BackupManager
import com.example.reel_reps.data.ExerciseRepository
import com.example.reel_reps.data.HevyImporter
import com.example.reel_reps.data.LibrarySeeder
import com.example.reel_reps.data.MeasurementRepository
import com.example.reel_reps.data.RoutineRepository
import com.example.reel_reps.data.WorkoutExporter
import com.example.reel_reps.data.WorkoutRepository
import com.example.reel_reps.data.WriteQueue
import com.example.reel_reps.data.db.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** The app's single instances, wired by hand around one database file. Creating it opens no file. */
class AppContainer(context: Context, databaseName: String = DATABASE_NAME) {
    private val appContext = context.applicationContext

    val database: AppDatabase =
        Room.databaseBuilder(appContext, AppDatabase::class.java, databaseName).build()

    /** Work that lives as long as the process, off the main thread: writes outlive their screen. */
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Every change to the workout in progress goes through this one queue, so that order is kept. */
    val workoutWrites by lazy { WriteQueue(applicationScope) }

    val exercises by lazy { ExerciseRepository(database) }
    val routines by lazy { RoutineRepository(database) }
    val workouts by lazy { WorkoutRepository(database) }
    val measurements by lazy { MeasurementRepository(database) }

    val librarySeeder by lazy {
        LibrarySeeder(database) { appContext.assets.open("exercises.json").use { it.readBytes() } }
    }

    /** Hevy exercise title -> library id. */
    private val hevyAliases by lazy {
        LibraryJson.decodeAliases(appContext.assets.open("hevy_aliases.json").use { it.readBytes() }.decodeToString())
    }

    val hevyImporter by lazy { HevyImporter(database, workoutWrites) { hevyAliases } }
    val backupManager by lazy { BackupManager(database, workoutWrites, System::currentTimeMillis) }
    val workoutExporter by lazy { WorkoutExporter(workouts) { hevyAliases } }

    companion object {
        /** The owner's own data. */
        const val DATABASE_NAME = "reel_reps.db"
    }
}
