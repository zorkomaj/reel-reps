package com.example.reel_reps.ui.shell

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.reel_reps.ui.pixel.Awning
import com.example.reel_reps.ui.pixel.AwningStripe
import com.example.reel_reps.ui.pixel.LocalPixelMetrics
import com.example.reel_reps.ui.pixel.SIGN_MAX_WIDTH
import com.example.reel_reps.ui.pixel.TileArt
import com.example.reel_reps.ui.pixel.pixelTile

/** UI spec 3.0. The screen starts under the awning's last 20 units and ends 2 below the bar's edge. */
private const val SCREEN_BELOW_AWNING_TOP = 48
internal const val SCREEN_ABOVE_NAVIGATION = 82

@Composable
fun statusBarHeight(): Dp = with(LocalDensity.current) { WindowInsets.statusBars.getTop(this).toDp() }

@Composable
private fun navigationBarHeight(): Dp =
    with(LocalDensity.current) { WindowInsets.navigationBars.getBottom(this).toDp() }

/** One screen: the awning with its sign, and the area below it, as wide as the window. */
@Composable
fun ScreenFrame(
    title: String,
    stripe: AwningStripe,
    trailing: @Composable () -> Unit = {},
    signMaxWidth: Int = SIGN_MAX_WIDTH,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val top = statusBarHeight()
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .padding(
                    top = top + SCREEN_BELOW_AWNING_TOP.dp,
                    bottom = navigationBarHeight() + SCREEN_ABOVE_NAVIGATION.dp,
                ),
            content = content,
        )
        Box(Modifier.padding(top = top)) { Awning(title, stripe, signMaxWidth, trailing) }
    }
}

/** The sand behind every screen. It starts at the screen area's top left and never scrolls. */
@Composable
fun Modifier.sandGround(): Modifier {
    val top = with(LocalDensity.current) { (statusBarHeight() + SCREEN_BELOW_AWNING_TOP.dp).roundToPx() }
    return pixelTile(TileArt.sand, LocalPixelMetrics.current.columnLeftPx, top)
}
