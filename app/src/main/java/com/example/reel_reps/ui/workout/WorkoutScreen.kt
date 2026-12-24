package com.example.reel_reps.ui.workout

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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.example.reel_reps.ui.pixel.PixelButton
import com.example.reel_reps.ui.pixel.PixelHeaderButton
import com.example.reel_reps.ui.pixel.PixelPanel
import com.example.reel_reps.ui.pixel.PixelText
import com.example.reel_reps.ui.pixel.PixelType
import com.example.reel_reps.ui.pixel.artColumn
import com.example.reel_reps.ui.shell.ScreenFrame
import kotlinx.coroutines.Dispatchers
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

private sealed interface Open {
    data class Number(val setId: Long, val field: SetField) : Open
    data class Settings(val exerciseId: String) : Open
    data class Finish(val untickedSets: Int) : Open
    data object Discard : Open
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
    var open by remember { mutableStateOf<Open?>(null) }

    fun finish() {
        open = null
        leaving = true
        // Navigation needs the main thread; the write queue answers from another one.
        scope.launch(Dispatchers.Main) {
            vm.finish()
            onFinished()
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
                val unticked = sets.count { !it.done }
                when {
                    unticked == sets.size -> open = Open.Discard
                    unticked > 0 -> open = Open.Finish(unticked)
                    else -> finish()
                }
            })
        },
    ) {
        WorkoutList(workout, vm, onPickExercise, onOpen = { open = it })
    }
    when (val shown = open) {
        null -> Unit
        is Open.Number -> SetKeypad(workout, shown, vm) { open = null }
        is Open.Settings -> SettingsDialog(
            initial = workout.exercises.find { it.exerciseId == shown.exerciseId }?.settingsNote.orEmpty(),
            onSave = {
                vm.setSettingsNote(shown.exerciseId, it)
                open = null
            },
            onDismiss = { open = null },
        )
        is Open.Finish -> FinishDialog(shown.untickedSets, onFinish = ::finish, onDismiss = { open = null })
        Open.Discard -> DiscardDialog(
            onDiscard = {
                open = null
                leaving = true
                vm.discard()
                onFinished()
            },
            onDismiss = { open = null },
        )
    }
}

@Composable
private fun WorkoutList(
    workout: WorkoutUiState,
    vm: WorkoutViewModel,
    onPickExercise: (swapFor: Long?) -> Unit,
    onOpen: (Open) -> Unit,
) {
    val current = workout.exercises.getOrNull(workout.currentIndex)
    // Exercises already worked on stay in full above the current one, so that they can be corrected.
    val lastShown = maxOf(workout.currentIndex, workout.exercises.indexOfLast { block -> block.sets.any { it.done } })
    val shown = workout.exercises.take(lastShown + 1)
    val upNext = workout.exercises.drop(lastShown + 1)

    // Coming back in the middle of a workout, the exercise in play is what the owner needs.
    val startAt = remember { if (workout.currentIndex == 0) 0 else ITEMS_ABOVE_EXERCISES + workout.currentIndex }
    val list = rememberLazyListState(initialFirstVisibleItemIndex = startAt)
    val underAwningPx = with(LocalDensity.current) { UNDER_AWNING.dp.roundToPx() }
    LaunchedEffect(Unit) { if (startAt > 0) list.scrollToItem(startAt, -underAwningPx) }

    LazyColumn(Modifier.fillMaxSize(), list, PaddingValues(bottom = BOTTOM_PADDING.dp)) {
        item { PierScene("Next rest", restText(current?.restSec ?: DEFAULT_REST_SEC)) }
        item { WorkoutHud(workout.startedAtMs, workout.volumeKg, workout.doneSets, workout.totalSets, workout.xp) }
        items(shown, key = { it.workoutExerciseId }) { block ->
            ExerciseSection(
                block = block,
                currentSetId = if (block === current) block.sets.firstOrNull { !it.done }?.id else null,
                askSetId = workout.askValueSetId,
                onNumber = { set, field -> onOpen(Open.Number(set.id, field)) },
                onTick = { set -> if (set.done) vm.untick(set.id) else vm.tick(set.id) },
                onSettings = { onOpen(Open.Settings(block.exerciseId)) },
                onAddSet = { vm.addSet(block.workoutExerciseId) },
                onSwap = { onPickExercise(block.workoutExerciseId) },
            )
        }
        if (upNext.isNotEmpty()) item { UpNext(upNext) }
        item {
            Box(Modifier.artColumn().padding(start = 16.dp, top = 18.dp, end = 16.dp)) {
                PixelButton("+ Add exercise", { onPickExercise(null) }, Modifier.fillMaxWidth())
            }
        }
    }
}

/** The keypad for one number of one set. It closes by itself if the set is gone. */
@Composable
private fun SetKeypad(workout: WorkoutUiState, cell: Open.Number, vm: WorkoutViewModel, onClose: () -> Unit) {
    val set = workout.exercises.flatMap { it.sets }.find { it.id == cell.setId }
    if (set == null) {
        LaunchedEffect(Unit) { onClose() }
        return
    }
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
