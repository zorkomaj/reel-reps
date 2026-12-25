package com.example.reel_reps.ui.pixel

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp

/**
 * A dialog to fill in, in the middle of what the system keyboard leaves free. If that is too low, it
 * scrolls. System back and Cancel mean [onDismiss]; touches beside the plate do nothing. A field with
 * [typedIntoFirst] as its focus requester has the focus when the form opens.
 */
@Composable
fun PixelForm(
    title: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    typedIntoFirst: FocusRequester? = null,
    content: @Composable ColumnScope.() -> Unit,
) = PixelOverlay {
    if (typedIntoFirst == null) {
        ClearFocusBehind()
    } else {
        // This takes it from the field behind as well. Were it cleared before, the keyboard would be
        // told to stop and to start again.
        LaunchedEffect(typedIntoFirst) { typedIntoFirst.requestFocus() }
    }
    OverlayGround(title, onBack = onDismiss, contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxSize().safeDrawingPadding().padding(vertical = 12.dp), Alignment.Center) {
            PixelPanel(Modifier.width(372.dp)) {
                Column(
                    Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 20.dp),
                ) {
                    PixelText(title, PixelType.m, Modifier.semantics { heading() })
                    content()
                    Row(
                        Modifier.fillMaxWidth().padding(top = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        PixelButton("Cancel", onDismiss, Modifier.weight(1f))
                        PixelButton(confirmText, onConfirm, Modifier.weight(1f), ButtonVariant.Go)
                    }
                }
            }
        }
    }
}

/** The name of one part of a [PixelForm], above it. */
@Composable
fun FormLabel(text: String) =
    PixelText(text, PixelType.s.copy(color = Pal.brown), Modifier.padding(top = 14.dp, bottom = 6.dp))

/** A value of a [PixelForm] that is entered elsewhere: a tap opens that. [label] is for screen readers. */
@Composable
fun FormBox(label: String, value: String, onClick: () -> Unit) = Box(
    Modifier
        .fillMaxWidth()
        .height(48.dp)
        .clickable(interactionSource = null, indication = null, role = Role.Button, onClick = onClick)
        .semantics {
            contentDescription = label
            stateDescription = value
        }
        .drawBehind { fieldFrame(Pal.sand, marked = false) },
    contentAlignment = Alignment.Center,
) {
    PixelText(value, PixelType.l, maxLines = 1)
}

/** What is wrong with the part above it. */
@Composable
fun FormProblem(text: String?) {
    if (text != null) PixelText(text, PixelType.s.copy(color = Pal.wine), Modifier.padding(top = 4.dp))
}

/**
 * Takes the focus away from what lies behind an overlay that has just opened, and so closes the
 * keyboard, which would cover the overlay and type into the screen behind it.
 */
@Composable
internal fun ClearFocusBehind() {
    val focus = LocalFocusManager.current
    DisposableEffect(focus) {
        focus.clearFocus()
        onDispose {}
    }
}
