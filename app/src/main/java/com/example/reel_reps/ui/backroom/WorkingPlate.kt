package com.example.reel_reps.ui.backroom

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.unit.dp
import com.example.reel_reps.ui.pixel.Icon
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelIcons
import com.example.reel_reps.ui.pixel.PixelPanel
import com.example.reel_reps.ui.pixel.PixelSprite
import com.example.reel_reps.ui.pixel.PixelText
import com.example.reel_reps.ui.pixel.PixelType
import com.example.reel_reps.ui.pixel.artColumn
import com.example.reel_reps.ui.pixel.loopingPhase

private const val DOT_MS = 400L

/** Stands in place of the buttons that must not be tapped while something is being done. */
@Composable
internal fun WorkingPlate(doing: String, note: String? = null) =
    PixelPanel(Modifier.artColumn().padding(horizontal = 16.dp)) {
        val dots by loopingPhase(phases = 3, DOT_MS)
        Column(Modifier.fillMaxWidth().padding(start = 12.dp, top = 10.dp, end = 12.dp, bottom = 12.dp)) {
            Row(
                Modifier.clearAndSetSemantics {
                    contentDescription = doing
                    liveRegion = LiveRegionMode.Polite
                },
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PixelSprite(PixelIcons.icon(Icon.crateIn), scale = 2)
                PixelText(doing + ".".repeat(dots + 1), PixelType.m, maxLines = 1)
            }
            if (note != null) PixelText(note, PixelType.s.copy(color = Pal.brown), Modifier.padding(top = 6.dp))
        }
    }
