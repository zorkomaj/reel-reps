package com.example.reel_reps.ui.shell

import android.content.ContentResolver
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.example.reel_reps.AppContainer
import com.example.reel_reps.ui.backroom.AboutScreen
import com.example.reel_reps.ui.backroom.BackRoomScreen
import com.example.reel_reps.ui.backroom.BackupScreen
import com.example.reel_reps.ui.backroom.BackupViewModel
import com.example.reel_reps.ui.backroom.ExportScreen
import com.example.reel_reps.ui.backroom.ExportViewModel
import com.example.reel_reps.ui.backroom.ImportScreen
import com.example.reel_reps.ui.backroom.ImportViewModel
import com.example.reel_reps.ui.exercises.ExercisePickerScreen
import com.example.reel_reps.ui.exercises.ExercisePickerViewModel
import com.example.reel_reps.ui.exercises.ExercisesScreen
import com.example.reel_reps.ui.journal.FishPageScreen
import com.example.reel_reps.ui.journal.FishPageViewModel
import com.example.reel_reps.ui.measurements.MeasurementsScreen
import com.example.reel_reps.ui.measurements.MeasurementsViewModel
import com.example.reel_reps.ui.pixel.AwningStripe
import com.example.reel_reps.ui.routines.RoutineEditorScreen
import com.example.reel_reps.ui.routines.RoutineEditorViewModel
import com.example.reel_reps.ui.routines.RoutinesScreen
import com.example.reel_reps.ui.routines.RoutinesViewModel
import com.example.reel_reps.ui.steps.StepsScreen
import com.example.reel_reps.ui.steps.StepsViewModel
import com.example.reel_reps.ui.summary.WorkoutSummaryScreen
import com.example.reel_reps.ui.summary.WorkoutSummaryViewModel
import com.example.reel_reps.ui.tank.TankPickerScreen
import com.example.reel_reps.ui.tank.TankPickerViewModel
import com.example.reel_reps.ui.workout.WorkoutViewModel
import kotlinx.serialization.Serializable

/** A page below one of the five screens. Back goes one level up. */
sealed interface SubPage

@Serializable data object BackRoomPage : SubPage
@Serializable data object AboutPage : SubPage
@Serializable data object BackupPage : SubPage
@Serializable data object ExportPage : SubPage
@Serializable data object ExercisesPage : SubPage
@Serializable data object ImportPage : SubPage
@Serializable data object MeasurementsPage : SubPage
@Serializable data object RoutinesPage : SubPage
@Serializable data object NewRoutinePage : SubPage
@Serializable data class RoutinePage(val routineId: Long) : SubPage

/** A fish of the journal, by its species id. */
@Serializable data class FishPage(val speciesId: String) : SubPage

/** Chooses the fish for one place of the tank. */
@Serializable data class TankPickerPage(val place: Int) : SubPage

/** What the workout that was just finished brought. */
@Serializable data class WorkoutSummaryPage(val workoutId: Long) : SubPage
@Serializable data object StepsPage : SubPage

/** Picks an exercise for a title on the import page directly below. */
@Serializable internal data object ExerciseForTitlePage : SubPage

/** Picks an exercise for the routine editor directly below. */
@Serializable internal data object AddToRoutinePage : SubPage

/** Picks an exercise for the Workout screen directly below. */
@Serializable internal data object AddToWorkoutPage : SubPage
@Serializable internal data class SwapInWorkoutPage(val workoutExerciseId: Long) : SubPage

