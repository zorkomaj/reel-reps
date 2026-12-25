package com.example.reel_reps.ui.fish

import com.example.reel_reps.core.game.Rarity
import com.example.reel_reps.core.game.Water
import com.example.reel_reps.core.roster.Habitat
import com.example.reel_reps.core.roster.Species
import com.example.reel_reps.core.roster.TypicalBasis
import com.example.reel_reps.core.sprite.Fin
import com.example.reel_reps.core.sprite.SpriteForm
import com.example.reel_reps.core.sprite.SpriteLook
import com.example.reel_reps.core.sprite.SpriteSpec
import com.example.reel_reps.core.sprite.Sprites
import com.example.reel_reps.core.sprite.Tone
import com.example.reel_reps.ui.pixel.PixelMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test

class FishImagesTest {
    private val warnings = mutableListOf<String>()

    /** What has failed is kept for the process, so every test has a drawing of its own: [deep]. */
    private fun species(deep: Double) = Species(
        id = "sample", no = 1, name = "Sample", scientific = "Sample", water = Water.COAST, rarity = Rarity.COMMON,
        typicalMm = 300, maxMm = 600, typicalBasis = TypicalBasis.ESTIMATED, habitat = Habitat.MARINE, about = "",
        sources = emptyList(), sprite = SpriteSpec(SpriteForm.seabass, deep = deep),
    )

    private fun draw(species: Species, box: FishBox = FishBox.CREEL, drawer: suspend () -> FishImages.Drawing) = runBlocking {
        FishImages.fittedOrNull(species, box, SpriteLook(), { message, _ -> warnings += message }, drawer)
    }

    @Test
    fun aFailedDrawingIsLoggedOnceAndNotTriedAgain() {
        var tries = 0
        repeat(3) {
            assertNull(draw(species(1.01)) { tries++; error("no such fin") })
        }
        assertEquals(1, tries)
        assertEquals(listOf("Could not draw sample"), warnings)
    }

    @Test
    fun aFailureInOneBoxLeavesTheOthersAlone() {
        val drawing = FishImages.Drawing(PixelMap(1, 1, IntArray(1)))
        assertNull(draw(species(1.02)) { error("too small") })
        assertSame(drawing, draw(species(1.02), FishBox.PAGE) { drawing })
    }

    @Test
    fun aDrawingThatWasCancelledIsNotAFailure() {
        val drawing = FishImages.Drawing(PixelMap(1, 1, IntArray(1)))
        assertThrows(CancellationException::class.java) { draw(species(1.03)) { throw CancellationException() } }
        assertSame(drawing, draw(species(1.03)) { drawing })
        assertEquals(emptyList<String>(), warnings)
    }

    /** The emulator test of the journal relies on it. */
    @Test
    fun aFinWithOneColourCannotBeDrawn() {
        val fin = Fin(a = .3, b = .5, h = listOf(.1, .1), c = listOf(Tone.red))
        val sprite = species(1.0).sprite.copy(fins = listOf(fin))
        assertThrows(Exception::class.java) { Sprites.fit(sprite, 52, 31) }
    }
}
