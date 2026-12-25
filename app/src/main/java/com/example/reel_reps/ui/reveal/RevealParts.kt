package com.example.reel_reps.ui.reveal

import android.os.Process
import android.os.SystemClock
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.reel_reps.ui.pixel.LocalReducedMotion
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelPanel
import com.example.reel_reps.ui.pixel.PixelText
import com.example.reel_reps.ui.pixel.PixelType
import com.example.reel_reps.ui.pixel.TypeToken
import com.example.reel_reps.ui.pixel.artColumn
import com.example.reel_reps.ui.pixel.box
import com.example.reel_reps.ui.pixel.insetFrame
import com.example.reel_reps.ui.shell.statusBarHeight
import kotlinx.coroutines.delay

// What the reveal of a catch and the haul from the sea have in common.

/** The mockup's panel starts at 150, below a status bar of 28. */
private const val PANEL_BELOW_STATUS_BAR = 122

/** The banner stands 34 units and its outline out of the panel. */
private const val BANNER_ABOVE = 34
private const val LEAST_BELOW_STATUS_BAR = BANNER_ABOVE + 8

/** The panel's outline and shadow, and a little ground. */
private const val PANEL_BOTTOM_MARGIN = 16

/** The one moment of the art that is shown under reduced motion: UI spec 4.7. */
private const val STILL_SECONDS = 1.3

/**
 * How many milliseconds of a reveal have been played, of [endMs]. Under reduced motion it is over when
 * it opens. To be called outside of the overlay, whose content is new after the activity was.
 */
@Composable
internal fun rememberPlayed(endMs: Int): MutableIntState {
    val still = LocalReducedMotion.current
    return rememberSaveable { mutableIntStateOf(if (still) endMs else 0) }
}

/** Moves [played] on to [endMs] once it is [ready], and only while it can be seen. */
@Composable
internal fun Play(played: MutableIntState, endMs: Int, ready: Boolean = true) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(played, ready, lifecycle) {
        if (!ready || played.intValue >= endMs) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            val before = played.intValue
            val startMs = withFrameMillis { it }
            while (played.intValue < endMs) {
                val now = before + (withFrameMillis { it } - startMs).toInt()
                // A tap may have skipped to the end meanwhile.
                played.intValue = maxOf(played.intValue, minOf(now, endMs))
            }
        }
    }
}

/** The seconds of all moving art, which count from the start of the app. */
@Composable
internal fun artSeconds(): State<Double> {
    val still = LocalReducedMotion.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    fun now() = if (still) STILL_SECONDS else (SystemClock.uptimeMillis() - Process.getStartUptimeMillis()) / 1_000.0
    return produceState(now(), still, lifecycle) {
        if (still) return@produceState
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                value = now()
                delay(RevealTimeline.ART_FRAME_MS.toLong())
            }
        }
    }
}

/** The plate with its banner, [panelY] and [bannerY] units above their places. No banner if that is null. */
@Composable
internal fun RevealPanel(banner: String, panelY: Int, bannerY: Float?, content: @Composable BoxScope.() -> Unit) {
    val top = statusBarHeight()
    val navigationBars = WindowInsets.navigationBars
    Box(
        // In the mockup's place, or higher up if the window is too low for that.
        Modifier.layout { measurable, constraints ->
            val least = (top + LEAST_BELOW_STATUS_BAR.dp).roundToPx()
            val bottom = constraints.maxHeight - navigationBars.getBottom(this) - PANEL_BOTTOM_MARGIN.dp.roundToPx()
            val panel = measurable.measure(constraints.copy(minHeight = 0, maxHeight = maxOf(0, bottom - least)))
            val y = minOf((top + PANEL_BELOW_STATUS_BAR.dp).roundToPx(), bottom - panel.height).coerceAtLeast(least)
            layout(panel.width, constraints.maxHeight) { panel.place(0, y) }
        },
    ) {
        PixelPanel(Modifier.artColumn().padding(horizontal = 20.dp).offset(y = panelY.dp)) {
            Box {
                content()
                Banner(
                    banner,
                    Modifier
                        .align(Alignment.TopCenter)
                        .offset(y = -BANNER_ABOVE.dp + (bannerY ?: 0f).dp)
                        .shownIf(bannerY != null),
                )
            }
        }
    }
}

/** Keeps its place while it is not to be seen, or heard of. */
internal fun Modifier.shownIf(shown: Boolean): Modifier =
    if (shown) this else drawWithContent {}.clearAndSetSemantics {}

/** UI spec 3.4. It takes the place of its box alone, not of the outline. */
@Composable
private fun Banner(text: String, modifier: Modifier) = Row(modifier) {
    RibbonTail(mirrored = false)
    Box(
        Modifier
            .height(56.dp)
            .drawBehind {
                box(Pal.ink, 0, 8)
                box(Pal.ink, 0, 4)
                box(Pal.ink, 0, -4)
                box(Pal.ink, 4, 0)
                box(Pal.ink, -4, 0)
                box(Pal.wine, 0, 0)
                drawRect(Pal.pink, size = Size(size.width, 4.dp.toPx()))
            }
            .padding(horizontal = 22.dp),
    ) {
        PixelText(text, PixelType.style(TypeToken.XL, lineHeight = 56).copy(color = Pal.white), maxLines = 1)
    }
    RibbonTail(mirrored = true)
}

/** What the swallow-tail cut leaves of the left tail: left, top, right and bottom in units. */
private val TAIL_PARTS = listOf(
    listOf(0, 0, 8, 10),
    listOf(0, 40, 8, 50),
    listOf(8, 0, 16, 18),
    listOf(8, 32, 16, 50),
    listOf(16, 0, 26, 50),
)

@Composable
private fun RibbonTail(mirrored: Boolean) = Spacer(
    Modifier.padding(top = 14.dp).size(26.dp, 50.dp).drawBehind {
        for ((left, top, right, bottom) in TAIL_PARTS) {
            if (mirrored) tailPart(26 - right, top, 26 - left, bottom) else tailPart(left, top, right, bottom)
        }
    },
)

/** The frame follows the whole box, so that the cut has no ink edge. */
private fun DrawScope.tailPart(left: Int, top: Int, right: Int, bottom: Int) =
    clipRect(left.dp.toPx(), top.dp.toPx(), right.dp.toPx(), bottom.dp.toPx()) {
        drawRect(Pal.red)
        insetFrame(Pal.ink, 4)
    }
