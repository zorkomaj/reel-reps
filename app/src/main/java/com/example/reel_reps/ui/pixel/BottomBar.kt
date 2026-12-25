package com.example.reel_reps.ui.pixel

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

enum class Dest { TODAY, JOURNAL, WORKOUT, AQUARIUM, RECORDS }

/** What is known about a workout in progress. Until the database has answered, nothing is. */
sealed interface WorkoutStatus {
    data object Loading : WorkoutStatus
    data object None : WorkoutStatus
    data class Running(val elapsedText: String) : WorkoutStatus
}

/** UI spec 2.6, in units. The bar's own top edge lies [RING_RISE] below the top of the element. */
private const val BAR_HEIGHT = 84
private const val RING_RISE = 26
private const val COLUMN_WIDTH = PixelGrid.COLUMN_UNITS / 5f
private const val ICON_TOP = 24
private const val LABEL_TOP = 56
private const val LABEL_PADDING = 6

/** Between a selected tab's ground and its column's sides: the mockup's, and the least for a wide label. */
private const val GROUND_INSET = 6f
private const val LEAST_GROUND_INSET = 3f

/** The browser's text is a hair narrower than its whole units, so edges on a half unit go inwards. */
private const val EDGE_BIAS = 0.01f

/**
 * The bottom bar with the life ring, which rises above it. The bar covers the navigation area too:
 * its wood strip continues down through it. The elapsed time takes the place of the centre button's
 * label while a workout is running. The centre button only opens the Workout screen, like any tab.
 */
@Composable
fun BottomBar(current: Dest, workout: WorkoutStatus, onSelect: (Dest) -> Unit) {
    val insetPx = WindowInsets.navigationBars.getBottom(LocalDensity.current)
    val inset = with(LocalDensity.current) { insetPx.toDp() }
    Box(
        Modifier
            .fillMaxWidth()
            .height((RING_RISE + BAR_HEIGHT).dp + inset)
            .drawBehind {
                fun band(color: Color, from: Int, to: Float) {
                    val top = (RING_RISE + from).dp.toPx()
                    drawRect(color, Offset(0f, top), Size(size.width, to - top))
                }
                band(Pal.wood, 78, size.height)
                band(Pal.tan, 8, (RING_RISE + 78).dp.toPx())
                band(Pal.peach, 4, (RING_RISE + 8).dp.toPx())
                band(Pal.ink, 0, (RING_RISE + 4).dp.toPx())
            }
            .selectableGroup(),
    ) {
        Tab(Dest.TODAY, Icon.hut, "Today", current, onSelect)
        Tab(Dest.JOURNAL, Icon.book, "Journal", current, onSelect)
        CentreButton(current == Dest.WORKOUT, workout) { onSelect(Dest.WORKOUT) }
        Tab(Dest.AQUARIUM, Icon.bowl, "Aquarium", current, onSelect)
        Tab(Dest.RECORDS, Icon.cup, "Records", current, onSelect)
    }
}

@Composable
private fun Tab(dest: Dest, icon: Icon, label: String, current: Dest, onSelect: (Dest) -> Unit) {
    val metrics = LocalPixelMetrics.current
    val isSelected = dest == current
    val column = dest.ordinal
    Layout(
        content = {
            Spacer(Modifier.drawBehind { if (isSelected) selectedBox() })
            PixelSprite(PixelIcons.icon(icon), scale = 2)
            PixelText(label, style = PixelType.s, maxLines = 1)
        },
        modifier = Modifier
            .barColumn(column, topUnits = RING_RISE)
            .selectable(isSelected, interactionSource = null, indication = null, role = Role.Tab) { onSelect(dest) },
    ) { measurables, constraints ->
        val (sprite, text) = measurables.drop(1).map { it.measure(Constraints()) }
        val ground = metrics.selectedGround(column, text.width)
        val groundTop = 10.dp.roundToPx()
        val groundHeight = constraints.maxHeight - groundTop - 6.dp.roundToPx()
        val box = measurables[0].measure(Constraints.fixed(ground.width, groundHeight))
        layout(constraints.maxWidth, constraints.maxHeight) {
            box.place(ground.left, groundTop)
            sprite.place(metrics.centredInColumn(column, sprite.width), ICON_TOP.dp.roundToPx())
            text.place(metrics.centredTextInColumn(column, text.width), LABEL_TOP.dp.roundToPx())
        }
    }
}

