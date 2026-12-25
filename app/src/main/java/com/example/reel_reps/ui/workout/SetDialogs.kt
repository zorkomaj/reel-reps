package com.example.reel_reps.ui.workout

import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.example.reel_reps.core.logging.NumberEntry
import com.example.reel_reps.core.logging.SetPerf
import com.example.reel_reps.ui.pixel.Keypad
import com.example.reel_reps.ui.pixel.KeypadMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

/** What can be open over the cards of a workout. */
internal sealed interface Open {
    /** Shown by [SetDialog], for a workout in progress and a finished one alike. */
    sealed interface AboutSets : Open

    data class Number(val setId: Long, val field: SetField) : AboutSets

    sealed interface AboutSet : AboutSets {
        val setId: Long
    }

    data class Options(override val setId: Long) : AboutSet
    data class RemoveLoggedSet(override val setId: Long) : AboutSet

    /** The set is the last one of its exercise. */
    data class RemoveExercise(override val setId: Long) : AboutSet

    /** The set is the only one of a finished workout. */
    data object LastOfWorkout : AboutSets

    data object NotSaved : AboutSets

    data class Settings(val exerciseId: String) : Open

    /** The end of the workout. What there is to ask depends on the sets as they are now. */
    data object Finish : Open
}

/** What is open now, and the way from one question about a set to the next. */
internal class SetDialogs(private val changes: SetChanges, private val scope: CoroutineScope) {
    var open by mutableStateOf<Open?>(null)
    private var removing = false

    /** What was open stays until the answer is there, and gives way to the question if there is one. */
    fun removeSet(setId: Long, confirmed: Confirmed?) {
        if (removing) return
        removing = true
        val asked = open
        scope.launch(Dispatchers.Main) {
            val next = try {
                when (changes.removeSet(setId, confirmed)) {
                    Removal.Removed -> null
                    Removal.AskAboutLoggedSet -> Open.RemoveLoggedSet(setId)
                    Removal.AskAboutExercise -> Open.RemoveExercise(setId)
                    Removal.LastOfWorkout -> Open.LastOfWorkout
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
}

@Composable
internal fun rememberSetDialogs(changes: SetChanges): SetDialogs {
    val scope = rememberCoroutineScope()
    return remember(changes, scope) { SetDialogs(changes, scope) }
}

@Composable
internal fun SetDialog(workout: WorkoutUiState, shown: Open.AboutSets, dialogs: SetDialogs, changes: SetChanges) {
    val close = { dialogs.open = null }
    when (shown) {
        is Open.Number -> SetKeypad(workout, shown, changes, close)
        is Open.AboutSet -> RemovalDialog(
            workout = workout,
            shown = shown,
            onToggleWarmup = {
                changes.toggleWarmup(shown.setId)
                close()
            },
            onRemove = { dialogs.removeSet(shown.setId, it) },
            onClose = close,
        )
        Open.LastOfWorkout -> LastSetDialog(close)
        Open.NotSaved -> NotSavedDialog(close)
    }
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
private fun SetKeypad(workout: WorkoutUiState, cell: Open.Number, changes: SetChanges, onClose: () -> Unit) {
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
            changes.edit(set.id, edited.weightKg, edited.reps, edited.durationSec)
            onClose()
        },
        onDismiss = onClose,
        // The view model would refuse to empty a done set; the keypad says so on the spot.
        accepts = { !set.done || perf.mayBecome(perf.with(cell.field, it)) },
    )
}

private fun SetPerf.with(field: SetField, text: String): SetPerf = when (field) {
    SetField.WEIGHT -> copy(weightKg = NumberEntry.parseKg(text))
    SetField.REPS -> copy(reps = NumberEntry.parseReps(text))
    SetField.SECONDS -> copy(durationSec = NumberEntry.parseReps(text))
}
