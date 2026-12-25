package com.example.reel_reps.ui.pixel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * A dialog to fill in, in the middle of what the system keyboard leaves free. If that is too low, it
 * scrolls. System back and Cancel mean [onDismiss]; touches beside the plate do nothing.
 */
@Composable
fun PixelForm(
    title: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) = PixelOverlay {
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

/** What is wrong with the part above it. */
@Composable
fun FormProblem(text: String?) {
    if (text != null) PixelText(text, PixelType.s.copy(color = Pal.wine), Modifier.padding(top = 4.dp))
}
