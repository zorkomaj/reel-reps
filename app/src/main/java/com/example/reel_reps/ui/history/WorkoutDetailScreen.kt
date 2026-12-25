package com.example.reel_reps.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.reel_reps.ui.pixel.AwningStripe
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelButton
import com.example.reel_reps.ui.pixel.PixelDialog
import com.example.reel_reps.ui.pixel.PixelPanel
import com.example.reel_reps.ui.pixel.PixelText
import com.example.reel_reps.ui.pixel.PixelType
import com.example.reel_reps.ui.pixel.artColumn
import com.example.reel_reps.ui.pixel.noTapsAtFirst
import com.example.reel_reps.ui.records.LIST_BOTTOM
import com.example.reel_reps.ui.records.LIST_TOP
import com.example.reel_reps.ui.records.PLATE_SIDE
import com.example.reel_reps.ui.records.SIGN_BESIDE_BACK
import com.example.reel_reps.ui.records.TitleBar
import com.example.reel_reps.ui.shell.BackButton
import com.example.reel_reps.ui.shell.ScreenFrame

private enum class Question { SAVE, DELETE }

/** A finished workout to read. [onEdit] opens its edit mode. [onBack] is also called once it is deleted. */
@Composable
fun WorkoutDetailScreen(vm: WorkoutDetailViewModel, onEdit: () -> Unit, onBack: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val saving by vm.saving.collectAsStateWithLifecycle()
    var question by remember { mutableStateOf<Question?>(null) }

    ScreenFrame(
        title = state?.summary?.title.orEmpty(),
        stripe = AwningStripe.Records,
        // At the same place as the one of the edit mode, which a double tap may have closed.
        trailing = { Box(Modifier.noTapsAtFirst()) { BackButton(onBack) } },
        signMaxWidth = SIGN_BESIDE_BACK,
    ) {
        val workout = state ?: return@ScreenFrame
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = LIST_TOP.dp, bottom = LIST_BOTTOM.dp)) {
            item(key = "summary") {
                WorkoutPlate(workout.summary, content = { Note(workout.note, Modifier.padding(horizontal = 10.dp)) })
            }
            items(workout.exercises, key = { it.id }) { ExercisePlate(it) }
            item(key = "buttons") { Buttons(saving, onEdit, onAsk = { question = it }) }
        }
    }

    val workout = state ?: return
    val title = workout.summary.title
    when (question) {
        null -> Unit
        Question.SAVE -> PixelDialog(
            title = "Save as routine?",
            message = "A routine named \"${workout.routineName}\" is added, with these exercises and their number of working sets.",
            confirmText = "Save",
            onConfirm = {
                question = null
                vm.saveAsRoutine(workout.routineName)
            },
            dismissText = "Cancel",
            onDismiss = { question = null },
        )
        Question.DELETE -> PixelDialog(
            title = "Delete workout?",
            message = "\"$title\" of ${workout.summary.date} is deleted for good. " +
                "Your records and previous values are worked out again without it.",
            confirmText = "Delete",
            onConfirm = {
                question = null
                vm.delete()
                onBack()
            },
            dismissText = "Keep",
            onDismiss = { question = null },
        )
    }
}

@Composable
private fun Note(text: String, modifier: Modifier = Modifier) {
    if (text.isNotBlank()) PixelText(text, PixelType.s.copy(color = Pal.brown), modifier.padding(top = 8.dp))
}

@Composable
private fun ExercisePlate(exercise: LoggedExercise) = Box(
    Modifier.artColumn().padding(start = PLATE_SIDE.dp, end = PLATE_SIDE.dp, bottom = 20.dp),
) {
    PixelPanel(Modifier.fillMaxWidth()) {
        Column {
            TitleBar(exercise.name)
            if (exercise.note.isNotBlank()) Note(exercise.note, Modifier.padding(start = 10.dp, end = 10.dp, bottom = 8.dp))
            Line(Pal.ink)
            SetLine(Modifier.background(Pal.sand).height(20.dp)) {
                PixelText("Set", PixelType.s, maxLines = 1)
                PixelText(exercise.heading, PixelType.s, maxLines = 1)
            }
            Line(Pal.ink)
            exercise.sets.forEachIndexed { index, set ->
                if (index > 0) Line(Pal.peach)
                SetLine(Modifier.height(36.dp).semantics(mergeDescendants = true) {}) {
                    PixelText(set.name, PixelType.s, maxLines = 1)
                    PixelText(set.value, PixelType.m, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun SetLine(modifier: Modifier, content: @Composable () -> Unit) = Row(
    Modifier.fillMaxWidth().then(modifier).padding(horizontal = 10.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
) { content() }

@Composable
private fun Line(color: Color) = Spacer(Modifier.fillMaxWidth().height(2.dp).background(color))

@Composable
private fun Buttons(saving: RoutineSaving, onEdit: () -> Unit, onAsk: (Question) -> Unit) = Column(
    Modifier.artColumn().padding(horizontal = PLATE_SIDE.dp),
    verticalArrangement = Arrangement.spacedBy(18.dp),
) {
    PixelButton("Edit", onEdit, Modifier.fillMaxWidth())
    PixelButton(
        if (saving == RoutineSaving.SAVED) "Saved as routine" else "Save as routine",
        { onAsk(Question.SAVE) },
        Modifier.fillMaxWidth(),
        enabled = saving == RoutineSaving.NOT_SAVED,
    )
    PixelButton("Delete", { onAsk(Question.DELETE) }, Modifier.fillMaxWidth())
}
