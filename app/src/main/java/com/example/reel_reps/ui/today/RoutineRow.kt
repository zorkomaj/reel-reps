package com.example.reel_reps.ui.today

import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.reel_reps.ui.pixel.Icon
import com.example.reel_reps.ui.pixel.LocalPixelMetrics
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelIcons
import com.example.reel_reps.ui.pixel.PixelSprite
import com.example.reel_reps.ui.pixel.PixelText
import com.example.reel_reps.ui.pixel.PixelType
import com.example.reel_reps.ui.pixel.loopingPhase
import com.example.reel_reps.ui.pixel.notchedOutline
import kotlin.math.floor

private const val SLOT_WIDTH = 79
private const val SLOTS_IN_VIEW = 4

/** UI spec 4.3: how far the brackets stand from the slot, a quarter of a second each. */
private val BRACKET_DISTANCES = intArrayOf(8, 7, 6, 7)
private const val BRACKET_PHASE_MS = 250L

/** The routines and, last, the empty workout. More than fit are reached sideways, slot by slot. */
@Composable
internal fun RoutineRow(state: TodayUiState, onSelect: (Long?) -> Unit, modifier: Modifier = Modifier) {
    val chosenIndex = state.routines.indexOfFirst { it.id == state.selectedId }
        .let { if (it < 0) state.routines.size else it }
    val list = rememberLazyListState(maxOf(0, chosenIndex - SLOTS_IN_VIEW + 1))
    // Rounded down, so that four slots never come out a pixel wider than the plate and scroll.
    val slotWidth = with(LocalDensity.current) { floor(SLOT_WIDTH.dp.toPx()).toDp() }
    val slot = Modifier.width(slotWidth).height(72.dp)
    LazyRow(
        modifier.fillMaxWidth().height(72.dp).selectableGroup(),
        state = list,
        contentPadding = PaddingValues(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        flingBehavior = rememberSnapFlingBehavior(list, SnapPosition.Start),
    ) {
        items(state.routines, key = { it.id }) { routine ->
            val description = "${routine.name}, ${exerciseCountText(routine.exerciseCount)}"
            Slot(routine.name, description, routine.icon, routine.id == state.selectedId, slot) { onSelect(routine.id) }
        }
        item(key = "empty") {
            Slot("Empty", "Empty workout", Icon.blank, state.selectedId == null, slot) { onSelect(null) }
        }
    }
}

/** UI spec 2.11. */
@Composable
private fun Slot(
    label: String,
    description: String,
    icon: Icon,
    isSelected: Boolean,
    modifier: Modifier,
    onSelect: () -> Unit,
) = Column(
    modifier
        .selectable(isSelected, interactionSource = null, indication = null, role = Role.RadioButton, onClick = onSelect)
        .semantics { contentDescription = description }
        .drawBehind {
            notchedOutline(Pal.ink, 2)
            drawRect(if (isSelected) Pal.yellow else Pal.sand)
            drawRect(if (isSelected) Pal.white else Pal.tan, size = Size(size.width, 4.dp.toPx()))
        }
        .then(if (isSelected) Modifier.pulsingBrackets() else Modifier)
        .padding(top = 10.dp, bottom = 4.dp),
    verticalArrangement = Arrangement.SpaceBetween,
    horizontalAlignment = Alignment.CenterHorizontally,
) {
    PixelSprite(PixelIcons.icon(icon), scale = 3)
    PixelText(
        label,
        PixelType.s,
        Modifier.padding(horizontal = 2.dp),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun Modifier.pulsingBrackets(): Modifier {
    val metrics = LocalPixelMetrics.current
    val phase by loopingPhase(BRACKET_DISTANCES.size, BRACKET_PHASE_MS)
    return drawBehind { brackets(metrics.snappedPx(BRACKET_DISTANCES[phase].toFloat()).toFloat()) }
}

/** Four corners with arms of 14 × 4 units, their outer edges [distancePx] outside the box. */
private fun DrawScope.brackets(distancePx: Float) {
    val across = Size(14.dp.toPx(), 4.dp.toPx())
    val down = Size(across.height, across.width)
    fun corners(arm: Size) {
        val right = size.width + distancePx - arm.width
        val bottom = size.height + distancePx - arm.height
        for (x in listOf(-distancePx, right)) for (y in listOf(-distancePx, bottom)) {
            drawRect(Pal.wine, Offset(x, y), arm)
        }
    }
    corners(across)
    corners(down)
}
