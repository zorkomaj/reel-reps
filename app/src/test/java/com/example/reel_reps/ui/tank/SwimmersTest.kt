package com.example.reel_reps.ui.tank

import com.example.reel_reps.data.game.TankFish
import com.example.reel_reps.ui.pixel.PixelMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class SwimmersTest {
    private val warnings = mutableListOf<String>()

    private val tank = listOf("bass", "pike", "bream").mapIndexed { place, id ->
        TankFish(place, caught(place + 1L, id), species(id))
    }

    /** Each as wide as its place says, to tell them apart. */
    private fun drawn(fish: TankFish): Swimmer {
        val drawing = PixelMap(fish.place + 1, 1, IntArray(fish.place + 1))
        return Swimmer(drawing, drawing, shiny = false)
    }

    private fun swimmers(draw: suspend (TankFish) -> Swimmer) = Swimmers({ message, _ -> warnings += message }, draw)

    private fun Swimmers.widths(): List<Int> = runBlocking { of(tank) }.map { it.full.width }

    @Test
    fun allSwimInTheOrderOfTheirPlaces() {
        assertEquals(listOf(1, 2, 3), swimmers(::drawn).widths())
        assertEquals(emptyList<String>(), warnings)
    }

    @Test
    fun oneThatCannotBeDrawnIsLeftOutAndTheOthersSwimAsThemselves() {
        val swimmers = swimmers { if (it.species.id == "pike") error("no such fin") else drawn(it) }
        repeat(3) { assertEquals(listOf(1, 3), swimmers.widths()) }
        assertEquals("logged once", listOf("Could not draw pike"), warnings)
    }

    @Test
    fun aCancelledDrawingIsNotAFailure() {
        assertThrows(CancellationException::class.java) { swimmers { throw CancellationException() }.widths() }
        assertEquals(emptyList<String>(), warnings)
    }
}
