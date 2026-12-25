package com.example.reel_reps.ui.workout

import android.util.Log
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.reel_reps.core.logging.NumberEntry
import com.example.reel_reps.core.logging.SetPerf
import com.example.reel_reps.data.db.DEFAULT_REST_SEC
import com.example.reel_reps.ui.pixel.AwningStripe
import com.example.reel_reps.ui.pixel.Keypad
import com.example.reel_reps.ui.pixel.KeypadMode
import com.example.reel_reps.ui.pixel.LocalReducedMotion
import com.example.reel_reps.ui.pixel.PixelButton
import com.example.reel_reps.ui.pixel.PixelHeaderButton
import com.example.reel_reps.ui.pixel.PixelPanel
import com.example.reel_reps.ui.pixel.PixelText
import com.example.reel_reps.ui.pixel.PixelType
import com.example.reel_reps.ui.pixel.artColumn
import com.example.reel_reps.ui.shell.ScreenFrame
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

/**
 * The mockup's 60 units, and the part of the bar and its life ring that lies over the screen's area
 * (84 + 26, of which the frame already leaves 82 free).
 */
private const val BOTTOM_PADDING = 60 + 28

/** The awning covers this much of the screen's upper edge. */
private const val UNDER_AWNING = 20

/** The scene and the numbers come before the exercises in the list. */
private const val ITEMS_ABOVE_EXERCISES = 2

private const val TAG = "ReelReps"

private sealed interface Open {
    data class Number(val setId: Long, val field: SetField) : Open

    sealed interface AboutSet : Open {
        val setId: Long
    }

    data class Options(override val setId: Long) : AboutSet
    data class RemoveLoggedSet(override val setId: Long) : AboutSet

    /** The set is the last one of its exercise. */
    data class RemoveExercise(override val setId: Long) : AboutSet
    data class Settings(val exerciseId: String) : Open

    /** The end of the workout. What there is to ask depends on the sets as they are now. */
    data object Finish : Open

    data object NotSaved : Open
}

/**
 * The workout in progress. [onPickExercise] asks for an exercise to add, or to take the place of
 * `swapFor`. [onFinished] is called once the workout is over, finished or discarded.
 */
@Composable
fun WorkoutScreen(vm: WorkoutViewModel, onPickExercise: (swapFor: Long?) -> Unit, onFinished: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val ready by vm.ready.collectAsStateWithLifecycle()
    // Both live here because the workout is gone from the state before finish() returns.
    val scope = rememberCoroutineScope()
    var leaving by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf(false) }
    var open by remember { mutableStateOf<Open?>(null) }

    /** [write] ends the workout and says whether it did. If it did not, the question comes again. */
    fun leave(write: suspend () -> Boolean) {
        if (leaving) return
        leaving = true
        open = null
        // Navigation needs the main thread; the write queue answers from another one.
        scope.launch(Dispatchers.Main) {
            try {
                if (write()) return@launch onFinished()
                open = Open.Finish
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()
                Log.e(TAG, "Could not end the workout", e)
                open = Open.NotSaved
            }
            leaving = false
        }
    }

    fun finish() = leave {
        vm.finish()
        true
    }

    /** What was open stays until the answer is there, and gives way to the question if there is one. */
    fun removeSet(setId: Long, confirmed: Confirmed?) {
        if (removing) return
        removing = true
        val asked = open
        scope.launch(Dispatchers.Main) {
            val next = try {
                when (vm.removeSet(setId, confirmed)) {
                    Removal.Removed -> null
                    Removal.AskAboutLoggedSet -> Open.RemoveLoggedSet(setId)
                    Removal.AskAboutExercise -> Open.RemoveExercise(setId)
                    Removal.Changed -> Open.Options(setId)
                }
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()
                Log.e(TAG, "Could not remove a set", e)
                Open.NotSaved
            }
            // Closed in the meantime, it is not asked about any more.
            if (open == asked || next == Open.NotSaved) open = next
            removing = false
        }
    }

    val workout = state
    if (workout == null) {
        ScreenFrame("Workout", AwningStripe.Workout) { if (ready && !leaving) NoWorkout() }
        return
    }
    ScreenFrame(
        title = workout.title,
        stripe = AwningStripe.Workout,
        trailing = {
            PixelHeaderButton("Finish", enabled = !leaving, onClick = {
                val sets = workout.exercises.flatMap { it.sets }
                if (sets.isNotEmpty() && sets.all { it.done }) finish() else open = Open.Finish
            })
        },
    ) {
        WorkoutList(workout, vm, onPickExercise, onOpen = { open = it })
    }
    when (val shown = open) {
        null -> Unit
        is Open.Number -> SetKeypad(workout, shown, vm) { open = null }
        is Open.AboutSet -> RemovalDialog(
            workout = workout,
            shown = shown,
            onToggleWarmup = {
                vm.toggleWarmup(shown.setId)
                open = null
            },
            onRemove = { removeSet(shown.setId, it) },
            onClose = { open = null },
        )
        is Open.Settings -> SettingsDialog(
            initial = workout.exercises.find { it.exerciseId == shown.exerciseId }?.settingsNote.orEmpty(),
            onSave = {
                vm.setSettingsNote(shown.exerciseId, it)
                open = null
            },
            onDismiss = { open = null },
        )
        Open.Finish -> {
            val sets = workout.exercises.flatMap { it.sets }
            if (sets.any { it.done }) {
                FinishDialog(sets.count { !it.done }, onFinish = ::finish, onDismiss = { open = null })
            } else {
                // A tick can still be on its way, so the view model looks again before it deletes.
                DiscardDialog(onDiscard = { leave(vm::discard) }, onDismiss = { open = null })
            }
        }
        Open.NotSaved -> NotSavedDialog { open = null }
    }
    val asking by vm.askAboutNotifications.collectAsStateWithLifecycle()
    if (asking && open == null && !leaving) NotificationsDialog(vm::notificationsAnswered)
}

