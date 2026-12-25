package com.example.reel_reps.ui.backroom

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.reel_reps.ui.pixel.AwningStripe
import com.example.reel_reps.ui.pixel.ButtonBox
import com.example.reel_reps.ui.pixel.DisabledIcon
import com.example.reel_reps.ui.pixel.Icon
import com.example.reel_reps.ui.pixel.PixelIcons
import com.example.reel_reps.ui.pixel.PixelSprite
import com.example.reel_reps.ui.pixel.PixelText
import com.example.reel_reps.ui.pixel.PixelType
import com.example.reel_reps.ui.pixel.artColumn
import com.example.reel_reps.ui.shell.SubPageList

/** One entry. Without [onOpen] it is drawn disabled and does nothing. */
private data class Entry(val icon: Icon, val text: String, val onOpen: (() -> Unit)?)

/** Everything behind the counter. What a later stage brings is null until then. */
@Composable
fun BackRoomScreen(
    stripe: AwningStripe,
    onBack: () -> Unit,
    onRoutines: () -> Unit,
    onExercises: () -> Unit,
    onAbout: () -> Unit,
    onMeasurements: (() -> Unit)? = null,
    onImport: (() -> Unit)? = null,
    onExport: (() -> Unit)? = null,
    onBackup: (() -> Unit)? = null,
) {
    val entries = listOf(
        Entry(Icon.blank, "Routines", onRoutines),
        Entry(Icon.bell, "Exercises", onExercises),
        Entry(Icon.tape, "Body measurements", onMeasurements),
        Entry(Icon.crateIn, "Import from Hevy", onImport),
        Entry(Icon.crateOut, "Export for Hevy", onExport),
        Entry(Icon.lock, "Backup", onBackup),
        Entry(Icon.hut, "About", onAbout),
    )
    SubPageList("Back room", stripe, onBack) {
        items(entries, key = { it.text }) { EntryButton(it) }
    }
}

@Composable
private fun EntryButton(entry: Entry) {
    val enabled = entry.onOpen != null
    ButtonBox(
        onClick = entry.onOpen ?: {},
        modifier = Modifier.artColumn().padding(horizontal = 16.dp).defaultMinSize(minHeight = 56.dp),
        enabled = enabled,
    ) { color ->
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.width(32.dp), contentAlignment = Alignment.Center) {
                val icon = if (enabled) PixelIcons.icon(entry.icon) else PixelIcons.icon(entry.icon, mono = DisabledIcon, line = color)
                PixelSprite(icon, scale = 2)
            }
            PixelText(entry.text, PixelType.m.copy(color = color), Modifier.weight(1f), maxLines = 1)
            if (!enabled) PixelText("soon", PixelType.s.copy(color = color), maxLines = 1)
        }
    }
}
