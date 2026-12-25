package com.example.reel_reps.ui.workout

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.library.waterName
import com.example.reel_reps.ui.pixel.Icon
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelButton
import com.example.reel_reps.ui.pixel.PixelIcons
import com.example.reel_reps.ui.pixel.PixelSprite
import com.example.reel_reps.ui.pixel.PixelText
import com.example.reel_reps.ui.pixel.PixelType
import com.example.reel_reps.ui.pixel.artColumn
import com.example.reel_reps.ui.pixel.box
import com.example.reel_reps.ui.pixel.insetFrame
import com.example.reel_reps.ui.pixel.notchedOutline

/**
 * One exercise with its table: UI spec 3.2, from the thumbnail to the ink line under the buttons.
 * What only a workout in progress offers is null for a finished one: [onTick], [onSettings] and [onSwap].
 */
@Composable
fun ExerciseSection(
    block: ExerciseBlock,
    currentSetId: Long?,
    askSetId: Long?,
    onOptions: (SetRow) -> Unit,
    onNumber: (SetRow, SetField) -> Unit,
    onTick: ((SetRow) -> Unit)?,
    onSettings: (() -> Unit)?,
    onAddSet: () -> Unit,
    onSwap: (() -> Unit)?,
) = Column(Modifier.fillMaxWidth().background(Pal.white)) {
    ExerciseHeader(block.name, block.group)
    InfoRow(block, onSettings)
    SetTable(block.kind, block.sets, block.group.waterName, currentSetId, askSetId, onOptions, onNumber, onTick)
    Row(
        Modifier.artColumn().padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // "Swap machine" is wider than the usual padding allows on a phone like the owner's.
        PixelButton("+ Add set", onAddSet, Modifier.weight(1f), sidePadding = 4.dp)
        if (onSwap != null) PixelButton("Swap machine", onSwap, Modifier.weight(1f), sidePadding = 4.dp)
    }
    Spacer(Modifier.fillMaxWidth().height(4.dp).background(Pal.ink))
}

@Composable
private fun ExerciseHeader(name: String, group: MuscleGroup) = Row(
    Modifier.artColumn().padding(start = 12.dp, top = 10.dp, end = 12.dp, bottom = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Box(
        Modifier.size(44.dp).drawBehind {
            drawRect(Pal.aqua)
            drawRect(Pal.sea, topLeft = Offset(0f, size.height - 14.dp.toPx()))
            insetFrame(Pal.ink, 2)
        },
        contentAlignment = Alignment.Center,
    ) {
        PixelSprite(PixelIcons.icon(Icon.fishS), scale = 2)
    }
    Column(Modifier.weight(1f)) {
        PixelText(name, PixelType.m, Modifier.semantics { heading() })
        PixelText("The ${group.waterName} · ${group.name.lowercase()}", PixelType.s.copy(color = Pal.brown))
    }
}

/**
 * The machine's settings and the last results, below each other if they do not fit side by side. Without
 * [onSettings] the settings are only shown, if there are any.
 */
@Composable
private fun InfoRow(block: ExerciseBlock, onSettings: (() -> Unit)?) = FlowRow(
    Modifier.artColumn().padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalArrangement = Arrangement.spacedBy(8.dp),
    itemVerticalAlignment = Alignment.CenterVertically,
) {
    if (onSettings != null || block.settingsNote.isNotBlank()) SettingsChip(block.settingsNote, onSettings)
    block.lastBest?.let { PixelText("Best of last 3: ${lastBestText(it)}", PixelType.s) }
}

@Composable
private fun SettingsChip(note: String, onClick: (() -> Unit)?) {
    val button = if (onClick == null) {
        Modifier
    } else {
        Modifier.clickable(null, null, onClickLabel = "Edit machine settings", role = Role.Button, onClick = onClick)
    }
    Row(
        Modifier
            .padding(end = 10.dp) // the least distance to the text beside it
            .then(button)
            .height(24.dp)
            .drawBehind {
                notchedOutline(Pal.ink, 2)
                box(Pal.sand, 0, 0)
            }
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PixelSprite(PixelIcons.icon(Icon.pin, flat = true), scale = 1)
        PixelText(note.ifBlank { "Machine settings" }, PixelType.s, maxLines = 1)
    }
}
