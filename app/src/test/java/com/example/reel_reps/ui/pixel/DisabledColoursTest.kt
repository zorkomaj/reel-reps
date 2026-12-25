package com.example.reel_reps.ui.pixel

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

class DisabledColoursTest {
    /** WCAG 2: how far two colours are apart, from 1 to 21. */
    private fun contrast(a: Color, b: Color): Double {
        val (dark, light) = listOf(a.luminance() + .05, b.luminance() + .05).sorted()
        return light / dark
    }

    @Test
    fun aDisabledButtonCanStillBeRead() {
        val text = contrast(DisabledText, Pal.mist)
        assertTrue("text $text", text >= 4.5)
        val icon = contrast(DisabledIcon, Pal.mist)
        assertTrue("icon $icon", icon >= 3.0)
    }
}
