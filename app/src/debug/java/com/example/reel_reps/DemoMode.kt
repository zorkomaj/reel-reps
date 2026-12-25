package com.example.reel_reps

import android.content.Context
import android.content.Intent
import com.example.reel_reps.core.game.Water
import com.example.reel_reps.steps.FixedSteps
import com.example.reel_reps.steps.NoSteps
import com.example.reel_reps.steps.StepSource
import com.example.reel_reps.ui.pixel.Dest
import com.example.reel_reps.ui.records.EditWorkoutRoute
import com.example.reel_reps.ui.records.ExerciseRecordsRoute
import com.example.reel_reps.ui.records.RecordsRoute
import com.example.reel_reps.ui.records.WorkoutDetailRoute
import com.example.reel_reps.ui.shell.BackRoomPage
import com.example.reel_reps.ui.shell.BackupPage
import com.example.reel_reps.ui.shell.ExercisesPage
import com.example.reel_reps.ui.shell.ExportPage
import com.example.reel_reps.ui.shell.FishPage
import com.example.reel_reps.ui.shell.ImportPage
import com.example.reel_reps.ui.shell.JournalRoute
import com.example.reel_reps.ui.shell.MeasurementsPage
import com.example.reel_reps.ui.shell.RoutinePage
import com.example.reel_reps.ui.shell.RoutinesPage
import com.example.reel_reps.ui.shell.StepsPage
import com.example.reel_reps.ui.shell.TankPickerPage
import com.example.reel_reps.ui.shell.WorkoutSummaryPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Opens a screen in the state of its reference picture:
 * `adb shell am start -S -n com.example.reel_reps/.MainActivity --es demo workout`.
 * `-S` stops the app first, so every demo begins cold.
 *
 * It works on a database file of its own. The owner's file is never opened, read or written here.
 */
object DemoMode {
    const val DATABASE_NAME = "reel_reps_demo.db"
    private const val EXTRA = "demo"

    /** Null for an ordinary launch. Any `demo` extra, known or not, keeps the owner's data out. */
    fun launchFor(intent: Intent, context: Context): DemoLaunch? {
        if (!intent.hasExtra(EXTRA)) return null
        val appContext = context.applicationContext
        val value = intent.getStringExtra(EXTRA)
        return DemoLaunch(
            openAt = when (value) {
                "workout", "workout-rest", "workout-kinds", "workout-catch", "workout-shiny" -> Dest.WORKOUT
                "journal", "journal-detail", "journal-detail-uncaught", "journal-hidden" -> Dest.JOURNAL
                "tank", "tank-picker" -> Dest.AQUARIUM
                "records", "exercise-records", "workout-detail", "history-edit" -> Dest.RECORDS
                else -> Dest.TODAY
            },
            sheet = when (value) {
                "kit" -> ({ KitSheet(withDialog = false) })
                "kit-dialog" -> ({ KitSheet(withDialog = true) })
                else -> null
            },
            prepare = {
                freshContainer(appContext, stepsFor(value)).also {
                    when (value) {
                        "today" -> DemoRoutines.pushPullLegs(it)
                        "today-four" -> DemoRoutines.pushPullLegsAndFullBody(it)
                        "workout" -> DemoWorkouts.pushDay(it)
                        "workout-rest" -> DemoWorkouts.pushDayResting(it)
                        "workout-kinds" -> DemoWorkouts.otherKinds(it)
                        "history-edit" -> DemoWorkouts.pushDayFinished(it)
                        "import" -> DemoImport.preview(it)
                        "import-result" -> DemoImport.result(it)
                        "import-working" -> DemoImport.working(it)
                        "import-failed" -> DemoImport.failed(it)
                        "measurements" -> DemoImport.measurements(it)
                        "records" -> DemoRecords.sample(it)
                        "exercise-records", "history", "workout-detail" -> DemoRecords.sampleAndMixedDay(it)
                        "backup", "export" -> DemoRecords.sample(it)
                        "backup-restore" -> {
                            DemoWorkouts.pushDay(it)
                            DemoFiles.askToRestore(it, appContext)
                        }
                        "backroom", "picker", "routines", "routine-editor" -> DemoRoutines.threeDays(it)
                        "journal", "journal-detail", "journal-detail-uncaught", "journal-hidden", "tank", "tank-picker", "steps" ->
                            DemoGame.sample(it)
                        "steps-denied" -> DemoGame.sample(it, walking = false)
                        "today-game" -> {
                            DemoRoutines.pushPullLegs(it)
                            DemoGame.sample(it)
                        }
                        "workout-catch" -> DemoGame.catchToSee(it)
                        "workout-shiny" -> DemoGame.shinyToSee(it)
                        "sea-haul" -> DemoGame.seaHaul(it)
                        "workout-summary" -> DemoGame.finishedWorkout(it)
                    }
                }
            },
            openPage = when (value) {
                "backroom" -> ({ BackRoomPage })
                "backup", "backup-restore" -> ({ BackupPage })
                "export" -> ({ ExportPage })
                "picker" -> ({ ExercisesPage })
                "routines" -> ({ RoutinesPage })
                "routine-editor" -> ({ RoutinePage(DemoRoutines.FIRST_ID) })
                "import", "import-result", "import-working", "import-failed" -> ({ ImportPage })
                "measurements" -> ({ MeasurementsPage })
                "exercise-records" -> ({ ExerciseRecordsRoute(DemoRecords.LAT_PULLDOWN) })
                "history" -> ({ RecordsRoute(history = true) })
                "workout-detail" -> ({ WorkoutDetailRoute(DemoRecords.newestWorkout(it)) })
                "history-edit" -> ({ EditWorkoutRoute(DemoRecords.newestWorkout(it)) })
                "journal-detail" -> ({ FishPage(DemoGame.MACKEREL) })
                "journal-detail-uncaught" -> ({ FishPage(DemoGame.FLOUNDER) })
                "journal-hidden" -> ({ JournalRoute(Water.HIDDEN.name) })
                "tank-picker" -> ({ TankPickerPage(6) }) // the first empty place
                "steps", "steps-denied" -> ({ StepsPage })
                "workout-summary" -> ({ WorkoutSummaryPage(DemoRecords.newestWorkout(it)) })
                else -> null
            },
        )
    }

    /** Never the phone's own steps. */
    private fun stepsFor(value: String?): StepSource = when (value) {
        "journal", "journal-detail", "journal-detail-uncaught", "journal-hidden", "tank", "tank-picker", "steps",
        "today-game", "workout-catch", "workout-shiny", "sea-haul", "workout-summary",
        -> FixedSteps(DemoGame.steps())
        "steps-denied" -> DeniedSteps
        else -> NoSteps
    }

    /** An earlier demo still on screen keeps its unlinked file; it is not closed under its feet. */
    private suspend fun freshContainer(context: Context, steps: StepSource): AppContainer = withContext(Dispatchers.IO) {
        context.deleteDatabase(DATABASE_NAME)
        AppContainer(context, DATABASE_NAME, NoRestAlarms, NoRestNotifier, stepSource = steps).also { it.librarySeeder.seed() }
    }
}
