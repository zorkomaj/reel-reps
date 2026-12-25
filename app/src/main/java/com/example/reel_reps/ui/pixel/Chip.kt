package com.example.reel_reps.ui.pixel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.reel_reps.core.game.Rarity

/** UI spec 2.4. News such as a new or a shiny one has a yellow [ground]. [icon] is drawn before the text. */
@Composable
fun Chip(
    text: String,
    modifier: Modifier = Modifier,
    ground: Color = Pal.sand,
    textColor: Color = Pal.ink,
    icon: PixelMap? = null,
) = Row(
    modifier
        .height(24.dp)
        .drawBehind {
            notchedOutline(Pal.ink, 2)
            box(ground, 0, 0)
        }
        .padding(horizontal = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    if (icon != null) PixelSprite(icon, scale = 1)
    PixelText(text, PixelType.s.copy(color = textColor), maxLines = 1)
}

/** The name of the rarity in its colours: UI spec 1.2. */
@Composable
fun RarityChip(rarity: Rarity, modifier: Modifier = Modifier) =
    Chip(rarity.look.title, modifier, rarity.look.chipGround, rarity.look.chipText)
