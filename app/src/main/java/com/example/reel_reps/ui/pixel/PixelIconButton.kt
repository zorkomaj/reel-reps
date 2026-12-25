package com.example.reel_reps.ui.pixel

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** A small button with a drawing in place of a label. [description] says what it does, and to what. */
@Composable
fun PixelIconButton(
    icon: Icon,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) = ButtonBox(
    onClick = onClick,
    modifier = modifier.size(44.dp, 48.dp).semantics { contentDescription = description },
    enabled = enabled,
    sidePadding = 0.dp,
) { color -> PixelSprite(PixelIcons.icon(icon, flat = true, mono = color), scale = 2) }
