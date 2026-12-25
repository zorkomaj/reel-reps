package com.example.reel_reps.core.sprite

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InventedFormsTest {
    private val lengths = listOf(10, 22, 40, 82, 120)
    private val forms = SpriteForm.entries.filter { it >= SpriteForm.rainbownautilus }

    private fun canvas(form: SpriteForm, length: Int, variant: Int, deep: Double = 1.0, shortTail: Boolean = false, c: Colours = Colours()) =
        InventedForms.art.getValue(form).paint(length, TemplatePaint(c, Pattern.none, null, variant, deep, shortTail))

    private fun sprite(form: SpriteForm, length: Int, variant: Int, look: SpriteLook = SpriteLook()) =
        canvas(form, length, variant, shortTail = look.shortTail).finish(Tone.dusk, look)

    /** Width and height of what is drawn, without the outline. */
    private fun SpriteCanvas.extent(): Pair<Int, Int> {
        val filled = (0 until width * height).filter { partAt(it % width, it / width) != null }
        val x = filled.map { it % width }
        val y = filled.map { it / width }
        return x.max() - x.min() + 1 to y.max() - y.min() + 1
    }

    private fun everyDrawing(check: (String, SpriteForm, Int, Int) -> Unit) {
        for (form in forms) for (variant in 0..2) for (length in lengths) check("$form $variant at $length", form, variant, length)
    }

    @Test
    fun everyInventedFormHasArt() {
        assertEquals(10, forms.size)
        assertEquals(forms.toSet(), InventedForms.art.keys)
    }

    @Test
    fun theLongestSideIsTheLengthAskedFor() = everyDrawing { name, form, variant, length ->
        for (deep in listOf(.6, 1.0, 1.5)) {
            val (w, h) = canvas(form, length, variant, deep).extent()
            assertTrue("$name, $deep deep: $w × $h", maxOf(w, h) in length - 2..length)
        }
    }

    @Test
    fun nothingIsCutOff() = everyDrawing { name, form, variant, length ->
        for (deep in listOf(.6, 1.0, 1.5)) for (shortTail in listOf(false, true)) {
            assertEquals("$name, $deep deep", 0, canvas(form, length, variant, deep, shortTail).lost)
        }
    }

    @Test
    fun theSameCallGivesTheSamePixels() = everyDrawing { name, form, variant, length ->
        val first = sprite(form, length, variant)
        val second = sprite(form, length, variant)
        assertEquals(name, first.width, second.width)
        assertArrayEquals(name, first.argb, second.argb)
    }

    @Test
    fun onlyColoursOfThePalette() {
        val palette = Tone.entries.map { it.argb }.toSet() + 0
        everyDrawing { name, form, variant, length -> assertTrue(name, sprite(form, length, variant).argb.all { it in palette }) }
    }

    @Test
    fun everyVariantHasItsOwnShape() {
        for (form in forms) for (length in lengths.filter { it >= 22 }) {
            val shapes = (0..2).map { sprite(form, length, it, SpriteLook(silhouette = Tone.wood)) }.map { it.width to it.argb.toList() }
            assertEquals("$form at $length", 3, shapes.toSet().size)
        }
    }

    @Test
    fun theColoursComeFromThePaint() = everyDrawing { name, form, variant, length ->
        val plain = canvas(form, length, variant).finish(Tone.dusk, SpriteLook())
        val shiny = canvas(form, length, variant, c = Colours.GenericShiny).finish(Tone.dusk, SpriteLook())
        assertEquals(name, plain.width, shiny.width)
        assertFalse(name, plain.argb.contentEquals(shiny.argb))
    }

    @Test
    fun aShortTailMovesTheAnimalWithoutMakingItLarger() {
        for (form in forms) for (variant in 0..2) for (length in listOf(40, 82)) {
            val long = sprite(form, length, variant)
            val short = sprite(form, length, variant, SpriteLook(shortTail = true))
            val name = "$form $variant at $length"
            assertFalse(name, long.width == short.width && long.argb.contentEquals(short.argb))
            assertTrue("$name: ${short.width} × ${short.height}", short.width <= long.width + 1 && short.height <= long.height + 1)
        }
    }
}