@Composable
private fun WorkoutList(
    workout: WorkoutUiState,
    vm: WorkoutViewModel,
    onPickExercise: (swapFor: Long?) -> Unit,
    onOpen: (Open) -> Unit,
) {
    val current = workout.exercises.getOrNull(workout.currentIndex)
    // Opened before their turn, because a machine was taken.
    var opened by rememberSaveable(workout.workoutId) { mutableStateOf(emptySet<Long>()) }
    val parts = listParts(workout, opened)

    // Coming to a workout that is under way, the exercise in play is what the owner needs. Coming back
    // from a page opened over it, the place that was left, which the list remembers by itself.
    var arrived by rememberSaveable(workout.workoutId) { mutableStateOf(false) }
    val startAt = remember { if (workout.currentIndex == 0) 0 else ITEMS_ABOVE_EXERCISES + workout.currentIndex }
    val list = rememberLazyListState(initialFirstVisibleItemIndex = startAt)
    val underAwningPx = with(LocalDensity.current) { UNDER_AWNING.dp.roundToPx() }
    val still = LocalReducedMotion.current
    LaunchedEffect(workout.workoutId) {
        if (!arrived && startAt > 0) list.scrollToItem(startAt, -underAwningPx)
        arrived = true
        vm.restStarts.collect {
            // In a job of its own: a finger on the list stops this scroll, but not the ones after it.
            // The tick was written on another thread, and a list scrolls on the main one.
            launch(Dispatchers.Main) { if (still) list.scrollToItem(0) else list.animateScrollToItem(0) }
        }
    }

    LazyColumn(Modifier.fillMaxSize(), list, PaddingValues(bottom = BOTTOM_PADDING.dp)) {
        item("pier") {
            val rest by vm.rest.collectAsStateWithLifecycle()
            PierScene(
                restSec = current?.restSec ?: DEFAULT_REST_SEC,
                rest = rest,
                clock = vm::nowMs,
                onReelIn = vm::skipRest,
                onOverSeen = vm::restSeen,
                onClockSetBack = vm::clockSetBack,
            )
        }
        item("numbers") { WorkoutHud(workout.startedAtMs, workout.volumeKg, workout.doneSets, workout.totalSets, workout.xp) }
        items(parts, key = { it.key }) { part ->
            when (part) {
                is ListPart.Waiting -> UpNext(part.blocks) { opened += it.workoutExerciseId }
                is ListPart.InFull -> {
                    val block = part.block
                    ExerciseSection(
                        block = block,
                        currentSetId = if (block === current) block.sets.firstOrNull { !it.done }?.id else null,
                        askSetId = workout.askValueSetId,
                        onOptions = { set -> onOpen(Open.Options(set.id)) },
                        onNumber = { set, field -> onOpen(Open.Number(set.id, field)) },
                        onTick = { set -> if (set.done) vm.untick(set.id) else vm.tick(set.id) },
                        onSettings = { onOpen(Open.Settings(block.exerciseId)) },
                        onAddSet = { vm.addSet(block.workoutExerciseId) },
                        onSwap = { onPickExercise(block.workoutExerciseId) },
                    )
                }
            }
        }
        item("add exercise") {
            Box(Modifier.artColumn().padding(start = 16.dp, top = 18.dp, end = 16.dp)) {
                PixelButton("+ Add exercise", { onPickExercise(null) }, Modifier.fillMaxWidth())
            }
        }
    }
}

