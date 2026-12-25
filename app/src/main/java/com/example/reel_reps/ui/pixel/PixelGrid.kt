package com.example.reel_reps.ui.pixel

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlin.math.floor

/** UI spec 7.1: one art pixel is a whole number of device pixels, one unit is half an art pixel. */
object PixelGrid {
    /** Width of the mockup in units and in art pixels. */
    const val COLUMN_UNITS = 412
    const val COLUMN_ART = 206

    fun artPx(windowWidthPx: Int): Int = maxOf(1, windowWidthPx / COLUMN_ART)

    fun unitPx(windowWidthPx: Int): Float = artPx(windowWidthPx) / 2f

    /** Device pixels per art pixel for one of the UI spec's sprite scales, 1 to 5. */
    fun spritePx(scale: Int, artPx: Int): Int = floor(scale * artPx / 2.0 + 0.5).toInt()
}

/** The grid of the current window. [realDensity] is the device's own, before the units replace it. */
@Immutable
data class PixelMetrics(val windowWidthPx: Int, val realDensity: Float) {
    val artPx: Int = PixelGrid.artPx(windowWidthPx)
    val unitPx: Float = PixelGrid.unitPx(windowWidthPx)

    /** Left edge of the centred 412-unit column. */
    val columnLeftPx: Int = (windowWidthPx - PixelGrid.COLUMN_ART * artPx) / 2

    /** Whole art pixels needed on either side of the column to reach the window's edges. */
    val artColumnsLeft: Int = artPxToCover(columnLeftPx)
    val artColumnsRight: Int = artPxToCover(windowWidthPx - columnLeftPx - PixelGrid.COLUMN_ART * artPx)

    private fun artPxToCover(px: Int): Int = (px + artPx - 1) / artPx

    fun unitsForRealDp(dp: Float): Float = dp * realDensity / unitPx

    /** Device pixels of a position that the mockup's browser first snapped to a whole unit. */
    fun snappedPx(units: Float): Int = floor(floor(units + 0.5f) * unitPx + 0.5f).toInt()
}

val LocalPixelMetrics = staticCompositionLocalOf<PixelMetrics> { error("No PixelGridProvider") }

internal const val MIN_TOUCH_REAL_DP = 48f

/** Inside this, 1.dp is one unit of the UI spec, and touch targets are still at least 48 real dp. */
@Composable
fun PixelGridProvider(content: @Composable () -> Unit) {
    val windowWidthPx = LocalWindowInfo.current.containerSize.width
    val realDensity = LocalDensity.current.density
    val metrics = remember(windowWidthPx, realDensity) { PixelMetrics(windowWidthPx, realDensity) }
    val realViewConfiguration = LocalViewConfiguration.current
    val viewConfiguration = remember(metrics, realViewConfiguration) {
        val side = metrics.unitsForRealDp(MIN_TOUCH_REAL_DP).dp
        object : ViewConfiguration by realViewConfiguration {
            override val minimumTouchTargetSize = DpSize(side, side)
        }
    }
    CompositionLocalProvider(
        LocalPixelMetrics provides metrics,
        LocalDensity provides Density(metrics.unitPx, fontScale = 1f),
        LocalViewConfiguration provides viewConfiguration,
        content = content,
    )
}

/** Fills the window's width and lays its content out in the centred 412-unit column. */
@Composable
fun Modifier.artColumn(): Modifier {
    val metrics = LocalPixelMetrics.current
    return fillMaxWidth().layout { measurable, constraints ->
        val width = PixelGrid.COLUMN_ART * metrics.artPx
        val column = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
        layout(constraints.maxWidth, column.height) { column.place(metrics.columnLeftPx, 0) }
    }
}
