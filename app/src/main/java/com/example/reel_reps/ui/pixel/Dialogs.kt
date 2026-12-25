package com.example.reel_reps.ui.pixel

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.reel_reps.ui.shell.HoldReveals

/**
 * How long a question takes no taps after it has come up, nor the screen behind an overlay after that
 * has closed: the second tap of a double tap is not meant for what the first one brought up.
 */
private const val DEAF_MS = 350

/** Taps no further apart than this are at the same place. */
private val SAME_PLACE = 48.dp

private class Overlays {
    val open = mutableStateListOf<@Composable () -> Unit>()

    /** How many have closed so far. */
    var closed by mutableIntStateOf(0)
}

private val LocalOverlays = staticCompositionLocalOf<Overlays> { error("No PixelOverlayHost") }

/**
 * Wraps the whole app, inside [PixelGridProvider]. Dialogs opened anywhere in [content] are drawn
 * here, over everything else, so that they cover the bottom bar and both system bar areas as well.
 * When one closes, [content] takes no taps for the next [DEAF_MS] milliseconds.
 */
@Composable
fun PixelOverlayHost(content: @Composable () -> Unit) {
    val overlays = remember { Overlays() }
    // A screen reader must not wander behind an open dialog.
    val behind = if (overlays.open.isEmpty()) Modifier else Modifier.clearAndSetSemantics {}
    Box(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalOverlays provides overlays) {
            val deaf = if (overlays.closed == 0) Modifier else key(overlays.closed) { Modifier.noTapsAtFirst() }
            Box(Modifier.fillMaxSize().then(deaf).then(behind)) { content() }
        }
        overlays.open.forEach { overlay -> key(overlay) { overlay() } }
    }
}

/**
 * Draws [content] over the whole window for as long as this stays composed. No reveal comes up
 * over it, unless this is one itself and [holdsReveals] is false.
 */
@Composable
internal fun PixelOverlay(holdsReveals: Boolean = true, content: @Composable () -> Unit) {
    // Not within the content: that is composed by the host, outside of the shell and its hold.
    if (holdsReveals) HoldReveals()
    val overlays = LocalOverlays.current
    val current = rememberUpdatedState(content)
    DisposableEffect(overlays) {
        val overlay: @Composable () -> Unit = { current.value() }
        overlays.open.add(overlay)
        onDispose {
            overlays.open.remove(overlay)
            overlays.closed++
        }
    }
}

/**
 * The dithered ground of an overlay. It keeps every touch from the screen behind; [onTap] hears of
 * those beside the plate. System back means [onBack].
 */
@Composable
internal fun OverlayGround(
    title: String,
    onBack: () -> Unit,
    contentAlignment: Alignment,
    onTap: () -> Unit = {},
    content: @Composable BoxScope.() -> Unit,
) {
    val tapped by rememberUpdatedState(onTap)
    BackHandler(onBack = onBack)
    Box(
        Modifier
            .fillMaxSize()
            .pixelTile(TileArt.overlay, originXPx = 0, originYPx = 0)
            .pointerInput(Unit) { detectTapGestures { tapped() } }
            .semantics { paneTitle = title },
        contentAlignment = contentAlignment,
        content = content,
    )
}

/**
 * A question with two answers, over the whole window. System back means [onDismiss]; touches
 * outside the plate do nothing, nor do touches on the answers in the first [DEAF_MS] milliseconds.
 * It stays open until the caller stops composing it.
 */
@Composable
fun PixelDialog(
    title: String,
    message: String,
    confirmText: String,
    onConfirm: () -> Unit,
    dismissText: String,
    onDismiss: () -> Unit,
) {
    PixelOverlay { DialogPlate(title, message, confirmText, onConfirm, dismissText, onDismiss) }
}

@Composable
private fun DialogPlate(
    title: String,
    message: String,
    confirmText: String,
    onConfirm: () -> Unit,
    dismissText: String,
    onDismiss: () -> Unit,
) {
    TitledPlate(title, onDismiss) {
        PixelText(message, PixelType.s, Modifier.padding(top = 8.dp))
        Row(
            Modifier.fillMaxWidth().padding(top = 18.dp).noTapsAtFirst(),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            PixelButton(dismissText, onDismiss, Modifier.weight(1f))
            PixelButton(confirmText, onConfirm, Modifier.weight(1f), ButtonVariant.Go)
        }
    }
}

/** Shut for [DEAF_MS] milliseconds after each [once], and at first too unless [openAtFirst]. */
internal class TapGate(openAtFirst: Boolean = false) {
    var open by mutableStateOf(openAtFirst)
        internal set

    /** For a button that moves away under the finger, or must not do its work twice. */
    fun once(action: () -> Unit) {
        if (!open) return
        open = false
        action()
    }
}

/** Takes no taps in the first [DEAF_MS] milliseconds. */
@Composable
internal fun Modifier.noTapsAtFirst(): Modifier = noTapsWhileShut(remember { TapGate() })

/** Opens [gate] when its time has come. */
@Composable
internal fun Modifier.noTapsWhileShut(gate: TapGate): Modifier {
    OpenInTime(gate)
    if (gate.open) return this
    // Used up before the buttons see it, and never passed on to what lies behind.
    return pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
        }
    }
}

/**
 * Opens [gate] when its time has come, and until then takes no second tap where the last one was: a new
 * row may be there by now. Taps elsewhere are meant, and get through.
 */
@Composable
internal fun Modifier.noDoubleTapsWhileShut(gate: TapGate): Modifier {
    OpenInTime(gate)
    return pointerInput(gate) {
        var last = Offset.Unspecified
        awaitPointerEventScope {
            while (true) {
                for (change in awaitPointerEvent(PointerEventPass.Initial).changes.filter { it.changedToDown() }) {
                    val again = last != Offset.Unspecified && (change.position - last).getDistance() <= SAME_PLACE.toPx()
                    if (!gate.open && again) change.consume()
                    last = change.position
                }
            }
        }
    }
}

@Composable
private fun OpenInTime(gate: TapGate) = LaunchedEffect(gate, gate.open) {
    if (gate.open) return@LaunchedEffect
    deafTime()
    gate.open = true
}

/** Returns after [DEAF_MS] milliseconds. */
internal suspend fun deafTime() {
    val startMs = withFrameMillis { it }
    while (withFrameMillis { it } - startMs < DEAF_MS) Unit
}

/** A choice between [options], or none, one button below the other. Otherwise like [PixelDialog]. */
@Composable
fun PixelMenu(title: String, options: List<Pair<String, () -> Unit>>, dismissText: String, onDismiss: () -> Unit) {
    PixelOverlay {
        TitledPlate(title, onDismiss) {
            Column(Modifier.noTapsAtFirst()) {
                for ((text, onClick) in options + (dismissText to onDismiss)) {
                    PixelButton(text, onClick, Modifier.fillMaxWidth().padding(top = 18.dp))
                }
            }
        }
    }
}

@Composable
private fun TitledPlate(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) =
    OverlayGround(title, onBack = onBack, contentAlignment = Alignment.Center) {
        ClearFocusBehind()
        PixelPanel(Modifier.width(372.dp)) {
            Column(Modifier.padding(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 20.dp)) {
                PixelText(title, PixelType.m, Modifier.semantics { heading() })
                content()
            }
        }
    }
