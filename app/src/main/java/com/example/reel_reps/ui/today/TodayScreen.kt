package com.example.reel_reps.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.reel_reps.core.game.GameConfig
import com.example.reel_reps.core.sprite.SpriteLook
import com.example.reel_reps.data.game.CreelFish
import com.example.reel_reps.data.game.GameOverview
import com.example.reel_reps.ui.fish.FishBox
import com.example.reel_reps.ui.fish.FishSprite
import com.example.reel_reps.ui.pixel.AwningStripe
import com.example.reel_reps.ui.pixel.ButtonBox
import com.example.reel_reps.ui.pixel.ButtonVariant
import com.example.reel_reps.ui.pixel.FittingText
import com.example.reel_reps.ui.pixel.Icon
import com.example.reel_reps.ui.pixel.LocalPixelMetrics
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelIcons
import com.example.reel_reps.ui.pixel.PixelMetrics
import com.example.reel_reps.ui.pixel.PixelPanel
import com.example.reel_reps.ui.pixel.PixelPanelButton
import com.example.reel_reps.ui.pixel.PixelSprite
import com.example.reel_reps.ui.pixel.PixelText
import com.example.reel_reps.ui.pixel.PixelType
import com.example.reel_reps.ui.pixel.ProgressBar
import com.example.reel_reps.ui.pixel.artColumn
import com.example.reel_reps.ui.pixel.insetFrame
import com.example.reel_reps.ui.pixel.plate
import com.example.reel_reps.ui.shell.ScreenFrame
import java.time.ZonedDateTime
import kotlin.math.roundToInt

/** The mockup's 28 units, and the part of the bar and its life ring that lies over the screen's area. */
private const val BOTTOM_PADDING = 28 + 28

/**
 * UI spec 3.1. [onStart] is asked to start the routine, or the empty workout for null. While a workout
 * is in progress there is only the way back to it, [onOpenWorkout]. The steps panel is the way to the
 * Steps page, [onOpenSteps]. The date shown is [clock]'s.
 */
@Composable
fun TodayScreen(
    vm: TodayViewModel,
    onStart: (routineId: Long?) -> Unit,
    onOpenWorkout: () -> Unit,
    onOpenBackRoom: () -> Unit,
    clock: () -> ZonedDateTime = ZonedDateTime::now,
    onOpenSteps: () -> Unit = {},
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val game by vm.game.collectAsStateWithLifecycle()
    ScreenFrame("Today", AwningStripe.Today, trailing = { AwningItems(game?.bait, onOpenBackRoom) }) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .artColumn()
                .padding(start = 16.dp, top = 34.dp, end = 16.dp, bottom = BOTTOM_PADDING.dp),
        ) {
            RoutinePanel(state, todayText(clock), vm::select, onStart, onOpenWorkout)
            Row(
                Modifier.padding(vertical = 20.dp).height(124.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                StepsPanel(stepsLine(game), onOpenSteps, Modifier.weight(1f))
                CaughtPanel(game, Modifier.weight(1f))
            }
            CaptionedTitle("Your waters", "number = skill level", Modifier.padding(bottom = 8.dp))
            IslandMap(game?.waters.orEmpty())
        }
    }
}

/** The mockup's bait counter in its place, and the way to the Back room beside it. */
@Composable
private fun AwningItems(bait: Int?, onOpenBackRoom: () -> Unit) = Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    ButtonBox(
        onOpenBackRoom,
        Modifier.height(36.dp).semantics { contentDescription = "Back room" },
        restShift = 0,
        sidePadding = 5.dp,
    ) {
        PixelSprite(PixelIcons.icon(Icon.gear), scale = 2)
    }
    Row(
        Modifier.height(36.dp).plate().padding(horizontal = 10.dp).semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PixelSprite(PixelIcons.icon(Icon.lure), scale = 2)
        PixelText(baitText(bait), PixelType.s, maxLines = 1)
    }
}

/** A heading with a brown remark at the right. */
@Composable
private fun CaptionedTitle(title: String, caption: String, modifier: Modifier = Modifier) =
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        PixelText(title, PixelType.m, Modifier.weight(1f).semantics { heading() }, maxLines = 1)
        PixelText(caption, PixelType.s.copy(color = Pal.brown), maxLines = 1)
    }

/** Until the database has answered, [state] is null and the places of slots and button stay empty. */
@Composable
private fun RoutinePanel(
    state: TodayUiState?,
    date: String,
    onSelect: (Long?) -> Unit,
    onStart: (Long?) -> Unit,
    onOpenWorkout: () -> Unit,
) = PixelPanel(Modifier.fillMaxWidth().height(204.dp)) {
    Column(Modifier.padding(top = 10.dp)) {
        CaptionedTitle("Pick a routine", date, Modifier.padding(horizontal = 12.dp))
        if (state == null) return@Column
        RoutineRow(state, onSelect, Modifier.padding(top = 10.dp, bottom = 18.dp))
        val button = Modifier.padding(horizontal = 12.dp).fillMaxWidth()
        if (state.workoutTitle == null) {
            BigButton(startLabels(state.selected), { onStart(state.selectedId) }, button)
        } else {
            val title = state.workoutTitle
            BigButton(listOf("Back to workout"), onOpenWorkout, button.semantics { stateDescription = title })
        }
    }
}

