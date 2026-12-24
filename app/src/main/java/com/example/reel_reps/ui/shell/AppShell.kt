package com.example.reel_reps.ui.shell

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.reel_reps.AppContainer
import com.example.reel_reps.ui.closed.ClosedKioskScreen
import com.example.reel_reps.ui.pixel.AwningStripe
import com.example.reel_reps.ui.pixel.BottomBar
import com.example.reel_reps.ui.pixel.Dest
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.WorkoutStatus
import com.example.reel_reps.ui.today.TodayScreen
import com.example.reel_reps.ui.today.TodayViewModel
import com.example.reel_reps.ui.workout.WorkoutScreen
import com.example.reel_reps.ui.workout.WorkoutViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable private data object TodayRoute
@Serializable private data object JournalRoute
@Serializable private data object WorkoutRoute
@Serializable private data object AquariumRoute
@Serializable private data object RecordsRoute

private val Dest.route: Any
    get() = when (this) {
        Dest.TODAY -> TodayRoute
        Dest.JOURNAL -> JournalRoute
        Dest.WORKOUT -> WorkoutRoute
        Dest.AQUARIUM -> AquariumRoute
        Dest.RECORDS -> RecordsRoute
    }

/** The five screens with everything around them. [openAt] is shown first; back still leads to Today. */
@Composable
fun AppShell(container: AppContainer, openAt: Dest = Dest.TODAY) {
    val navController = rememberNavController()
    val entry by navController.currentBackStackEntryAsState()
    val current = Dest.entries.firstOrNull { entry?.destination?.hasRoute(it.route::class) == true } ?: Dest.TODAY

    Box(Modifier.fillMaxSize().sandGround()) {
        Screens(container, navController)
        Spacer(Modifier.fillMaxWidth().height(statusBarHeight()).background(Pal.ink))
        Box(Modifier.align(Alignment.BottomCenter)) {
            WorkoutAwareBottomBar(container, current, navController::open)
        }
    }

    var opened by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!opened && openAt != Dest.TODAY) navController.open(openAt)
        opened = true
    }
}

@Composable
private fun Screens(container: AppContainer, navController: NavHostController) {
    // Both belong to the activity: Today keeps its choice when it is left, and starts its workout
    // through the very view model that the workout screen shows.
    val today: TodayViewModel = viewModel(factory = TodayViewModel.factory(container))
    val workout: WorkoutViewModel =
        viewModel(factory = WorkoutViewModel.factory(container, System::currentTimeMillis))
    val scope = rememberCoroutineScope()

    fun startWorkout(routineId: Long?) {
        workout.start(routineId, today.titleFor(routineId))
        // The workout screen opens on the workout, not on "No workout in progress" just before it.
        scope.launch(Dispatchers.Main) {
            workout.state.first { it != null }
            navController.open(Dest.WORKOUT)
        }
    }

    NavHost(
        navController = navController,
        startDestination = TodayRoute,
        modifier = Modifier.fillMaxSize(),
        enterTransition = { EnterTransition.None },
        exitTransition = { ExitTransition.None },
        popEnterTransition = { EnterTransition.None },
        popExitTransition = { ExitTransition.None },
        predictivePopEnterTransition = { EnterTransition.None },
        predictivePopExitTransition = { ExitTransition.None },
    ) {
        composable<TodayRoute> {
            TodayScreen(
                vm = today,
                onStart = ::startWorkout,
                onOpenWorkout = { navController.open(Dest.WORKOUT) },
                onOpenBackRoom = {}, // TODO: the Back room is built on another branch; open it here.
            )
        }
        composable<JournalRoute> { ClosedKioskScreen("Journal", AwningStripe.Journal) }
        composable<WorkoutRoute> {
            WorkoutScreen(
                vm = workout,
                onPickExercise = {}, // There is no exercise picker yet.
                onFinished = { navController.open(Dest.TODAY) },
            )
        }
        composable<AquariumRoute> { ClosedKioskScreen("Aquarium", AwningStripe.Aquarium) }
        composable<RecordsRoute> { ScreenFrame("Records", AwningStripe.Records) }
    }
}

/**
 * Only Today is ever kept below another screen. Nothing is saved or restored, and Today itself is
 * replaced when it is chosen, so that every chosen screen starts at its top.
 */
private fun NavHostController.open(dest: Dest) = navigate(dest.route) {
    popUpTo(graph.findStartDestination().id) { inclusive = dest == Dest.TODAY }
    launchSingleTop = true
}

/** The database's answer. [startedAtMs] is null if no workout is in progress. */
private data class InProgress(val startedAtMs: Long?)

/** Reads the running workout and its time here, so that a tick redraws the bar and nothing else. */
@Composable
private fun WorkoutAwareBottomBar(container: AppContainer, current: Dest, onSelect: (Dest) -> Unit) {
    val answers = remember(container) {
        container.workouts.observeInProgress().map { InProgress(it?.workout?.startedAtMs) }.distinctUntilChanged()
    }
    val answer by answers.collectAsStateWithLifecycle(initialValue = null)
    val startedAtMs = answer?.startedAtMs
    val workout = when {
        answer == null -> WorkoutStatus.Loading
        startedAtMs == null -> WorkoutStatus.None
        else -> WorkoutStatus.Running(key(startedAtMs) { elapsedTextSince(startedAtMs).value })
    }
    BottomBar(current, workout, onSelect)
}
