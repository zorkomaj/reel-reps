package com.example.reel_reps.ui.workout

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.ui.pixel.Icon
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelIcons
import com.example.reel_reps.ui.pixel.PixelSprite
import com.example.reel_reps.ui.pixel.PixelText
import com.example.reel_reps.ui.pixel.PixelType
import com.example.reel_reps.ui.pixel.artColumn
import com.example.reel_reps.ui.pixel.insetFrame

/** The mockup pairs chest with push and triceps with pull; the rest follow the routines' icons. */
private val MuscleGroup.icon: Icon
    get() = when (this) {
        MuscleGroup.CHEST, MuscleGroup.SHOULDERS -> Icon.push
        MuscleGroup.BACK, MuscleGroup.ARMS -> Icon.pull
        MuscleGroup.LEGS -> Icon.legs
        MuscleGroup.CORE -> Icon.bell
    }

/** Exercises still to come, straight on the sand. A tap opens one before its turn. */
@Composable
fun UpNext(blocks: List<ExerciseBlock>, onOpen: (ExerciseBlock) -> Unit) = Column(Modifier.artColumn()) {
    PixelText(
        "Up next",
        PixelType.s.copy(color = Pal.brown),
        Modifier.padding(start = 14.dp, top = 12.dp, end = 14.dp, bottom = 4.dp),
    )
    for (block in blocks) UpNextRow(block) { onOpen(block) }
}

@Composable
private fun UpNextRow(block: ExerciseBlock, onOpen: () -> Unit) = Column(
    Modifier
        .clickable(interactionSource = null, indication = null, role = Role.Button, onClick = onOpen)
        .semantics { contentDescription = "Open ${block.name}" }
        .padding(horizontal = 12.dp),
) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(36.dp).drawBehind {
                drawRect(Pal.white)
                insetFrame(Pal.ink, 2)
            },
            contentAlignment = Alignment.Center,
        ) {
            PixelSprite(PixelIcons.icon(block.group.icon), scale = 2)
        }
        Column(Modifier.weight(1f)) {
            PixelText(block.name, PixelType.m)
            PixelText(upNextText(block), PixelType.s.copy(color = Pal.brown))
        }
    }
    Spacer(Modifier.fillMaxWidth().height(2.dp).background(Pal.tan))
}