/** The main button with its dumbbell, saying the first of [labels] that fits. */
@Composable
private fun BigButton(labels: List<String>, onClick: () -> Unit, modifier: Modifier) =
    ButtonBox(onClick, modifier.height(48.dp), ButtonVariant.Go) { color ->
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PixelSprite(PixelIcons.icon(Icon.bell), scale = 2)
            val style = PixelType.m.copy(color = color)
            FittingText(labels.map { it to style })
        }
    }

/** What is on the two half-width plates: an icon with a title, the [count] in large type, and [content]. */
@Composable
private fun CountContent(icon: Icon, title: String, count: String, content: @Composable () -> Unit) =
    Column(Modifier.padding(start = 10.dp, top = 8.dp, end = 10.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PixelSprite(PixelIcons.icon(icon), scale = 2)
            PixelText(title, PixelType.s, maxLines = 1)
        }
        PixelText(count, PixelType.l, Modifier.padding(top = 6.dp), maxLines = 1)
        content()
    }

/** The whole plate is the button to the Steps page. */
@Composable
private fun StepsPanel(line: StepsLine, onOpenSteps: () -> Unit, modifier: Modifier) = PixelPanelButton(
    onOpenSteps,
    line.clickLabel,
    modifier.height(124.dp).semantics { contentDescription = line.spoken },
) {
    CountContent(Icon.boot, "Steps today", line.count) {
        ProgressBar(line.progress, Modifier.padding(top = 8.dp, bottom = 6.dp).fillMaxWidth(), Pal.amber)
        val style = PixelType.s.copy(color = Pal.brown)
        FittingText(line.remarks.map { it to style })
    }
}

@Composable
private fun CaughtPanel(game: GameOverview?, modifier: Modifier) = PixelPanel(
    modifier.height(124.dp).semantics(mergeDescendants = true) { contentDescription = caughtSpoken(game) },
) {
    CountContent(Icon.bucket, "Caught today", caughtText(game)) {
        Creel(
            game?.creel.orEmpty(),
            cells = game?.dailyCatches ?: GameConfig.Default.dailyCatches,
            Modifier.padding(top = 6.dp),
        )
    }
}

/** UI spec 2.12: a place for each of the day's catches, filled from the first one on. */
@Composable
private fun Creel(fish: List<CreelFish>, cells: Int, modifier: Modifier) {
    val metrics = LocalPixelMetrics.current
    fun left(column: Int, widthPx: Float): Float = metrics.snappedPx(creelPitch(widthPx, metrics) * column).toFloat()
    fun right(column: Int, widthPx: Float): Float =
        metrics.snappedPx(creelPitch(widthPx, metrics) * (column + 1) - CREEL_GAP).toFloat()
    val rows = (cells + CREEL_COLUMNS - 1) / CREEL_COLUMNS
    Layout(
        content = {
            for (one in fish.take(cells)) FishSprite(one.species, FishBox.CREEL, SpriteLook(shiny = one.shiny))
        },
        modifier = modifier.fillMaxWidth().height((CREEL_ROW * rows - CREEL_GAP).dp).drawBehind {
            for (cell in 0 until cells) {
                val column = cell % CREEL_COLUMNS
                val top = (CREEL_ROW * (cell / CREEL_COLUMNS)).dp.toPx()
                inset(
                    left(column, size.width),
                    top,
                    size.width - right(column, size.width),
                    size.height - top - CREEL_CELL_HEIGHT.dp.toPx(),
                ) {
                    drawRect(Pal.sand)
                    insetFrame(Pal.clay, 2)
                }
            }
        },
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val sprites = measurables.map { it.measure(Constraints()) }
        layout(width, constraints.maxHeight) {
            sprites.forEachIndexed { cell, sprite ->
                val column = cell % CREEL_COLUMNS
                val middle = (left(column, width.toFloat()) + right(column, width.toFloat())) / 2
                val top = (CREEL_ROW * (cell / CREEL_COLUMNS)).dp.toPx()
                sprite.place(
                    (middle - sprite.width / 2f).roundToInt(),
                    (top + (CREEL_CELL_HEIGHT.dp.toPx() - sprite.height) / 2).roundToInt(),
                )
            }
        }
    }
}

/** From one cell's left edge to the next one's, in units. */
private fun creelPitch(widthPx: Float, metrics: PixelMetrics): Float = (widthPx / metrics.unitPx + CREEL_GAP) / CREEL_COLUMNS

private const val CREEL_COLUMNS = 6
private const val CREEL_GAP = 4
private const val CREEL_CELL_HEIGHT = 18
private const val CREEL_ROW = CREEL_CELL_HEIGHT + CREEL_GAP
