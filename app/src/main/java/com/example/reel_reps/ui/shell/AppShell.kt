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
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.reel_reps.AppContainer
import com.example.reel_reps.core.game.Water
import com.example.reel_reps.ui.backroom.RestoringPlate
import com.example.reel_reps.ui.journal.JournalScreen
import com.example.reel_reps.ui.journal.JournalViewModel
import com.example.reel_reps.ui.pixel.BottomBar
import com.example.reel_reps.ui.pixel.Dest
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelMenu
import com.example.reel_reps.ui.pixel.WorkoutStatus
import com.example.reel_reps.ui.records.RecordsRoute
import com.example.reel_reps.ui.records.isInRecords
import com.example.reel_reps.ui.records.recordsScreens
import com.example.reel_reps.ui.reveal.CatchReveal
import com.example.reel_reps.ui.reveal.SeaHaul
import com.example.reel_reps.ui.tank.TankScreen
import com.example.reel_reps.ui.tank.TankViewModel
import com.example.reel_reps.ui.today.TodayScreen
import com.example.reel_reps.ui.today.TodayViewModel
import com.example.reel_reps.ui.workout.WorkoutScreen
import com.example.reel_reps.ui.workout.WorkoutViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable

@Serializable private data object TodayRoute

/** [water] is the name of the one to open the journal at. Without it, the Journal chooses. */
@Serializable data class JournalRoute(val water: String? = null)

@Serializable private data object WorkoutRoute
@Serializable private data object AquariumRoute

private val Dest.route: Any
    get() = when (this) {
        Dest.TODAY -> TodayRoute
        Dest.JOURNAL -> JournalRoute()
        Dest.WORKOUT -> WorkoutRoute
        Dest.AQUARIUM -> AquariumRoute
        Dest.RECORDS -> RecordsRoute()
    }

private val NavBackStackEntry.dest: Dest?
    get() = Dest.entries.firstOrNull { destination.hasRoute(it.route::class) }

/**
 * The five screens with everything around them. [openAt] is shown first; back still leads to Today.
 * [openPage] names the route of a page to open on top of it. Each of [workoutRequests] opens the Workout
 * screen, unless there is no workout in progress.
 */
@Composable
fun AppShell(
    container: AppContainer,
    openAt: Dest = Dest.TODAY,
    openPage: (suspend (AppContainer) -> Any)? = null,
    workoutRequests: Flow<Unit> = emptyFlow(),
) {
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    val navigator = remember(navController, scope) { Navigator(navController, scope) }
    val entry by navController.currentBackStackEntryAsState()
    // On a page below a screen, that screen stays the chosen one, as on the mockup's Fish page. Only
    // the Workout's pages have it directly below; every other page belongs to Records or to Today.
    val current = entry?.dest
        ?: Dest.RECORDS.takeIf { entry?.destination?.isInRecords() == true }
        ?: navController.previousBackStackEntry?.dest
        ?: Dest.TODAY

    val revealHold = remember { RevealHold() }
    CompositionLocalProvider(LocalRevealHold provides revealHold) {
        Box(Modifier.fillMaxSize().sandGround()) {
            Screens(container, navController, navigator)
            Spacer(Modifier.fillMaxWidth().height(statusBarHeight()).background(Pal.ink))
            Box(Modifier.align(Alignment.BottomCenter)) {
                WorkoutAwareBottomBar(container, current, navigator::open)
            }
        }
        CatchReveal(container)
        SeaHaul(container)
        // In here as well, because they hold back reveals.
        RestoringPlate(container.backupJobs.state)
        SetAsideNotice(container)
    }

    var opened by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!opened && openAt != Dest.TODAY) navigator.open(openAt)
        if (!opened && openPage != null) {
            // A test's composition goes on in the thread that woke it, and navigation needs the main one.
            withContext(Dispatchers.Main) { navigator.openPage(openPage(container)) }
        }
        opened = true
    }

    LaunchedEffect(workoutRequests) {
        workoutRequests.collect {
            if (container.workouts.observeInProgress().first() == null) return@collect
            withContext(Dispatchers.Main) {
                // Opening the screen that is shown would close its dialogs and lose the owner's place. A
                // page on top of it is not that screen.
                if (navController.currentBackStackEntry?.dest != Dest.WORKOUT) navigator.open(Dest.WORKOUT)
            }
        }
    }
}

