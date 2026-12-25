package com.example.reel_reps.ui.exercises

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
import androidx.compose.ui.unit.dp
import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelIcons
import com.example.reel_reps.ui.pixel.PixelSprite
import com.example.reel_reps.ui.pixel.PixelText
import com.example.reel_reps.ui.pixel.PixelType
import com.example.reel_reps.ui.pixel.artColumn
import com.example.reel_reps.ui.pixel.icon
import com.example.reel_reps.ui.pixel.insetFrame

/** An exercise straight on the sand, in the manner of the workout's "Up next" rows. */
@Composable
fun ExerciseRow(name: String, group: MuscleGroup, detail: String, onClick: () -> Unit) = Column(
    Modifier
        .artColumn()
        .clickable(interactionSource = null, indication = null, role = Role.Button, onClick = onClick)
        .padding(horizontal = 12.dp),
) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GroupThumbnail(group)
        Column(Modifier.weight(1f)) {
            PixelText(name, PixelType.m)
            PixelText(detail, PixelType.s.copy(color = Pal.brown))
        }
    }
    Spacer(Modifier.fillMaxWidth().height(2.dp).background(Pal.tan))
}

/** UI spec 2.10, the "up next" kind. */
@Composable
fun GroupThumbnail(group: MuscleGroup) = Box(
    Modifier.size(36.dp).drawBehind {
        drawRect(Pal.white)
        insetFrame(Pal.ink, 2)
    },
    contentAlignment = Alignment.Center,
) {
    PixelSprite(PixelIcons.icon(group.icon), scale = 2)
}