private sealed interface ListPart {
    val key: String

    data class InFull(val block: ExerciseBlock) : ListPart {
        override val key = "exercise ${block.workoutExerciseId}"
    }

    /** Neighbours that are still to come, under one heading. */
    data class Waiting(val blocks: List<ExerciseBlock>) : ListPart {
        override val key = "up next ${blocks.first().workoutExerciseId}"
    }
}

/**
 * The exercises in their order. In full are the current one, those already worked on, so that they
 * can be corrected, and those in [opened].
 */
private fun listParts(workout: WorkoutUiState, opened: Set<Long>): List<ListPart> = buildList {
    var waiting = emptyList<ExerciseBlock>()
    workout.exercises.forEachIndexed { index, block ->
        if (index <= workout.currentIndex || block.workoutExerciseId in opened || block.sets.any { it.done }) {
            if (waiting.isNotEmpty()) add(ListPart.Waiting(waiting))
            waiting = emptyList()
            add(ListPart.InFull(block))
        } else {
            waiting = waiting + block
        }
    }
    if (waiting.isNotEmpty()) add(ListPart.Waiting(waiting))
}

/** The dialogs about removing a set. Each closes by itself if the set is gone. */
@Composable
private fun RemovalDialog(
    workout: WorkoutUiState,
    shown: Open.AboutSet,
    onToggleWarmup: () -> Unit,
    onRemove: (Confirmed?) -> Unit,
    onClose: () -> Unit,
) {
    val block = workout.exercises.find { block -> block.sets.any { it.id == shown.setId } } ?: return CloseNow(onClose)
    when (shown) {
        is Open.Options -> SetOptionsDialog(
            set = block.sets.first { it.id == shown.setId },
            onToggleWarmup = onToggleWarmup,
            onRemove = { onRemove(null) },
            onDismiss = onClose,
        )
        is Open.RemoveLoggedSet -> RemoveLoggedSetDialog(
            onRemove = { onRemove(Confirmed.LoggedSet) },
            onDismiss = onClose,
        )
        is Open.RemoveExercise -> {
            val loggedSets = block.sets.count { it.done }
            // A tick that comes in late makes this another question, which takes no taps at first either.
            key(loggedSets) {
                RemoveExerciseDialog(
                    name = block.name,
                    loggedSets = loggedSets,
                    onRemove = { onRemove(Confirmed.Exercise(loggedSets)) },
                    onDismiss = onClose,
                )
            }
        }
    }
}

/** For a dialog whose set is gone. */
@Composable
private fun CloseNow(onClose: () -> Unit) = LaunchedEffect(Unit) { onClose() }

/** The keypad for one number of one set. It closes by itself if the set is gone. */
@Composable
private fun SetKeypad(workout: WorkoutUiState, cell: Open.Number, vm: WorkoutViewModel, onClose: () -> Unit) {
    val set = workout.exercises.flatMap { it.sets }.find { it.id == cell.setId }
    if (set == null) return CloseNow(onClose)
    val perf = set.perf
    val (mode, initial) = when (cell.field) {
        SetField.WEIGHT -> KeypadMode.Kg to perf.weightKg?.let(NumberEntry::formatKg)
        SetField.REPS -> KeypadMode.Reps to perf.reps?.toString()
        SetField.SECONDS -> KeypadMode.Seconds to perf.durationSec?.toString()
    }
    Keypad(
        mode = mode,
        initial = initial.orEmpty(),
        onDone = {
            val edited = perf.with(cell.field, it)
            vm.edit(set.id, edited.weightKg, edited.reps, edited.durationSec)
            onClose()
        },
        onDismiss = onClose,
        // The view model would refuse to empty a done set; the keypad says so on the spot.
        accepts = { !set.done || perf.with(cell.field, it).canBeTicked() },
    )
}

private fun SetPerf.with(field: SetField, text: String): SetPerf = when (field) {
    SetField.WEIGHT -> copy(weightKg = NumberEntry.parseKg(text))
    SetField.REPS -> copy(reps = NumberEntry.parseReps(text))
    SetField.SECONDS -> copy(durationSec = NumberEntry.parseReps(text))
}

@Composable
private fun NoWorkout() = Box(Modifier.artColumn().padding(start = 16.dp, top = 30.dp, end = 16.dp)) {
    PixelPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            PixelText("No workout in progress", PixelType.m.copy(textAlign = TextAlign.Center))
            PixelText("Start one from Today", PixelType.s.copy(textAlign = TextAlign.Center))
        }
    }
}
