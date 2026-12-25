package com.example.reel_reps.ui.workout

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.reel_reps.ui.pixel.LocalPixelMetrics
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelGrid
import com.example.reel_reps.ui.pixel.PixelText
import com.example.reel_reps.ui.pixel.PixelType
import com.example.reel_reps.ui.pixel.TypeToken
import com.example.reel_reps.ui.pixel.artColumn
import com.example.reel_reps.ui.shell.elapsedTextSince
import kotlin.math.roundToInt

/** The proportions of the four cells, 2 units apart: UI spec 3.2. */
private val SHARES = listOf(1.1f, 1.2f, .8f, .8f)
private const val GAP = 2f
private val CELL_WIDTHS = SHARES.map { it / SHARES.sum() * (PixelGrid.COLUMN_UNITS - GAP * (SHARES.size - 1)) }
private val CELL_LEFTS = CELL_WIDTHS.indices.map { i -> CELL_WIDTHS.take(i).sum() + GAP * i }

/** Time, volume, sets and XP. */
@Composable
fun WorkoutHud(startedAtMs: Long, volumeKg: Double, doneSets: Int, totalSets: Int, xp: Int) = Cells {
    Cell(0, "Time") { key(startedAtMs) { elapsedTextSince(startedAtMs).value } }
    Cell(1, "Volume") { volumeText(volumeKg) }
    Cell(2, "Sets") { "$doneSets / $totalSets" }
    Cell(3, "XP") { "$xp" }
}

/** The same strip for a finished workout, where no clock runs and nothing is earned any more. */
@Composable
fun FinishedWorkoutHud(date: String, volumeKg: Double, sets: Int, duration: String) = Cells {
    Cell(0, "Date") { date }
    Cell(1, "Volume") { volumeText(volumeKg) }
    Cell(2, "Sets") { "$sets" }
    Cell(3, "Time") { duration }
}

/** The grounds of the four cells. The two outer ones reach the window's edges. */
@Composable
private fun Cells(content: @Composable () -> Unit) {
    val metrics = LocalPixelMetrics.current
    Box(
        Modifier
            .fillMaxWidth()
            .height(44.dp)
            .drawBehind {
                drawRect(Pal.ink)
                for (i in CELL_LEFTS.indices) {
                    val left = if (i == 0) 0 else metrics.columnLeftPx + metrics.snappedPx(CELL_LEFTS[i])
                    val right = if (i == CELL_LEFTS.lastIndex) {
                        size.width.toInt()
                    } else {
                        metrics.columnLeftPx + metrics.snappedPx(CELL_LEFTS[i] + CELL_WIDTHS[i])
                    }
                    drawRect(Pal.brown, Offset(left.toFloat(), 0f), Size((right - left).toFloat(), 42.dp.toPx()))
                }
            },
    ) {
        Box(Modifier.artColumn()) { content() }
    }
}

/** [value] is read here, so that a tick of the clock redraws this cell and nothing else. */
@Composable
private fun Cell(index: Int, label: String, value: @Composable () -> String) {
    val metrics = LocalPixelMetrics.current
    val style = PixelType.style(TypeToken.S, lineHeight = 17)
    Column(
        Modifier
            // Unlike the grounds, the browser puts text on the nearest device pixel.
            .offset { IntOffset(((CELL_LEFTS[index] + 12) * metrics.unitPx).roundToInt(), 0) }
            .padding(top = 4.dp)
            .semantics(mergeDescendants = true) {},
    ) {
        PixelText(label, style.copy(color = Pal.sand), maxLines = 1)
        PixelText(value(), style.copy(color = Pal.yellow), maxLines = 1)
    }
}
