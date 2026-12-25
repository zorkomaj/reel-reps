package com.example.reel_reps.core.sprite

import org.junit.Assert.assertEquals
import org.junit.Test

class SpriteCanvasTest {
    private fun Sprite.rows() = List(height) { y ->
        List(width) { x ->
            when (val colour = argb[y * width + x]) {
                0 -> "."
                else -> Tone.entries.single { it.argb == colour }.name.take(2)
            }
        }.joinToString(" ")
    }

    @Test
    fun theOutlineIsTheAnimalsOwnOnLitEdgesAndInkElsewhere() {
        val canvas = SpriteCanvas(5, 5)
        canvas.rect(2, 2, 2, 1, Tone.red)
        assertEquals(listOf(". pl pl .", "in re re in", ". in in ."), canvas.finish(Tone.plum, SpriteLook()).rows())
    }

    @Test
    fun aThreadHasNoOutline() {
        val canvas = SpriteCanvas(3, 3)
        canvas.put(1, 1, Tone.red, Part.THREAD)
        assertEquals(listOf("re"), canvas.finish(Tone.plum, SpriteLook()).rows())
    }

    @Test
    fun aSilhouetteHasOneColourAndItsEdgeAnother() {
        val canvas = SpriteCanvas(1, 1)
        canvas.put(0, 0, Tone.red)
        assertEquals(listOf(". wo .", "wo wo wo", ". wo ."), canvas.finish(Tone.plum, SpriteLook(silhouette = Tone.wood)).rows())
        val look = SpriteLook(silhouette = Tone.white, edge = Tone.ink)
        assertEquals(listOf(". in .", "in wh in", ". in ."), canvas.finish(Tone.plum, look).rows())
    }

    @Test
    fun pixelsOutsideAreCountedAsLost() {
        val canvas = SpriteCanvas(3, 3)
        canvas.disc(1, 1, 1, Tone.red)
        assertEquals(0, canvas.lost)
        canvas.line(0, 0, 4, 0, Tone.sea)
        assertEquals(2, canvas.lost)
    }

    @Test
    fun ditherPaintsTheShareItIsAskedFor() {
        val canvas = SpriteCanvas(8, 8)
        canvas.dither(0, 0, 8, 8, Tone.sea, .25)
        assertEquals(16, (0 until 64).count { canvas.toneAt(it % 8, it / 8) != null })
    }
}
