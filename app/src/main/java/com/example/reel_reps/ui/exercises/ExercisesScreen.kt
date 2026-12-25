package com.example.reel_reps.ui.exercises

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.reel_reps.core.logging.NumberEntry
import com.example.reel_reps.data.db.ExerciseEntity
import com.example.reel_reps.ui.pixel.AwningStripe
import com.example.reel_reps.ui.pixel.FormBox
import com.example.reel_reps.ui.pixel.FormLabel
import com.example.reel_reps.ui.pixel.Keypad
import com.example.reel_reps.ui.pixel.KeypadMode
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelForm
import com.example.reel_reps.ui.pixel.PixelText
import com.example.reel_reps.ui.pixel.PixelTextField
import com.example.reel_reps.ui.pixel.PixelType
import com.example.reel_reps.ui.workout.restText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** What fits on the chip of the exercise's header in a workout, in one line. */
private const val MAX_NOTE_LENGTH = 40

/** The library to look through. Choosing an exercise opens its settings. */
@Composable
fun ExercisesScreen(vm: ExercisePickerViewModel, stripe: AwningStripe, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var shown by remember { mutableStateOf<ExerciseEntity?>(null) }
    var loading by remember { mutableStateOf(false) }
    ExercisePickerScreen(
        vm = vm,
        title = "Exercises",
        stripe = stripe,
        onPicked = { id ->
            // A second row can be tapped before the settings of the first are there.
            if (!loading && shown == null) {
                loading = true
                scope.launch(Dispatchers.Main) {
                    try {
                        shown = vm.get(id)
                    } finally {
                        loading = false
                    }
                }
            }
        },
        onBack = onBack,
    )
    shown?.let { exercise ->
        key(exercise.id) {
            ExerciseSettingsDialog(
                exercise = exercise,
                onSave = { restSec, note ->
                    vm.saveSettings(exercise.id, restSec, note)
                    shown = null
                },
                onDismiss = { shown = null },
            )
        }
    }
}

/** The keypad takes the place of the form while it is open, and what the form holds is kept. */
@Composable
fun ExerciseSettingsDialog(exercise: ExerciseEntity, onSave: (restSec: Int, note: String) -> Unit, onDismiss: () -> Unit) {
    var restSec by remember { mutableIntStateOf(exercise.restSec) }
    val note = remember { TextFieldState(exercise.settingsNote) }
    var typing by remember { mutableStateOf(false) }
    if (typing) {
        Keypad(
            mode = KeypadMode.Seconds,
            initial = "$restSec",
            onDone = {
                restSec = NumberEntry.parseReps(it) ?: restSec
                typing = false
            },
            onDismiss = { typing = false },
        )
        return
    }
    PixelForm(exercise.name, "Save", { onSave(restSec, note.text.toString()) }, onDismiss) {
        FormLabel("Rest between sets")
        FormBox("Rest between sets", if (restSec == 0) "No rest timer" else restText(restSec)) { typing = true }
        PixelText(
            "Tap to change it, in seconds. 0 means no rest timer.",
            PixelType.s.copy(color = Pal.brown),
            Modifier.padding(top = 4.dp),
        )
        FormLabel("Machine settings")
        PixelTextField(note, "Machine settings", MAX_NOTE_LENGTH, placeholder = "Seat, pin, grip")
    }
}
