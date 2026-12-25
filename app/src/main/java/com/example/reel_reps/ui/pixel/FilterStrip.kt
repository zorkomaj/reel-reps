package com.example.reel_reps.ui.pixel

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** UI spec 2.15: one of several choices. The touch area is higher than the 36 units that are drawn. */
@Composable
fun FilterButton(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) = Box(
    modifier
        .selectable(selected, interactionSource = null, indication = null, role = Role.RadioButton, onClick = onClick)
        .height(36.dp)
        .filterFace(selected)
        .padding(horizontal = 12.dp),
    contentAlignment = Alignment.Center,
) {
    PixelText(text, PixelType.s.copy(color = if (selected) Pal.yellow else Pal.ink), maxLines = 1)
}

internal fun Modifier.filterFace(selected: Boolean): Modifier = drawBehind {
    notchedOutline(Pal.ink, 2)
    drawRect(if (selected) Pal.ink else Pal.tan)
    if (!selected) {
        val strip = 4.dp.toPx()
        drawRect(Pal.clay, Offset(0f, size.height - strip), Size(size.width, strip))
    }
}

/**
 * UI spec 3.8: filters side by side across the whole window, scrolling sideways. The padding
 * [above] and below lies inside the scrolling part, where touches beside a button still reach it.
 */
@Composable
fun <T> FilterStrip(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, above: Dp = 6.dp) {
    val columnLeft = with(LocalDensity.current) { LocalPixelMetrics.current.columnLeftPx.toDp() }
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .selectableGroup()
            .padding(start = columnLeft + 16.dp, top = above, end = columnLeft + 16.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for ((value, text) in options) FilterButton(text, value == selected, { onSelect(value) })
    }
}
