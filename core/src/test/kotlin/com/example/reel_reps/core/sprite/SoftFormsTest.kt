package com.example.reel_reps.core.sprite

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SoftFormsTest {
    private val lengths = listOf(10, 22, 40, 82, 120)
    private val forms = listOf(
        SpriteForm.octopus, SpriteForm.squid, SpriteForm.cuttlefish, SpriteForm.nautilus, SpriteForm.vampiresquid,
        SpriteForm.jellyfish, SpriteForm.boxjelly, SpriteForm.combjelly, SpriteForm.siphonophore, SpriteForm.nudibranch,
    )

    private fun canvas(
        form: SpriteForm, variant: Int, length: Int,
        c: Colours = Colours(), deep: Double = 1.0, short: Boolean = false, pat: Pattern = Pattern.none, spots: Spots? = null,
    ) = SoftForms.art.getValue(form).paint(length, TemplatePaint(c, pat, spots, variant, deep, short))

    private fun SpriteCanvas.drawn() = finish(Tone.ink, SpriteLook())

    private fun eachDrawing(check: (String, SpriteForm, Int, Int) -> Unit) {
        for (form in forms) for (variant in 0..2) for (length in lengths) check("$form $variant at $length", form, variant, length)
    }

    private fun Sprite.sameAs(other: Sprite) = width == other.width && height == other.height && argb.contentEquals(other.argb)

    @Test
    fun everySoftFormHasArt() = assertEquals(forms.toSet(), SoftForms.art.keys)

    @Test
    fun theLongestSideIsTheLengthAskedFor() = eachDrawing { name, form, variant, length ->
        val canvas = canvas(form, variant, length)
        assertTrue("$name is ${canvas.width} × ${canvas.height}", maxOf(canvas.width, canvas.height) in length - 1..length)
    }

    @Test
    fun nothingIsCutOff() = eachDrawing { name, form, variant, length ->
        for (deep in listOf(.6, 1.0, 1.5)) for (short in listOf(false, true)) {
            assertEquals("$name, deep $deep, short $short", 0, canvas(form, variant, length, deep = deep, short = short).lost)
        }
    }

    @Test
    fun theVariantsDiffer() {
        for (form in forms) for (length in lengths) {
            val (a, b, c) = (0..2).map { canvas(form, it, length).drawn() }
            assertFalse("$form at $length", a.sameAs(b) || b.sameAs(c) || a.sameAs(c))
        }
    }

    @Test
    fun theSameCallGivesTheSamePixels() = eachDrawing { name, form, variant, length ->
        val spots = Spots(9, .03, 5)
        val first = canvas(form, variant, length, spots = spots).drawn()
        assertArrayEquals(name, first.argb, canvas(form, variant, length, spots = spots).drawn().argb)
    }

    @Test
    fun onlyThePaletteIsUsed() {
        val palette = Tone.entries.map { it.argb }.toSet() + 0
        eachDrawing { name, form, variant, length ->
            assertTrue(name, canvas(form, variant, length).drawn().argb.all { it in palette })
        }
    }

    @Test
    fun theColoursAreThoseOfTheSpecies() {
        val c = Colours(
            listOf(Tone.pine, Tone.green, Tone.leaf), listOf(Tone.yellow, Tone.amber), listOf(Tone.sea, Tone.navy),
            Tone.pink, Tone.deep, Tone.aqua,
        )
        // The eyes keep their own black and white.
        val allowed = (c.ramp + c.fin + listOf(c.pattern, c.outline, c.highlight, Tone.black, Tone.white)).toSet()
        eachDrawing { name, form, variant, length ->
            val canvas = canvas(form, variant, length, c)
            val used = (0 until canvas.width * canvas.height).mapNotNull { canvas.toneAt(it % canvas.width, it / canvas.width) }.toSet()
            assertEquals(name, emptySet<Tone>(), used - allowed)
        }
    }

    @Test
    fun aShinyDepthOrSwimmingFrameLooksDifferent() = eachDrawing { name, form, variant, length ->
        if (length < 22) return@eachDrawing
        val plain = canvas(form, variant, length).drawn()
        assertFalse("$name shiny", plain.sameAs(canvas(form, variant, length, Colours.GenericShiny).drawn()))
        assertFalse("$name deep", plain.sameAs(canvas(form, variant, length, deep = 1.4).drawn()))
        assertFalse("$name short", plain.sameAs(canvas(form, variant, length, short = true).drawn()))
    }
}
