package com.example.reel_reps.ui.backroom

import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.reel_reps.data.BackupState
import com.example.reel_reps.data.isBusy
import com.example.reel_reps.ui.pixel.AwningStripe
import com.example.reel_reps.ui.pixel.ButtonVariant
import com.example.reel_reps.ui.pixel.ClearFocusBehind
import com.example.reel_reps.ui.pixel.OverlayGround
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelButton
import com.example.reel_reps.ui.pixel.PixelDialog
import com.example.reel_reps.ui.pixel.PixelOverlay
import com.example.reel_reps.ui.pixel.PixelPanel
import com.example.reel_reps.ui.pixel.PixelText
import com.example.reel_reps.ui.pixel.PixelType
import com.example.reel_reps.ui.shell.SubPageList
import kotlinx.coroutines.flow.StateFlow

/**
 * Saves everything to a file of the owner's choice, and puts such a file back. The restore itself is
 * covered by [RestoringPlate], which the shell draws over every screen.
 */
@Composable
fun BackupScreen(vm: BackupViewModel, stripe: AwningStripe, onBack: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val workoutInProgress by vm.workoutInProgress.collectAsStateWithLifecycle()
    val turn = remember { PickerTurn() }
    val saving = rememberDocumentPicker(remember { CreateDocument("application/json") }, turn, vm::save)
    // Every type, because not every app that hands over a file knows it for JSON.
    val opening = rememberDocumentPicker(remember { OpenDocument() }, turn, vm::read)

    SubPageList("Backup", stripe, onBack) {
        item { SavePlate(state, saving.isMissing, vm) { saving.open(vm.suggestedName()) } }
        item { RestorePlate(state, opening.isMissing, vm) { opening.open(arrayOf("*/*")) } }
    }
    (state as? BackupState.Read)?.takeIf { it.asking }?.let {
        PixelDialog(
            title = "Replace everything?",
            message = replaceQuestion(it.summary, workoutInProgress, vm.zone),
            confirmText = "Restore",
            onConfirm = vm::restore,
            dismissText = "Cancel",
            onDismiss = vm::keep,
        )
    }
}

@Composable
private fun SavePlate(state: BackupState, noPicker: Boolean, vm: BackupViewModel, onSave: () -> Unit) =
    Plate("Save a backup") {
        Paragraph("One file with your workouts, routines, own exercises, exercise settings, measurements, steps, casts, fish and aquarium. Keep a copy somewhere else than on this phone.")
        PlateButton(if (state == BackupState.Saving) "Saving..." else "Save backup", onSave, enabled = !state.isBusy, ButtonVariant.Go)
        when (state) {
            is BackupState.Saved -> {
                Outcome(savedText(state.name))
                Contents(contents(state.summary, vm.zone))
            }
            BackupState.Unchecked -> Problem(
                "The backup was written, but could not be checked. Pick it below to see what is in it before you rely on it.",
            )
            is BackupState.NotSaved -> Problem(failureText("Could not save the backup.", state.fileLeft, state.olderLost))
            else -> if (noPicker) Problem(NO_PICKER)
        }
    }

@Composable
private fun RestorePlate(state: BackupState, noPicker: Boolean, vm: BackupViewModel, onPick: () -> Unit) =
    Plate("Restore a backup") {
        Paragraph("Puts a saved file back in place of everything in the app. You see what is in it first.")
        PlateButton(if (state == BackupState.Reading) "Reading..." else "Pick a file", onPick, enabled = !state.isBusy)
        when (state) {
            is BackupState.Read -> {
                Outcome("This backup holds:")
                Contents(contents(state.summary, vm.zone))
                if (!state.summary.hasGame) Paragraph(NO_FISH_IN_FILE)
                PlateButton("Restore this backup", vm::ask, variant = ButtonVariant.Go)
            }
            is BackupState.Refused -> {
                Problem(state.reason)
                Paragraph("Nothing was changed.")
            }
            is BackupState.Restored -> {
                Outcome("Restored. The app now holds:")
                Contents(contents(state.result))
                if (!state.result.hasGame) Paragraph(FISH_KEPT)
            }
            else -> if (noPicker) Problem(NO_PICKER)
        }
    }

/** A button across a plate. Its outline and shadow need the room below. */
@Composable
internal fun PlateButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    variant: ButtonVariant = ButtonVariant.Default,
) = PixelButton(text, onClick, Modifier.fillMaxWidth().padding(start = 4.dp, top = 16.dp, end = 4.dp, bottom = 8.dp), variant, enabled)

/** How something ended. A screen reader says it as soon as it is there. */
@Composable
internal fun Outcome(text: String) = PixelText(
    text,
    PixelType.s,
    Modifier.padding(top = 10.dp).semantics { liveRegion = LiveRegionMode.Polite },
)

@Composable
internal fun Problem(text: String) = PixelText(
    text,
    PixelType.s.copy(color = Pal.wine),
    Modifier.padding(top = 10.dp).semantics { liveRegion = LiveRegionMode.Polite },
)

@Composable
private fun Contents(rows: List<Pair<String, String>>) = Column(Modifier.padding(top = 4.dp)) {
    for ((label, value) in rows) {
        Row(
            Modifier.fillMaxWidth().padding(top = 4.dp).semantics(mergeDescendants = true) {},
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PixelText(label, PixelType.s.copy(color = Pal.brown), Modifier.weight(1f))
            PixelText(value, PixelType.s)
        }
    }
}

/**
 * Covers the whole app while a restore runs, whatever screen is open. There is nothing on it to tap,
 * and system back does nothing.
 */
@Composable
fun RestoringPlate(states: StateFlow<BackupState>) {
    val state by states.collectAsStateWithLifecycle()
    if (state != BackupState.Restoring) return
    PixelOverlay {
        ClearFocusBehind()
        OverlayGround("Restoring", onBack = {}, contentAlignment = Alignment.Center) {
            PixelPanel(Modifier.width(372.dp)) {
                Column(Modifier.fillMaxWidth().padding(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 20.dp)) {
                    PixelText("Restoring your backup", PixelType.m, Modifier.semantics { heading() })
                    PixelText("This takes a moment. Leave the app open.", PixelType.s, Modifier.padding(top = 8.dp))
                }
            }
        }
    }
}
