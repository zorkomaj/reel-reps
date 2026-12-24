package com.example.reel_reps.ui.records

import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.example.reel_reps.AppContainer
import kotlinx.serialization.Serializable

/** [history] opens the History side of the switch. */
@Serializable data class RecordsRoute(val history: Boolean = false)

@Serializable data class ExerciseRecordsRoute(val exerciseId: String)

/** The Records tab stays selected on the pages opened from it. */
fun NavDestination.isInRecords(): Boolean =
    hasRoute(RecordsRoute::class) || hasRoute(ExerciseRecordsRoute::class)

/** The Records screen and the pages opened from it, through [openPage]. */
fun NavGraphBuilder.recordsScreens(
    container: AppContainer,
    navController: NavHostController,
    openPage: (route: Any) -> Unit,
) {
    composable<RecordsRoute> { entry ->
        RecordsScreen(
            vm = viewModel(factory = RecordsViewModel.factory(container, System::currentTimeMillis)),
            onOpenExercise = { openPage(ExerciseRecordsRoute(it)) },
            startWithHistory = entry.toRoute<RecordsRoute>().history,
        ) {
        }
    }
    composable<ExerciseRecordsRoute> { entry ->
        val exerciseId = entry.toRoute<ExerciseRecordsRoute>().exerciseId
        ExerciseRecordsScreen(
            vm = viewModel(factory = ExerciseRecordsViewModel.factory(container, exerciseId, System::currentTimeMillis)),
            // By name, so that a second tap on its way out closes nothing else.
            onBack = { navController.popBackStack<ExerciseRecordsRoute>(inclusive = true) },
        )
    }
}