/** The pages of Today, the Journal and the Aquarium, and those of the Workout screen, which work on its [workout]. */
internal fun NavGraphBuilder.subPages(
    container: AppContainer,
    navController: NavHostController,
    workout: WorkoutViewModel,
    openPage: (SubPage) -> Unit,
) {
    /** Only the page on screen can be left, so a second tap does not leave the one below as well. */
    fun leave(page: NavBackStackEntry): Boolean =
        page.lifecycle.currentState == Lifecycle.State.RESUMED && navController.popBackStack()

    composable<BackRoomPage> { entry ->
        BackRoomScreen(
            stripe = AwningStripe.Today,
            onBack = { leave(entry) },
            onRoutines = { openPage(RoutinesPage) },
            onExercises = { openPage(ExercisesPage) },
            onAbout = { openPage(AboutPage) },
            onExport = { openPage(ExportPage) },
            onBackup = { openPage(BackupPage) },
            onMeasurements = { openPage(MeasurementsPage) },
            onImport = { openPage(ImportPage) },
        )
    }
    composable<AboutPage> { entry -> AboutScreen(AwningStripe.Today, onBack = { leave(entry) }) }
    composable<BackupPage> { entry ->
        BackupScreen(viewModel(factory = BackupViewModel.factory(container)), AwningStripe.Today, onBack = { leave(entry) })
    }
    composable<ExportPage> { entry ->
        ExportScreen(viewModel(factory = ExportViewModel.factory(container)), AwningStripe.Today, onBack = { leave(entry) })
    }
    composable<StepsPage> { entry ->
        StepsScreen(viewModel(factory = StepsViewModel.factory(container)), AwningStripe.Today, onBack = { leave(entry) })
    }
    composable<WorkoutSummaryPage> { entry ->
        val workoutId = remember(entry) { entry.toRoute<WorkoutSummaryPage>().workoutId }
        WorkoutSummaryScreen(
            vm = viewModel(factory = WorkoutSummaryViewModel.factory(container, workoutId)),
            stripe = AwningStripe.Today,
            onOpenFish = { openPage(FishPage(it)) },
            onBack = { leave(entry) },
        )
    }
    composable<FishPage> { entry ->
        val speciesId = remember(entry) { entry.toRoute<FishPage>().speciesId }
        FishPageScreen(
            vm = viewModel(factory = FishPageViewModel.factory(container, speciesId)),
            stripe = AwningStripe.Journal,
            onBack = { leave(entry) },
        )
    }
    composable<TankPickerPage> { entry ->
        val place = remember(entry) { entry.toRoute<TankPickerPage>().place }
        TankPickerScreen(
            vm = viewModel(factory = TankPickerViewModel.factory(container, place)),
            stripe = AwningStripe.Aquarium,
            onBack = { leave(entry) },
        )
    }
    composable<ExercisesPage> { entry ->
        ExercisesScreen(pickerViewModel(container), AwningStripe.Today, onBack = { leave(entry) })
    }
    composable<ImportPage> { entry ->
        ImportScreen(
            vm = viewModel(factory = ImportViewModel.factory(container, contentResolver())),
            stripe = AwningStripe.Today,
            onPickExercise = { openPage(ExerciseForTitlePage) },
            onBack = { leave(entry) },
        )
    }
    composable<ExerciseForTitlePage> { entry ->
        val import: ImportViewModel = viewModel(
            viewModelStoreOwner = navController.below(entry),
            factory = ImportViewModel.factory(container, contentResolver()),
        )
        ExercisePickerScreen(
            vm = pickerViewModel(container),
            title = "Pick exercise",
            stripe = AwningStripe.Today,
            onPicked = { if (leave(entry)) import.picked(it) },
            onBack = { leave(entry) },
            canCreate = false,
        )
    }
    composable<MeasurementsPage> { entry ->
        MeasurementsScreen(
            vm = viewModel(factory = MeasurementsViewModel.factory(container, contentResolver())),
            stripe = AwningStripe.Today,
            onBack = { leave(entry) },
        )
    }
    composable<RoutinesPage> { entry ->
        RoutinesScreen(
            vm = viewModel(factory = RoutinesViewModel.factory(container)),
            stripe = AwningStripe.Today,
            onOpen = { id -> openPage(if (id == null) NewRoutinePage else RoutinePage(id)) },
            onBack = { leave(entry) },
        )
    }
    composable<NewRoutinePage> { entry -> Editor(container, null, openPage) { leave(entry) } }
    composable<RoutinePage> { entry ->
        Editor(container, remember(entry) { entry.routineId() }, openPage) { leave(entry) }
    }
    composable<AddToRoutinePage> { entry ->
        val below = navController.below(entry)
        // The editor's own, made here only if the system ended the app while this page was open.
        val editor: RoutineEditorViewModel = viewModel(
            viewModelStoreOwner = below,
            factory = remember(below) { RoutineEditorViewModel.factory(container, below.routineId()) },
        )
        ExercisePickerScreen(
            vm = pickerViewModel(container),
            title = "Add exercise",
            stripe = AwningStripe.Today,
            onPicked = { if (leave(entry)) editor.add(it) },
            onBack = { leave(entry) },
        )
    }
    composable<AddToWorkoutPage> { entry ->
        ExercisePickerScreen(
            vm = pickerViewModel(container),
            title = "Add exercise",
            stripe = AwningStripe.Workout,
            onPicked = { if (leave(entry)) workout.addExercise(it) },
            onBack = { leave(entry) },
        )
    }
    composable<SwapInWorkoutPage> { entry ->
        val swapFor = remember(entry) { entry.toRoute<SwapInWorkoutPage>().workoutExerciseId }
        ExercisePickerScreen(
            vm = pickerViewModel(container),
            title = "Swap machine",
            stripe = AwningStripe.Workout,
            onPicked = { if (leave(entry)) workout.swap(swapFor, it) },
            onBack = { leave(entry) },
        )
    }
}

@Composable
private fun Editor(container: AppContainer, routineId: Long?, openPage: (SubPage) -> Unit, onBack: () -> Unit) =
    RoutineEditorScreen(
        vm = viewModel(factory = RoutineEditorViewModel.factory(container, routineId)),
        stripe = AwningStripe.Today,
        onAddExercise = { openPage(AddToRoutinePage) },
        onBack = onBack,
    )

/** The application's, because a view model outlives the activity. */
@Composable
private fun contentResolver(): ContentResolver = LocalContext.current.applicationContext.contentResolver

/** Null for the editor of a new routine. */
private fun NavBackStackEntry.routineId(): Long? =
    if (destination.hasRoute<RoutinePage>()) toRoute<RoutinePage>().routineId else null

@Composable
private fun pickerViewModel(container: AppContainer): ExercisePickerViewModel =
    viewModel(factory = ExercisePickerViewModel.factory(container))

/** Kept, because on the way out the page is composed once more with another one below it. */
@Composable
private fun NavHostController.below(page: NavBackStackEntry): NavBackStackEntry =
    remember(page) { checkNotNull(previousBackStackEntry) { "Nothing below ${page.destination.route}" } }
