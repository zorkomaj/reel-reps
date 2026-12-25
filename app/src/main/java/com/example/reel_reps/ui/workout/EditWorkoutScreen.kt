package com.example.reel_reps.ui.workout

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.reel_reps.ui.history.durationText
import com.example.reel_reps.ui.pixel.AwningStripe
import com.example.reel_reps.ui.pixel.TapGate
import com.example.reel_reps.ui.pixel.noTapsWhileShut
import com.example.reel_reps.ui.records.SIGN_BESIDE_BACK
import com.example.reel_reps.ui.records.dateText
import com.example.reel_reps.ui.shell.BackButton
import com.example.reel_reps.ui.shell.HoldReveals
import com.example.reel_reps.ui.shell.ScreenFrame
import java.time.ZoneId

/** The workout screen's edit mode, for a finished workout: its cards, without all that is about the moment. */
@Composable
fun EditWorkoutScreen(vm: EditWorkoutViewModel, onBack: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val dialogs = rememberSetDialogs(vm)
    // Shut at first, because the second tap of a double tap on Edit is not meant for this page.
    val taps = remember { TapGate() }
    ScreenFrame(
        title = state?.workout?.title.orEmpty(),
        stripe = AwningStripe.Records,
        trailing = { BackButton(onBack) },
        signMaxWidth = SIGN_BESIDE_BACK,
    ) {
        val shown = state ?: return@ScreenFrame
        Box(Modifier.fillMaxSize().noTapsWhileShut(taps)) {
            Cards(shown, vm, onOpen = { dialogs.open = it }, onAddSet = { taps.once { vm.addSet(it) } })
        }
    }
    val workout = state?.workout ?: return
    val notSaved by vm.notSaved.collectAsStateWithLifecycle()
    val open = dialogs.open as? Open.AboutSets
    when {
        open != null -> SetDialog(workout, open, dialogs, vm)
        notSaved -> NotSavedDialog(vm::notSavedSeen)
    }
    if (open != null || notSaved) HoldReveals()
}

@Composable
private fun Cards(
    state: EditWorkoutUiState,
    vm: EditWorkoutViewModel,
    onOpen: (Open) -> Unit,
    onAddSet: (workoutExerciseId: Long) -> Unit,
) {
    val workout = state.workout
    val thumbnails by vm.thumbnails.collectAsStateWithLifecycle()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = UNDER_AWNING.dp, bottom = BOTTOM_PADDING.dp)) {
        item("numbers") {
            FinishedWorkoutHud(
                date = dateText(workout.startedAtMs, ZoneId.systemDefault()),
                volumeKg = workout.volumeKg,
                sets = workout.doneSets,
                duration = durationText(state.endedAtMs - workout.startedAtMs),
            )
        }
        items(workout.exercises, key = { it.workoutExerciseId }) { block ->
            ExerciseSection(
                block = block,
                fish = thumbnails[block.group],
                currentSetId = null,
                askSetId = workout.askValueSetId,
                onOptions = { set -> onOpen(Open.Options(set.id)) },
                onNumber = { set, field -> onOpen(Open.Number(set.id, field)) },
                onTick = null,
                onSettings = null,
                onAddSet = { onAddSet(block.workoutExerciseId) },
                onSwap = null,
            )
        }
    }
}