@Composable
private fun CentreButton(isSelected: Boolean, workout: WorkoutStatus, onClick: () -> Unit) {
    val metrics = LocalPixelMetrics.current
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val column = Dest.WORKOUT.ordinal
    val description = when (workout) {
        WorkoutStatus.Loading -> "Workout"
        WorkoutStatus.None -> "Start workout"
        is WorkoutStatus.Running -> "Workout in progress"
    }
    Layout(
        content = {
            PixelSprite(LifeRingArt.ring, scale = 2)
            Spacer(
                Modifier.drawBehind {
                    if (isSelected) notchedOutline(Pal.ink, 2)
                    drawRect(if (isSelected) Pal.yellow else Pal.tan)
                },
            )
            PixelText((workout as? WorkoutStatus.Running)?.elapsedText ?: "Workout", PixelType.s, maxLines = 1)
        },
        modifier = Modifier
            .barColumn(column, topUnits = 0)
            .semantics {
                contentDescription = description
                selected = isSelected
            }
            .clickable(interactions, indication = null, role = Role.Button, onClick = onClick),
    ) { measurables, constraints ->
        val ring = measurables[0].measure(Constraints())
        val label = measurables[2].measure(Constraints())
        val ground = metrics.centreGround(label.width)
        val box = measurables[1].measure(Constraints.fixed(ground.width, label.height))
        layout(constraints.maxWidth, constraints.maxHeight) {
            ring.place(metrics.centredInColumn(column, ring.width), if (pressed) 4.dp.roundToPx() else 0)
            box.place(ground.left, (RING_RISE + LABEL_TOP).dp.roundToPx())
            label.place(metrics.centredTextInColumn(column, label.width), (RING_RISE + LABEL_TOP).dp.roundToPx())
        }
    }
}

/** Places a target over one of the bar's five columns, from [topUnits] to the bar's lower edge. */
@Composable
private fun Modifier.barColumn(column: Int, topUnits: Int): Modifier {
    val metrics = LocalPixelMetrics.current
    return layout { measurable, constraints ->
        val left = metrics.snappedPx(COLUMN_WIDTH * column)
        val right = metrics.snappedPx(COLUMN_WIDTH * (column + 1))
        val height = (RING_RISE + BAR_HEIGHT - topUnits).dp.roundToPx()
        val target = measurable.measure(Constraints.fixed(right - left, height))
        layout(constraints.maxWidth, target.height + topUnits.dp.roundToPx()) {
            target.place(metrics.columnLeftPx + left, topUnits.dp.roundToPx())
        }
    }
}

/** Distance from the column's left edge, on the unit the mockup's browser snapped to. */
internal fun PixelMetrics.inColumn(column: Int, units: Float): Int =
    snappedPx(COLUMN_WIDTH * column + units) - snappedPx(COLUMN_WIDTH * column)

private fun PixelMetrics.centredInColumn(column: Int, widthPx: Int): Int =
    inColumn(column, (COLUMN_WIDTH - widthPx / unitPx) / 2)

/** The browser snaps pictures to whole units, but not text: that goes to the nearest device pixel. */
internal fun PixelMetrics.centredTextInColumn(column: Int, widthPx: Int): Int {
    val left = (COLUMN_WIDTH * column + COLUMN_WIDTH / 2) * unitPx - widthPx / 2f
    return left.roundToInt() - snappedPx(COLUMN_WIDTH * column)
}

/** Left and right edge of the ground behind a label, in device pixels from its column's left edge. */
internal data class Ground(val left: Int, val right: Int) {
    val width get() = right - left
}

/**
 * The ground of a selected tab. Type grows in whole font pixels, so on some screens it is larger than
 * the art around it: a label that does not fit the mockup's ground gets a wider one.
 */
internal fun PixelMetrics.selectedGround(column: Int, labelPx: Int): Ground {
    fun inset(units: Float) = Ground(inColumn(column, units), inColumn(column, COLUMN_WIDTH - units))
    val ground = inset(GROUND_INSET)
    val label = centredTextInColumn(column, labelPx)
    val fits = label >= ground.left && label + labelPx <= ground.right
    return if (fits) ground else inset(LEAST_GROUND_INSET)
}

/** The ground of the centre button's label, which is as wide as the label asks for. */
internal fun PixelMetrics.centreGround(labelPx: Int): Ground {
    val column = Dest.WORKOUT.ordinal
    val halfBox = labelPx / unitPx / 2 + LABEL_PADDING
    return Ground(
        left = inColumn(column, COLUMN_WIDTH / 2 - halfBox + EDGE_BIAS),
        right = inColumn(column, COLUMN_WIDTH / 2 + halfBox - EDGE_BIAS),
    )
}

/** The yellow box behind the open screen's tab. */
private fun DrawScope.selectedBox() {
    notchedOutline(Pal.ink, 2)
    drawRect(Pal.yellow)
    drawRect(Pal.white, size = Size(size.width, 4.dp.toPx()))
}
