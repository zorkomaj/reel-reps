package com.example.reel_reps.ui.pixel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp

/** One choice that is on or off, drawn like a chosen or a free filter button. The whole line is the target. */
@Composable
fun PixelSwitch(text: String, on: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) = Row(
    modifier
        .fillMaxWidth()
        .toggleable(on, interactionSource = null, indication = null, role = Role.Switch, onValueChange = onChange)
        .defaultMinSize(minHeight = 56.dp)
        .padding(end = 2.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    PixelText(text, PixelType.s, Modifier.weight(1f))
    // A screen reader already hears the state from the role.
    Box(Modifier.size(56.dp, 36.dp).filterFace(on).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
        PixelText(if (on) "On" else "Off", PixelType.s.copy(color = if (on) Pal.yellow else Pal.ink), maxLines = 1)
    }
}
