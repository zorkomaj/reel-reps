package com.example.reel_reps.ui.workout

import android.os.Process
import android.os.SystemClock
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.reel_reps.core.rest.RestPhase
import com.example.reel_reps.core.rest.RestState
import com.example.reel_reps.ui.pixel.ButtonBox
import com.example.reel_reps.ui.pixel.ButtonVariant
import com.example.reel_reps.ui.pixel.LocalPixelMetrics
import com.example.reel_reps.ui.pixel.LocalReducedMotion
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelText
import com.example.reel_reps.ui.pixel.PixelType
import com.example.reel_reps.ui.pixel.TypeToken
import com.example.reel_reps.ui.pixel.artColumn
import com.example.reel_reps.ui.pixel.box
import com.example.reel_reps.ui.pixel.drawPixels
import com.example.reel_reps.ui.pixel.notchedOutline
import com.example.reel_reps.ui.pixel.toImageBitmap
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/** The width of a digit's box in the fonts' ems: UI spec 1.5. */
private const val DIGIT_EM = 0.43f

/** The mockup redraws its art about 12 times a second: UI spec 4.1. */
private const val FRAME_MS = 83L

/** The one moment of the art that is shown under reduced motion: UI spec 4.7. */
private const val STILL_SECONDS = 1.3

/** How long the scene says that a rest is over before it is idle again. */
private const val OVER_SHOWN_MS = 4_000L

/**
 * The sea across the window, with a clock over it: UI spec 3.2, and 3.3 during a [rest]. Its first 20
 * units lie under the awning. [restSec] is how long the next rest will be. [onOverSeen] is called
 * once the end of a rest has been on the screen for a while, [onClockSetBack] when the time is before
 * the beginning of the rest. With [hooked] the rest ends in a bite.
 */
@Composable
fun PierScene(
    restSec: Int,
    rest: RestState?,
    hooked: Boolean,
    clock: () -> Long,
    onReelIn: () -> Unit,
    onOverSeen: (RestState) -> Unit,
    onClockSetBack: () -> Unit,
) {
    val metrics = LocalPixelMetrics.current
    val moment by sceneMoment(rest, clock, onClockSetBack)
    val phase = rest?.phase(moment.nowMs)
    val tackle = tackleDuring(rest, moment.nowMs, hooked)
    // Not kept for the life of the process like the kit's sprites: the next one comes at once.
    val image = remember(metrics, moment.artSeconds, tackle) {
        PierArt.scene(moment.artSeconds, tackle, metrics.artColumnsLeft, metrics.artColumnsRight).toImageBitmap()
    }
    val topLeft = IntOffset(metrics.columnLeftPx - metrics.artColumnsLeft * metrics.artPx, 0)
    if (rest != null && phase == RestPhase.OVER) SeenAfterAWhile(rest, onOverSeen)
    Box(
        Modifier
            .fillMaxWidth()
            .height((PierArt.HEIGHT * 2).dp)
            .drawBehind { drawPixels(image, topLeft, metrics.artPx) },
    ) {
        Box(Modifier.artColumn()) {
            Clock(
                label = restLabel(phase, hooked),
                text = restText(rest?.remainingSec(moment.nowMs) ?: restSec),
                modifier = Modifier.padding(start = 16.dp, top = 32.dp),
            )
            if (rest != null && phase != RestPhase.OVER) {
                RestBar(rest.progress(moment.nowMs), Modifier.padding(start = 12.dp, top = 142.dp))
                ButtonBox(
                    onClick = onReelIn,
                    modifier = Modifier.padding(start = 314.dp, top = 104.dp).size(84.dp, 48.dp),
                    variant = ButtonVariant.Sun,
                    sidePadding = 4.dp,
                ) { PixelText("Reel in", PixelType.s.copy(color = it), maxLines = 1) }
            }
        }
    }
}

/** What the line shows at [nowMs]. Only the last moment of the [rest] tells whether a fish is [hooked]. */
internal fun tackleDuring(rest: RestState?, nowMs: Long, hooked: Boolean): Tackle = when (rest?.phase(nowMs)) {
    null -> Tackle.Hanging
    RestPhase.CASTING -> Tackle.Flying(rest.castProgress(nowMs))
    RestPhase.RESTING -> Tackle.Bobbing
    RestPhase.SETTLING -> if (hooked) Tackle.Biting else Tackle.Settled
    RestPhase.OVER -> Tackle.Settled
}

/** What one redraw goes by: the seconds of the moving art, and the phone's time for the rest. */
private data class Moment(val artSeconds: Double, val nowMs: Long)

