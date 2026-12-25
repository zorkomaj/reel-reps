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
import com.example.reel_reps.ui.pixel.Icon
import com.example.reel_reps.ui.pixel.PixelIcons
import com.example.reel_reps.ui.pixel.PixelSprite
import com.example.reel_reps.ui.pixel.PixelText
import com.example.reel_reps.ui.pixel.PixelType
import com.example.reel_reps.ui.pixel.artColumn
import com.example.reel_reps.ui.shell.SubPageList

private data class Entry(val icon: Icon, val text: String, val onOpen: () -> Unit)

/** Everything behind the counter. */
@Composable
fun BackRoomScreen(
    stripe: AwningStripe,
    onBack: () -> Unit,
    onRoutines: () -> Unit,
    onExercises: () -> Unit,
    onAbout: () -> Unit,
    onMeasurements: () -> Unit,
    onImport: () -> Unit,
    onExport: () -> Unit,
    onBackup: () -> Unit,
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
private fun EntryButton(entry: Entry) =
    ButtonBox(
        onClick = entry.onOpen,
        modifier = Modifier.artColumn().padding(horizontal = 16.dp).defaultMinSize(minHeight = 56.dp),
    ) { color ->
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.width(32.dp), contentAlignment = Alignment.Center) {
                PixelSprite(PixelIcons.icon(entry.icon), scale = 2)
            }
            PixelText(entry.text, PixelType.m.copy(color = color), Modifier.weight(1f), maxLines = 1)
        }
    }
