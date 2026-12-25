package com.example.reel_reps.ui.backroom

import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.reel_reps.data.ExportState
import com.example.reel_reps.ui.pixel.AwningStripe
import com.example.reel_reps.ui.pixel.ButtonVariant
import com.example.reel_reps.ui.pixel.FormLabel
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelSwitch
import com.example.reel_reps.ui.pixel.PixelText
import com.example.reel_reps.ui.pixel.PixelType
import com.example.reel_reps.ui.pixel.fieldFrame
import com.example.reel_reps.ui.shell.SubPageList
import java.time.LocalDate

/** Writes workouts to a file that Hevy may import. */
@Composable
fun ExportScreen(vm: ExportViewModel, stripe: AwningStripe, onBack: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val job by vm.job.collectAsStateWithLifecycle()
    var choosing by remember { mutableStateOf<LocalDate?>(null) }
    val picker = rememberDocumentPicker(remember { CreateDocument("text/csv") }, remember { PickerTurn() }, vm::export)

    SubPageList("Export", stripe, onBack) {
        val shown = state ?: return@SubPageList
        item {
            Plate("Export for Hevy") {
                Paragraph("Writes your finished workouts to a file for Hevy. Nothing in this app changes.")
                Choices(shown, vm) { choosing = shown.from }
                PlateButton(
                    text = if (job == ExportState.Writing) "Exporting..." else "Export",
                    onClick = { picker.open(exportFileName(vm.today)) },
                    enabled = job != ExportState.Writing && shown.workouts > 0,
                    variant = ButtonVariant.Go,
                )
                when (val ended = job) {
                    is ExportState.Written -> {
                        Outcome(savedText(ended.name))
                        Paragraph("It holds ${workoutsText(ended.workouts)}.")
                    }
                    ExportState.Unchecked ->
                        Problem("The file was written, but could not be checked. Open it before you rely on it.")
                    is ExportState.NotWritten ->
                        Problem(failureText("Could not write the file.", ended.fileLeft, ended.olderLost))
                    else -> if (picker.isMissing) Problem(NO_PICKER)
                }
            }
        }
        item {
            Plate("In Hevy") {
                Paragraph("It is not proven that Hevy accepts this file until you have tried it.")
                Paragraph("Look in Hevy's settings for Export & Import Data, then Import Strong CSV.")
            }
        }
    }
    choosing?.let { from ->
        DateForm(
            title = "Export from",
            initial = from,
            latest = vm.today,
            onDone = {
                vm.setFrom(it)
                choosing = null
            },
            onDismiss = { choosing = null },
        )
    }
}

@Composable
private fun Choices(state: ExportUiState, vm: ExportViewModel, onFrom: () -> Unit) {
    if (state.from != null) {
        FormLabel("From")
        FromBox(shortDateText(state.from), onFrom)
    }
    PixelSwitch("Only workouts logged in this app", state.onlyLoggedHere, vm::setOnlyLoggedHere, Modifier.padding(top = 12.dp))
    PixelSwitch("Other layout, if Hevy refused the file", state.otherLayout, vm::setOtherLayout)
    PixelText(
        if (state.workouts == 0) "No workouts to export." else "${workoutsText(state.workouts)} to export.",
        PixelType.s,
        Modifier.padding(top = 10.dp),
    )
}

/** Looks and works like the rest box of an exercise. */
@Composable
private fun FromBox(date: String, onClick: () -> Unit) = Box(
    Modifier
        .padding(horizontal = 4.dp)
        .fillMaxWidth()
        .height(48.dp)
        .clickable(interactionSource = null, indication = null, role = Role.Button, onClickLabel = "Change", onClick = onClick)
        .semantics {
            contentDescription = "From"
            stateDescription = date
        }
        .drawBehind { fieldFrame(Pal.sand, marked = false) },
    contentAlignment = Alignment.Center,
) {
    PixelText(date, PixelType.l, maxLines = 1)
}
