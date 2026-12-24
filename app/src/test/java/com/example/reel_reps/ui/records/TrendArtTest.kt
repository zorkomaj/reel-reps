package com.example.reel_reps.ui.records

import androidx.compose.ui.graphics.toArgb
import com.example.reel_reps.ui.pixel.Pal
import com.example.reel_reps.ui.pixel.PixelMap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The hashes come from a separate port of the mockup's code that equals its picture pixel for pixel. */
class TrendArtTest {
    private fun hash(map: PixelMap): String {
        var hash = 0x811c9dc5.toInt()
        for (argb in map.argb) {
            for (byte in listOf(argb shr 16, argb shr 8, argb, argb shr 24)) {
                hash = (hash xor (byte and 0xff)) * 0x01000193
            }
        }
        return hash.toUInt().toString(16).padStart(8, '0')
    }

    @Test
    fun drawsTheMockupsCharts() {
        assertEquals("71429273", hash(TrendArt.chart(listOf(40.0, 42.0, 45.0, 44.0, 49.0, 52.0, 55.0, 58.0))))
        assertEquals("29fc3a43", hash(TrendArt.chart(listOf(52.0, 55.0, 58.0, 60.0, 63.0, 66.0, 70.0, 72.0))))
        assertEquals("ff993899", hash(TrendArt.chart(listOf(110.0, 118.0, 124.0, 131.0, 140.0, 146.0, 153.0, 160.0))))
    }

    @Test
    fun oneWorkoutIsOneStep() = assertEquals("a66d8ea8", hash(TrendArt.chart(listOf(58.0))))

    @Test
    fun nothingButZeroesStaysOnTheFloor() {
        val chart = TrendArt.chart(listOf(0.0, 0.0))
        assertEquals(Pal.pine.toArgb(), chart[10, TrendArt.HEIGHT - 3])
    }

    @Test
    fun thePagesChartHoldsAllItsWorkouts() {
        val chart = TrendArt.chart(List(36) { 40.0 + it }, PAGE_CHART_WIDTH, PAGE_CHART_HEIGHT)
        assertEquals(PAGE_CHART_WIDTH, chart.width)
        assertTrue(chart.argb.contains(Pal.yellow.toArgb()))
    }
}