/** Says once that the database was corrupt and is no longer in use. */
@Composable
private fun SetAsideNotice(container: AppContainer) {
    val shown by container.corruptFiles.tellOwner.collectAsStateWithLifecycle()
    LaunchedEffect(container) { container.corruptFiles.lookBack() }
    if (!shown) return
    PixelMenu(
        title = "Your data could not be opened. Nothing was deleted: it was set aside on this phone. " +
            "Restore a backup in the Back room.",
        options = emptyList(),
        dismissText = "OK",
        onDismiss = { container.applicationScope.launch { container.corruptFiles.told() } },
    )
}

@Composable
private fun Screens(container: AppContainer, navController: NavHostController, navigator: Navigator) {
    // Both belong to the activity: Today keeps its choice when it is left, and starts its workout
    // through the very view model that the workout screen shows.
    val today: TodayViewModel = viewModel(factory = TodayViewModel.factory(container))
    val workout: WorkoutViewModel =
        viewModel(factory = WorkoutViewModel.factory(container, System::currentTimeMillis))

    fun startWorkout(routineId: Long?) {
        workout.start(routineId, today.titleFor(routineId))
        // The workout screen opens on the workout, not on "No workout in progress" just before it.
        navigator.openOnce(Dest.WORKOUT) { workout.state.first { it != null } }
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
                onOpenWorkout = { navigator.open(Dest.WORKOUT) },
                onOpenBackRoom = { navigator.openPage(BackRoomPage) },
                onOpenSteps = { navigator.openPage(StepsPage) },
            )
        }
        composable<JournalRoute> { entry ->
            val startWith = remember(entry) {
                val name = entry.toRoute<JournalRoute>().water
                Water.entries.firstOrNull { it.name == name } ?: Water.COAST
            }
            JournalScreen(
                vm = viewModel(factory = JournalViewModel.factory(container, startWith)),
                onOpenFish = { navigator.openPage(FishPage(it)) },
            )
        }
        composable<WorkoutRoute> {
            WorkoutScreen(
                vm = workout,
                onPickExercise = { swapFor ->
                    navigator.openPage(if (swapFor == null) AddToWorkoutPage else SwapInWorkoutPage(swapFor))
                },
                onFinished = { workoutId ->
                    navigator.open(Dest.TODAY)
                    if (workoutId != null) navigator.openPage(WorkoutSummaryPage(workoutId))
                },
            )
        }
        composable<AquariumRoute> {
            TankScreen(
                vm = viewModel(factory = TankViewModel.factory(container)),
                onOpenFish = { navigator.openPage(FishPage(it)) },
                onPick = { navigator.openPage(TankPickerPage(it)) },
            )
        }
        recordsScreens(container, navController, navigator::openPage)
        subPages(container, navController, workout, navigator::openPage)
    }
}

/** How long a tap on Start may still open the workout. A later one is on Today, under its button. */
internal const val START_TIMEOUT_MS = 5_000L

/** Opens destinations, at once or when something has happened. Only the latest request counts. */
private class Navigator(private val controller: NavHostController, private val scope: CoroutineScope) {
    private var waiting: Job? = null

    fun open(dest: Dest) {
        waiting?.cancel()
        controller.open(dest)
    }

    /** Opens the page of a [route] on top of the screen it belongs to. */
    fun openPage(route: Any) {
        waiting?.cancel()
        controller.navigate(route) { launchSingleTop = true }
    }

    /** Opens [dest] when [condition] returns, unless that takes longer than [START_TIMEOUT_MS]. */
    fun openOnce(dest: Dest, condition: suspend () -> Unit) {
        waiting?.cancel()
        waiting = scope.launch(Dispatchers.Main) {
            withTimeoutOrNull(START_TIMEOUT_MS) { condition() } ?: return@launch
            controller.open(dest)
        }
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
