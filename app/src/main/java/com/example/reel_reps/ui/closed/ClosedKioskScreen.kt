package com.example.reel_reps.ui.closed

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.reel_reps.ui.pixel.AwningStripe
import com.example.reel_reps.ui.pixel.Icon
import com.example.reel_reps.ui.pixel.PixelIcons
import com.example.reel_reps.ui.pixel.PixelPanel
import com.example.reel_reps.ui.pixel.PixelSprite
import com.example.reel_reps.ui.pixel.PixelText
import com.example.reel_reps.ui.pixel.PixelType
import com.example.reel_reps.ui.pixel.artColumn
import com.example.reel_reps.ui.shell.ScreenFrame

/** The Journal and the Aquarium until there are fish to show. */
@Composable
fun ClosedKioskScreen(title: String, stripe: AwningStripe) = ScreenFrame(title, stripe) {
    Box(Modifier.artColumn().padding(start = 16.dp, top = 30.dp, end = 16.dp)) {
        PixelPanel(Modifier.fillMaxWidth()) {
            Column(
                Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                PixelSprite(PixelIcons.icon(Icon.hut), scale = 3)
                PixelText("Opens when the fish arrive", style = PixelType.m.copy(textAlign = TextAlign.Center))
            }
        }
    }
}
