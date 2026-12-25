package com.example.reel_reps

import android.content.Context
import android.util.Log
import androidx.room.Room
import com.example.reel_reps.core.library.LibraryJson
import com.example.reel_reps.data.BackupJobs
import com.example.reel_reps.data.BackupManager
import com.example.reel_reps.data.Documents
import com.example.reel_reps.data.ExerciseRepository
import com.example.reel_reps.data.ExportJobs
import com.example.reel_reps.data.HevyImportSession
import com.example.reel_reps.data.HevyImporter
import com.example.reel_reps.data.LibrarySeeder
import com.example.reel_reps.data.MeasurementRepository
import com.example.reel_reps.data.RosterAssets
import com.example.reel_reps.data.RoutineRepository
import com.example.reel_reps.data.SystemDocuments
import com.example.reel_reps.data.WorkoutExporter
import com.example.reel_reps.data.WorkoutRepository
import com.example.reel_reps.data.WriteQueue
import com.example.reel_reps.data.db.AppDatabase
import com.example.reel_reps.data.db.CorruptFiles
import com.example.reel_reps.data.game.GameController
import com.example.reel_reps.data.game.GameReads
import com.example.reel_reps.data.game.GameWriter
import com.example.reel_reps.data.game.RoomGameReads
import com.example.reel_reps.data.game.TankRepository
import com.example.reel_reps.rest.AndroidRestAlarms
import com.example.reel_reps.rest.AndroidRestNotifier
import com.example.reel_reps.rest.RestAlarms
import com.example.reel_reps.rest.RestNotifier
import com.example.reel_reps.rest.RestTimer
import com.example.reel_reps.steps.NoSteps
import com.example.reel_reps.steps.StepSource
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** The app's single instances, wired by hand around one database file. Creating it opens no file. */
open class AppContainer(
    context: Context,
    databaseName: String = DATABASE_NAME,
    restAlarms: RestAlarms = AndroidRestAlarms(context.applicationContext),
    restNotifier: RestNotifier = AndroidRestNotifier(context.applicationContext),
    documents: Documents = SystemDocuments(context.applicationContext.contentResolver),
    val stepSource: StepSource = NoSteps,
) {
    private val appContext = context.applicationContext

    val corruptFiles = CorruptFiles { appContext.getDatabasePath(databaseName) }

    val database: AppDatabase =
        Room.databaseBuilder(appContext, AppDatabase::class.java, databaseName)
            .openHelperFactory(corruptFiles.openHelperFactory)
            .build()

    /** Work that lives as long as the process, off the main thread: writes outlive their screen. */
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Every change to a workout, in progress or finished, goes through this one queue, so that order is kept. */
    val workoutWrites by lazy { WriteQueue(applicationScope) }

    val exercises by lazy { ExerciseRepository(database) }
    val routines by lazy { RoutineRepository(database) }
    val workouts by lazy { WorkoutRepository(database) }
    val measurements by lazy { MeasurementRepository(database) }

    /** Its first use brings back the rest that was running when the process last ended. */
    val restTimer by lazy { RestTimer(database, workoutWrites, restAlarms, restNotifier, System::currentTimeMillis) }

    val rosterAssets by lazy { RosterAssets { path -> appContext.assets.open(path).use { it.readBytes() } } }

    /** Only to be used from within [workoutWrites]. */
    val gameWriter by lazy {
        GameWriter(database, workouts, rosterAssets::roster, System::currentTimeMillis, ZoneId::systemDefault)
    }
    val gameReads: GameReads by lazy {
        RoomGameReads(database, rosterAssets::roster, System::currentTimeMillis, ZoneId::systemDefault)
    }
    val tank by lazy { TankRepository(database, rosterAssets::roster, workoutWrites) }

    /** Does nothing until it is started. */
    val gameController by lazy {
        GameController(gameWriter, workoutWrites, restTimer, stepSource, applicationScope, System::currentTimeMillis)
    }

    val librarySeeder by lazy {
        LibrarySeeder(database) { appContext.assets.open("exercises.json").use { it.readBytes() } }
    }

    /** Hevy exercise title -> library id. */
    private val hevyAliases by lazy {
        LibraryJson.decodeAliases(appContext.assets.open("hevy_aliases.json").use { it.readBytes() }.decodeToString())
    }

    val hevyImporter by lazy { HevyImporter(database, workoutWrites) { hevyAliases } }
    val hevyImport by lazy {
        HevyImportSession(applicationScope, hevyImporter::preview, hevyImporter::import, prepare = librarySeeder::seed) {
            Log.e("ReelReps", "Could not import", it)
        }
    }
    val backupManager by lazy { BackupManager(database, workoutWrites, System::currentTimeMillis) }
    val workoutExporter by lazy { WorkoutExporter(workouts) { hevyAliases } }

    val backupJobs by lazy {
        BackupJobs(backupManager, documents, applicationScope, prepare = librarySeeder::seed, onRestored = ::onRestored)
    }
    val exportJobs by lazy { ExportJobs(workoutExporter, documents, applicationScope) }

    /** Everything in the database has just been replaced, and the app still takes no input. */
    protected open suspend fun onRestored() {
        hevyImport.forget()
        // Queued before anything the owner can do next, so it cannot end a rest of the restored workout.
        restTimer.skip()
    }

    companion object {
        /** The owner's own data. */
        const val DATABASE_NAME = "reel_reps.db"
    }
}