/**
 * Follows the time while the screen is at least STARTED. The art counts from the start of the app,
 * as the mockup's does from the loading of its page, so that it does not jump when it scrolls back in.
 */
@Composable
private fun sceneMoment(rest: RestState?, clock: () -> Long, onClockSetBack: () -> Unit): State<Moment> {
    val setBack by rememberUpdatedState(onClockSetBack)
    val still = LocalReducedMotion.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    fun moment() = Moment(
        artSeconds = if (still) STILL_SECONDS else (SystemClock.uptimeMillis() - Process.getStartUptimeMillis()) / 1_000.0,
        nowMs = clock(),
    )
    return produceState(moment(), rest, still, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            do {
                value = moment()
                if (rest?.hasBegun(value.nowMs) == false) setBack()
                delay(FRAME_MS)
            } while (rest != null || !still)
        }
    }
}

@Composable
private fun SeenAfterAWhile(rest: RestState, onSeen: (RestState) -> Unit) {
    val seen by rememberUpdatedState(onSeen)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(rest, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            delay(OVER_SHOWN_MS)
            seen(rest)
        }
    }
}

/** How much of a bar of [widthPx] is filled at [progress], 0 to 1, in whole art pixels. */
internal fun filledPx(widthPx: Int, progress: Double, artPx: Int): Int =
    minOf(widthPx, (widthPx * progress / artPx).roundToInt() * artPx)

/** UI spec 2.5, in red: 10 units of colour and 2 of ink, over and over, cut off at [progress]. */
@Composable
private fun RestBar(progress: Double, modifier: Modifier) {
    val artPx = LocalPixelMetrics.current.artPx
    Spacer(
        modifier.size(288.dp, 12.dp).drawBehind {
            notchedOutline(Pal.ink, 2)
            drawRect(Pal.sand)
            val end = filledPx(size.width.roundToInt(), progress, artPx).toFloat()
            drawRect(Pal.red, size = Size(end, size.height))
            var line = 10.dp.toPx()
            while (line < end) {
                drawRect(Pal.ink, Offset(line, 0f), Size(minOf(2.dp.toPx(), end - line), size.height))
                line += 12.dp.toPx()
            }
        },
    )
}

/** As wide as the widest label, in whole art pixels, so that the clock does not grow when it changes. */
@Composable
private fun widestLabel(style: TextStyle): Dp {
    val measurer = rememberTextMeasurer()
    val artPx = LocalPixelMetrics.current.artPx
    val widest = remember(measurer, style) {
        val labels = (RestPhase.entries + null).map { restLabel(it) } + restLabel(RestPhase.SETTLING, hooked = true)
        labels.maxOf { measurer.measure(it, style, maxLines = 1).size.width }
    }
    return with(LocalDensity.current) { ((widest + artPx - 1) / artPx * artPx).toDp() }
}

private val clockLabel: TextStyle
    @Composable get() = PixelType.style(TypeToken.S, lineHeight = 18).copy(color = Pal.white)

/** UI spec 2.20. The two frames lie outside the box, 8 units in all. */
@Composable
private fun Clock(label: String, text: String, modifier: Modifier) = Column(
    modifier
        .semantics(mergeDescendants = true) {}
        .drawBehind {
            for (dx in listOf(-4, 4)) for (dy in listOf(-4, 4)) box(Pal.ink, dx, dy)
            box(Pal.ink, 8, 0)
            box(Pal.ink, -8, 0)
            box(Pal.ink, 0, 8)
            box(Pal.ink, 0, -8)
            box(Pal.white, 4, 0)
            box(Pal.white, -4, 0)
            box(Pal.white, 0, 4)
            box(Pal.white, 0, -4)
            box(Pal.ink, 0, 0)
        }
        .padding(start = 10.dp, top = 6.dp, end = 10.dp, bottom = 8.dp)
        .widthIn(min = widestLabel(clockLabel)),
) {
    PixelText(label, clockLabel, maxLines = 1)
    TabularText(
        text,
        PixelType.style(TypeToken.XL, lineHeight = 36).copy(color = Pal.yellow),
        Modifier.padding(top = 2.dp),
    )
}

/** Every digit in a box of its own, so that the text does not move when one changes. */
@Composable
private fun TabularText(text: String, style: TextStyle, modifier: Modifier) = Row(
    modifier.clearAndSetSemantics { this.text = AnnotatedString(text) },
) {
    for (char in text) {
        if (char.isDigit()) {
            Box(Modifier.width((DIGIT_EM * style.fontSize.value).dp), Alignment.TopCenter) {
                PixelText("$char", style, maxLines = 1)
            }
        } else {
            PixelText("$char", style, maxLines = 1)
        }
    }
}
