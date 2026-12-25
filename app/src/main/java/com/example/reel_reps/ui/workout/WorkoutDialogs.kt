package com.example.reel_reps.ui.workout

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.contextmenu.provider.LocalTextContextMenuDropdownProvider
import androidx.compose.foundation.text.contextmenu.provider.LocalTextContextMenuToolbarProvider
import androidx.compose.foundation.text.contextmenu.provider.TextContextMenuDataProvider
import androidx.compose.foundation.text.contextmenu.provider.TextContextMenuProvider
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.example.reel_reps.ui.pixel.ButtonVariant
import com.example.reel_reps.ui.pixel.OverlayGround
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelButton
import com.example.reel_reps.ui.pixel.PixelDialog
import com.example.reel_reps.ui.pixel.PixelMenu
import com.example.reel_reps.ui.pixel.PixelOverlay
import com.example.reel_reps.ui.pixel.PixelPanel
import com.example.reel_reps.ui.pixel.PixelText
import com.example.reel_reps.ui.pixel.PixelType
import com.example.reel_reps.ui.pixel.numberFrame

/** What fits on the chip of the exercise's header, in one line. */
private const val MAX_SETTINGS_LENGTH = 40

@Composable
fun FinishDialog(untickedSets: Int, onFinish: () -> Unit, onDismiss: () -> Unit) = PixelDialog(
    title = "Finish workout?",
    message = untickedText(untickedSets),
    confirmText = "Finish",
    onConfirm = onFinish,
    dismissText = "Go back",
    onDismiss = onDismiss,
)

@Composable
fun DiscardDialog(onDiscard: () -> Unit, onDismiss: () -> Unit) = PixelDialog(
    title = "Discard workout?",
    message = "No set is ticked, so there is nothing to save. This cannot be undone.",
    confirmText = "Discard",
    onConfirm = onDiscard,
    dismissText = "Go back",
    onDismiss = onDismiss,
)

/** What can be done with one set, beyond its numbers and its tick. */
@Composable
fun SetOptionsDialog(set: SetRow, onToggleWarmup: () -> Unit, onRemove: () -> Unit, onDismiss: () -> Unit) = PixelMenu(
    title = setName(set.label),
    options = listOf(
        (if (set.label == WARMUP_LABEL) "Working set" else "Warm-up set") to onToggleWarmup,
        "Remove set" to onRemove,
    ),
    dismissText = "Close",
    onDismiss = onDismiss,
)

@Composable
fun RemoveLoggedSetDialog(onRemove: () -> Unit, onDismiss: () -> Unit) = PixelDialog(
    title = "Remove set?",
    message = "This set is logged. Remove it?",
    confirmText = "Remove",
    onConfirm = onRemove,
    dismissText = "Keep",
    onDismiss = onDismiss,
)

/** Asked instead when the set is the exercise's last one. */
@Composable
fun RemoveExerciseDialog(name: String, loggedSets: Int, onRemove: () -> Unit, onDismiss: () -> Unit) = PixelDialog(
    title = "Remove exercise?",
    message = removeExerciseText(name, loggedSets),
    confirmText = "Remove",
    onConfirm = onRemove,
    dismissText = "Keep",
    onDismiss = onDismiss,
)

/** Instead of a question, when nothing would be left of a finished workout. */
@Composable
fun LastSetDialog(onDismiss: () -> Unit) = PixelMenu(
    title = "Delete the workout from its page instead.",
    options = emptyList(),
    dismissText = "OK",
    onDismiss = onDismiss,
)

@Composable
fun NotSavedDialog(onDismiss: () -> Unit) = PixelMenu(
    title = "Could not save. Try again.",
    options = emptyList(),
    dismissText = "OK",
    onDismiss = onDismiss,
)

/**
 * Says what the notifications are for before Android asks. The rest runs with either answer. Android
 * is asked only once: it would refuse a second request while its question is still open.
 */
@Composable
fun NotificationsDialog(onAnswered: () -> Unit) {
    var asked by remember { mutableStateOf(false) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onAnswered() }
    PixelDialog(
        title = "Rest notifications?",
        message = "They count down your rest and say when it is over, also while the app is closed. " +
            "No sound. Android asks next.",
        confirmText = "Allow",
        onConfirm = {
            if (!asked) request.launch(Manifest.permission.POST_NOTIFICATIONS)
            asked = true
        },
        dismissText = "Not now",
        onDismiss = onAnswered,
    )
}

/** One line about the machine. It stands high, so that the keyboard does not reach it. */
@Composable
fun SettingsDialog(initial: String, onSave: (String) -> Unit, onDismiss: () -> Unit) = PixelOverlay {
    var value by remember { mutableStateOf(TextFieldValue(initial, TextRange(initial.length))) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val save = { onSave(value.text.trim()) }
    OverlayGround("Machine settings", onBack = onDismiss, contentAlignment = Alignment.TopCenter) {
        Box(Modifier.padding(top = 120.dp)) {
            PixelPanel(Modifier.width(372.dp).pointerInput(Unit) { detectTapGestures {} }) {
                Column(Modifier.padding(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 20.dp)) {
                    PixelText("Machine settings", PixelType.m, Modifier.semantics { heading() })
                    // The one place where the kit's PixelText cannot be used: it does not take input.
                    KitTextInput {
                        BasicTextField(
                            value = value,
                            onValueChange = {
                                // A longer note from elsewhere can still be made shorter.
                                if (it.text.length <= maxOf(MAX_SETTINGS_LENGTH, value.text.length)) value = it
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp)
                                .height(48.dp)
                                .focusRequester(focus)
                                .semantics { contentDescription = "Machine settings" },
                            textStyle = PixelType.s,
                            singleLine = true,
                            cursorBrush = SolidColor(Pal.ink),
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences,
                                imeAction = ImeAction.Done,
                            ),
                            keyboardActions = KeyboardActions(onDone = { save() }),
                            decorationBox = { field ->
                                Box(
                                    Modifier
                                        .drawBehind {
                                            drawRect(Pal.sand)
                                            numberFrame(marked = false)
                                        }
                                        .padding(start = 10.dp, top = 4.dp, end = 10.dp),
                                    contentAlignment = Alignment.CenterStart,
                                ) { field() }
                            },
                        )
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(top = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        PixelButton("Cancel", onDismiss, Modifier.weight(1f))
                        PixelButton("Save", save, Modifier.weight(1f), ButtonVariant.Go)
                    }
                }
            }
        }
    }
}

/**
 * The kit's colours for selected text, the cursor's handle and the ends of a selection, whose shape is
 * the system's. The system's copy and paste menu stays away: one line about a machine needs none.
 */
@Composable
private fun KitTextInput(content: @Composable () -> Unit) = CompositionLocalProvider(
    LocalTextSelectionColors provides TextSelectionColors(handleColor = Pal.ink, backgroundColor = Pal.yellow),
    LocalTextContextMenuToolbarProvider provides NoTextMenu,
    LocalTextContextMenuDropdownProvider provides NoTextMenu,
    content = content,
)

/** Being asked to show a menu, it is done at once. */
private object NoTextMenu : TextContextMenuProvider {
    override suspend fun showTextContextMenu(dataProvider: TextContextMenuDataProvider) = Unit
}
