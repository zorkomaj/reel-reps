package com.example.reel_reps.core.sprite

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OddFormsTest {
    private val lengths = listOf(10, 22, 40, 82, 120)
    private val variants = 0..2
    private val drab = Colours(
        b = listOf(Tone.black, Tone.night, Tone.dusk),
        e = listOf(Tone.slate, Tone.steel),
        f = listOf(Tone.navy, Tone.sea),
        x = Tone.aqua,
        o = Tone.ink,
    )

    private fun paint(
        form: SpriteForm,
        length: Int,
        variant: Int = 0,
        c: Colours = Colours(),
        pat: Pattern = Pattern.none,
        spots: Spots? = null,
        deep: Double = 1.0,
        shortTail: Boolean = false,
    ): SpriteCanvas = OddForms.art.getValue(form).paint(length, TemplatePaint(c, pat, spots, variant, deep, shortTail))

    private fun SpriteCanvas.sprite(look: SpriteLook = SpriteLook()) = finish(Tone.ink, look)

    private fun eachDrawing(check: (String, SpriteForm, Int, Int) -> Unit) {
        for (form in OddForms.art.keys) for (variant in variants) for (length in lengths) {
            check("$form, variant $variant, length $length", form, length, variant)
        }
    }

    @Test
    fun everyOddFormHasArt() {
        val planned = SpriteForm.entries.filter { it >= SpriteForm.seahorse && it <= SpriteForm.mudskipper }
        assertEquals(planned.toSet(), OddForms.art.keys)
        assertEquals(13, planned.size)
    }

    @Test
    fun theLongestSideIsTheLengthAndNothingIsCutOff() = eachDrawing { name, form, length, variant ->
        val canvas = paint(form, length, variant)
        assertEquals(name, 0, canvas.lost)
        val longest = maxOf(canvas.width, canvas.height)
        assertTrue("$name is $longest long", longest in length - maxOf(1, length / 20)..length)
        // The outline goes all the way round.
        val sprite = canvas.sprite()
        assertEquals(name, canvas.width + 2, sprite.width)
        assertEquals(name, canvas.height + 2, sprite.height)
    }

    @Test
    fun itAlsoFitsAtTheEndsOfDepthAndInTheOtherFrame() {
        for (form in OddForms.art.keys) for (variant in variants) for (length in lengths) for (deep in listOf(.6, 1.5)) for (short in listOf(false, true)) {
            val canvas = paint(form, length, variant, deep = deep, shortTail = short)
            assertEquals("$form $variant $length $deep $short", 0, canvas.lost)
        }
    }

    @Test
    fun everyVariantDiffers() {
        for (form in OddForms.art.keys) for (length in lengths) {
            val drawn = variants.map { v -> paint(form, length, v).sprite().let { listOf(it.width, it.height) + it.argb.toList() } }
            assertEquals("$form at $length", 3, drawn.toSet().size)
        }
    }

    @Test
    fun theSameCallGivesTheSamePixels() = eachDrawing { name, form, length, variant ->
        val spots = Spots(12, .03, 7)
        val one = paint(form, length, variant, drab, Pattern.bars, spots).sprite()
        val two = paint(form, length, variant, drab, Pattern.bars, spots).sprite()
        assertEquals(name, one.width, two.width)
        assertArrayEquals(name, one.argb, two.argb)
    }

    @Test
    fun onlyTheColoursOfThePalette() {
        val palette = Tone.entries.map { it.argb }.toSet() + 0
        eachDrawing { name, form, length, variant ->
            assertTrue(name, paint(form, length, variant).sprite().argb.all { it in palette })
        }
    }

    @Test
    fun theColoursComeFromThePaint() {
        // Besides the animal's own, only the eyes, the mouth and the teeth have colours: these.
        val fixed = setOf(Tone.white, Tone.black, Tone.wine, Tone.yellow)
        val own = drab.ramp + drab.fin + drab.pattern + drab.outline
        eachDrawing { name, form, length, variant ->
            val canvas = paint(form, length, variant, drab)
            val used = (0 until canvas.height).flatMap { y -> (0 until canvas.width).mapNotNull { x -> canvas.toneAt(x, y) } }.toSet()
            assertEquals(name, emptySet<Tone>(), used - own.toSet() - fixed)
        }
    }

    @Test
    fun shinyChangesTheColoursAndNotTheShape() = eachDrawing { name, form, length, variant ->
        val plain = paint(form, length, variant, drab)
        val shiny = paint(form, length, variant, Colours.GenericShiny.over(drab))
        assertArrayEquals(name, plain.sprite(SpriteLook(silhouette = Tone.wood)).argb, shiny.sprite(SpriteLook(silhouette = Tone.wood)).argb)
        assertFalse(name, plain.sprite().argb.contentEquals(shiny.sprite().argb))
    }

    @Test
    fun patternsAndSpotsShow() {
        for (form in OddForms.art.keys) for (variant in variants) {
            val plain = paint(form, 82, variant, drab).sprite().argb
            assertFalse("bars on $form $variant", plain.contentEquals(paint(form, 82, variant, drab, Pattern.bars).sprite().argb))
            assertFalse("spots on $form $variant", plain.contentEquals(paint(form, 82, variant, drab, spots = Spots(12, .03, 7)).sprite().argb))
        }
    }

    @Test
    fun theSecondSwimmingFrameMoves() {
        for (form in OddForms.art.keys) for (variant in variants) {
            val one = paint(form, 82, variant).sprite()
            val two = paint(form, 82, variant, shortTail = true).sprite()
            assertFalse("$form $variant", one.argb.contentEquals(two.argb))
        }
    }
}