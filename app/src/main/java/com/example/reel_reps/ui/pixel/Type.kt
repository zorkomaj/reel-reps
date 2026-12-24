package com.example.reel_reps.ui.pixel

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
import com.example.reel_reps.R
import kotlin.math.floor

private val Jersey10 = FontFamily(Font(R.font.jersey10_regular))
private val Jersey15 = FontFamily(Font(R.font.jersey15_regular))

/** Font size in device pixels at which one font pixel is one device pixel: UI spec 1.4. */
private const val JERSEY_10_PX = 56f / 3f
private const val JERSEY_15_PX = 27f

/** Keeps a whole number that came out a hair too small from being floored to the one below. */
private const val ROUNDING = 0.01f

/** The sizes of UI spec 1.5. Each is a whole number of device pixels per font pixel. */
enum class TypeToken {
    S, M, L, XL, XXL;

    fun fontPixelPx(artPx: Int): Int = when (this) {
        S, M -> (artPx + 1) / 2
        L -> artPx
        XL -> artPx * 3 / 2
        XXL -> artPx * 2
    }
}

/** The type scale of UI spec 1.5, each with its default line height, in ink. */
object PixelType {
    val s: TextStyle @Composable @ReadOnlyComposable get() = style(TypeToken.S, lineHeight = 20)
    val m: TextStyle @Composable @ReadOnlyComposable get() = style(TypeToken.M, lineHeight = 28)
    val l: TextStyle @Composable @ReadOnlyComposable get() = style(TypeToken.L, lineHeight = 32)
    val xl: TextStyle @Composable @ReadOnlyComposable get() = style(TypeToken.XL, lineHeight = 44)
    val xxl: TextStyle @Composable @ReadOnlyComposable get() = style(TypeToken.XXL, lineHeight = 52)

    /** The awning's sign. */
    val sign: TextStyle @Composable @ReadOnlyComposable get() = style(TypeToken.L, lineHeight = 36)

    /** A size with one of the other line heights the spec lists for it, in units. */
    @Composable
    @ReadOnlyComposable
    fun style(token: TypeToken, lineHeight: Int): TextStyle = style(token, lineHeight, LocalPixelMetrics.current)

    internal fun style(token: TypeToken, lineHeight: Int, metrics: PixelMetrics): TextStyle {
        val jersey15 = token == TypeToken.M
        val fontPx = token.fontPixelPx(metrics.artPx) * if (jersey15) JERSEY_15_PX else JERSEY_10_PX
        return TextStyle(
            color = Pal.ink,
            fontFamily = if (jersey15) Jersey15 else Jersey10,
            fontSize = (fontPx / metrics.unitPx).sp,
            lineHeight = lineHeight.sp,
            lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
            platformStyle = PlatformTextStyle(includeFontPadding = false),
        )
    }

    /**
     * From the top of the line to its baseline: (line height − content height) / 2 + ascent, with
     * the ascent and descent of UI spec 1.4. The mockup's browser drops the half units.
     */
    internal fun baselineUnits(style: TextStyle): Float {
        val em = style.fontSize.value
        val ascent = if (style.fontFamily == Jersey15) 1050f / 1350f * em else 1125f / 1400f * em
        val content = if (style.fontFamily == Jersey15) em else 1500f / 1400f * em
        return floor((style.lineHeight.value - content) / 2 + ascent + ROUNDING)
    }
}
