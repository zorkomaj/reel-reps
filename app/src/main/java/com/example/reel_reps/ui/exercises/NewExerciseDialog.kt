package com.example.reel_reps.ui.exercises

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.ui.pixel.FilterButton
import com.example.reel_reps.ui.pixel.FormLabel
import com.example.reel_reps.ui.pixel.FormProblem
import com.example.reel_reps.ui.pixel.PixelForm
import com.example.reel_reps.ui.pixel.PixelTextField

/**
 * Asks for all an exercise needs. What is missing or wrong is said when Create is tapped, and
 * [onCreate] is called only if nothing is.
 */
@Composable
fun NewExerciseDialog(
    initialName: String,
    initialGroup: MuscleGroup?,
    problemWith: (name: String) -> String?,
    onCreate: (String, MuscleGroup, SetKind) -> Unit,
    onDismiss: () -> Unit,
) {
    val name = remember { TextFieldState(initialName) }
    var group by remember { mutableStateOf(initialGroup) }
    var kind by remember { mutableStateOf(SetKind.WEIGHT_REPS) }
    var problem by remember { mutableStateOf<String?>(null) }
    var groupMissing by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { snapshotFlow { name.text.toString() }.collect { problem = null } }

    fun create() {
        val chosen = group
        problem = problemWith(name.text.toString())
        groupMissing = chosen == null
        if (problem == null && chosen != null) onCreate(name.text.toString(), chosen, kind)
    }

    PixelForm("New exercise", "Create", ::create, onDismiss) {
        // Without a name there is nothing else to do first; with one, the keyboard would only be in the way.
        val focus = remember { FocusRequester() }
        LaunchedEffect(Unit) { if (initialName.isEmpty()) focus.requestFocus() }
        FormLabel("Name")
        PixelTextField(name, "Name", MAX_EXERCISE_NAME_LENGTH, Modifier.focusRequester(focus), problem = problem)
        FormProblem(problem)
        FormLabel("Muscle group")
        Choices(MuscleGroup.entries, perRow = 3, group, { it.label }) {
            group = it
            groupMissing = false
        }
        FormProblem(if (groupMissing) "Pick a muscle group." else null)
        FormLabel("What a set is")
        Choices(SetKind.entries, perRow = 2, kind, { it.label }) { kind = it }
    }
}

/** All [options] at once, as filter buttons of equal width in rows a finger's width apart. */
@Composable
private fun <T> Choices(options: List<T>, perRow: Int, selected: T?, label: (T) -> String, onSelect: (T) -> Unit) =
    Column(Modifier.selectableGroup().padding(vertical = 2.dp), verticalArrangement = Arrangement.spacedBy(17.dp)) {
        for (row in options.chunked(perRow)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (option in row) {
                    FilterButton(label(option), option == selected, { onSelect(option) }, Modifier.weight(1f))
                }
            }
        }
    }
