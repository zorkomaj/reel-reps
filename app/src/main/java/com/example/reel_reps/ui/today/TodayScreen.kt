package com.example.reel_reps.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.reel_reps.ui.pixel.AwningStripe
import com.example.reel_reps.ui.pixel.ButtonBox
import com.example.reel_reps.ui.pixel.ButtonVariant
import com.example.reel_reps.ui.pixel.FittingText
import com.example.reel_reps.ui.pixel.Icon
import com.example.reel_reps.ui.pixel.LocalPixelMetrics
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelIcons
import com.example.reel_reps.ui.pixel.PixelPanel
import com.example.reel_reps.ui.pixel.PixelSprite
import com.example.reel_reps.ui.pixel.PixelText
import com.example.reel_reps.ui.pixel.PixelType
import com.example.reel_reps.ui.pixel.artColumn
import com.example.reel_reps.ui.pixel.box
import com.example.reel_reps.ui.pixel.insetFrame
import com.example.reel_reps.ui.pixel.notchedOutline
import com.example.reel_reps.ui.pixel.plate
import com.example.reel_reps.ui.shell.ScreenFrame
import java.time.ZonedDateTime

/** Stands wherever the mockup has a number of the game, which has no numbers yet. */
internal const val SOON = "soon"

/** The mockup's 28 units, and the part of the bar and its life ring that lies over the screen's area. */
private const val BOTTOM_PADDING = 28 + 28

/**
 * UI spec 3.1. [onStart] is asked to start the routine, or the empty workout for null. While a workout
 * is in progress there is only the way back to it, [onOpenWorkout]. [onOpenSteps] opens the Steps page.
 * The date shown is [clock]'s.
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
    ScreenFrame("Today", AwningStripe.Today, trailing = { AwningItems(onOpenBackRoom) }) {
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
                StepsPanel(Modifier.weight(1f))
                CaughtPanel(Modifier.weight(1f))
            }
            CaptionedTitle("Your waters", "skill levels $SOON", Modifier.padding(bottom = 8.dp))
            IslandMap()
        }
    }
}

/** The mockup's bait counter in its place, and the way to the Back room beside it. */
@Composable
private fun AwningItems(onOpenBackRoom: () -> Unit) = Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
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
        PixelText("Bait $SOON", PixelType.s, maxLines = 1)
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

/** One of the two half-width plates: an icon with a title, the count in large type, and [content]. */
@Composable
private fun CountPanel(icon: Icon, title: String, modifier: Modifier, content: @Composable () -> Unit) =
    PixelPanel(modifier.height(124.dp).semantics(mergeDescendants = true) {}) {
        Column(Modifier.padding(start = 10.dp, top = 8.dp, end = 10.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PixelSprite(PixelIcons.icon(icon), scale = 2)
                PixelText(title, PixelType.s, maxLines = 1)
            }
            PixelText(SOON, PixelType.l, Modifier.padding(top = 6.dp), maxLines = 1)
            content()
        }
    }

@Composable
private fun StepsPanel(modifier: Modifier) = CountPanel(Icon.boot, "Steps today", modifier) {
    // The empty track of UI spec 2.5: no steps are counted yet.
    Spacer(
        Modifier.padding(top = 8.dp, bottom = 6.dp).fillMaxWidth().height(12.dp).drawBehind {
            notchedOutline(Pal.ink, 2)
            box(Pal.sand, 0, 0)
        },
    )
    PixelText("$SOON to next bait", PixelType.s.copy(color = Pal.brown), maxLines = 1)
}

@Composable
private fun CaughtPanel(modifier: Modifier) = CountPanel(Icon.bucket, "Caught today", modifier) {
    Creel(Modifier.padding(top = 6.dp))
}

/** UI spec 2.12: twelve places, all empty. */
@Composable
private fun Creel(modifier: Modifier) {
    val metrics = LocalPixelMetrics.current
    Box(
        modifier.fillMaxWidth().height(40.dp).drawBehind {
            val widthUnits = size.width / metrics.unitPx
            val pitch = (widthUnits + CREEL_GAP) / CREEL_COLUMNS
            for (row in 0..1) for (column in 0 until CREEL_COLUMNS) {
                val left = metrics.snappedPx(pitch * column).toFloat()
                val right = metrics.snappedPx(pitch * (column + 1) - CREEL_GAP).toFloat()
                val top = (22 * row).dp.toPx()
                inset(left, top, size.width - right, size.height - top - 18.dp.toPx()) {
                    drawRect(Pal.sand)
                    insetFrame(Pal.clay, 2)
                }
            }
        },
    )
}

private const val CREEL_COLUMNS = 6
private const val CREEL_GAP = 4
