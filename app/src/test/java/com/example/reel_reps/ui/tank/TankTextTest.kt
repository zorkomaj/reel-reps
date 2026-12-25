package com.example.reel_reps.ui.tank

import com.example.reel_reps.core.game.Water
import com.example.reel_reps.data.game.RevealedFish
import com.example.reel_reps.data.game.TankFish
import com.example.reel_reps.data.game.TankState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TankTextTest {
    private val bass = species("bass")
    private val pike = species("pike", Water.RIVER)
    private val inPlace = TankFish(1, caught(1, "bass", lengthMm = 580), bass)
    private val candidates = listOf(
        RevealedFish(caught(9, "pike", Water.RIVER, lengthMm = 912, shiny = true), pike, null),
        RevealedFish(caught(4, "bass"), bass, null),
    )

    @Test
    fun lengths() {
        assertEquals("58 cm", lengthText(580))
        assertEquals("58 cm", lengthText(584))
        assertEquals("59 cm", lengthText(585))
        assertEquals("10 cm", lengthText(100))
        assertEquals("9.9 cm", lengthText(99))
        assertEquals("4 cm", lengthText(40))
        assertEquals("0.8 cm", lengthText(8))
    }

    @Test
    fun places() = assertEquals("1 of 8 places", placesText(TankState(8, listOf(inPlace))))

    @Test
    fun anEmptyPlaceShowsAllCatchesAtOnce() {
        val state = pickerUiState(TankState(4, listOf(inPlace)), candidates, place = 0, water = null, swapping = false)
        assertNull(state.current)
        assertTrue(state.choosing)
        assertNull(state.nothing)
        assertEquals(listOf(9L, 4L), state.rows.map { it.catchId })
        assertEquals("91 cm · 24 Dec 2026", state.rows.first().detail)
        assertEquals("Pike, 91 cm, shiny, 24 Dec 2026", state.rows.first().description)
    }

    @Test
    fun aFilledPlaceShowsItsFishFirstAndTheListAfterSwap() {
        val tank = TankState(4, listOf(inPlace))
        val before = pickerUiState(tank, candidates, place = 1, water = null, swapping = false)
        assertEquals(1L, before.current?.catchId)
        assertFalse(before.choosing)
        assertTrue(pickerUiState(tank, candidates, place = 1, water = null, swapping = true).choosing)
    }

    @Test
    fun filtersByWaterAndNamesOnlyWatersWithCatches() {
        val state = pickerUiState(TankState(4, emptyList()), candidates, place = 0, water = Water.RIVER, swapping = false)
        assertEquals(listOf(null to "All", Water.RIVER to "River", Water.COAST to "Coast"), state.waters)
        assertEquals(listOf(9L), state.rows.map { it.catchId })
        val gone = pickerUiState(TankState(4, emptyList()), candidates, place = 0, water = Water.LAKE, swapping = false)
        assertNull(gone.water)
        assertEquals(2, gone.rows.size)
    }

    @Test
    fun saysWhyThereIsNothingToChoose() {
        fun nothing(tank: TankState) = pickerUiState(tank, emptyList(), place = 0, water = null, swapping = false).nothing
        assertEquals("No fish yet. Every finished set is a cast.", nothing(TankState(4, emptyList())))
        assertEquals("All your fish are in the tank already.", nothing(TankState(4, listOf(inPlace))))
    }
}
