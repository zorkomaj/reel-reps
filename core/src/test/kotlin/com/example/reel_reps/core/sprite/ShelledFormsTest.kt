package com.example.reel_reps.core.sprite

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShelledFormsTest {
    private val forms = listOf(
        SpriteForm.crab, SpriteForm.hermitcrab, SpriteForm.lobster, SpriteForm.crayfish, SpriteForm.shrimp, SpriteForm.isopod,
        SpriteForm.horseshoecrab, SpriteForm.seaspider, SpriteForm.starfish, SpriteForm.brittlestar, SpriteForm.urchin,
        SpriteForm.seacucumber, SpriteForm.clam, SpriteForm.snail,
    )
    private val lengths = listOf(10, 22, 40, 82, 120)
    private val green = Colours(
        b = listOf(Tone.deep, Tone.pine, Tone.green), e = listOf(Tone.leaf, Tone.yellow), f = listOf(Tone.sea, Tone.navy),
        x = Tone.plum, o = Tone.night,
    )

    private fun paint(
        form: SpriteForm, length: Int, variant: Int = 0, c: Colours = green, pat: Pattern = Pattern.none, spots: Spots? = null,
        deep: Double = 1.0, shortTail: Boolean = false,
    ) = ShelledForms.art.getValue(form).paint(length, TemplatePaint(c, pat, spots, variant, deep, shortTail))

    private fun SpriteCanvas.pixels() =
        listOf(width, height) to List(width * height) { toneAt(it % width, it / width) to partAt(it % width, it / width) }

    private fun everyDrawing(check: (String, Int, SpriteCanvas) -> Unit) {
        for (form in forms) for (variant in 0..2) for (length in lengths) {
            check("$form $variant at $length", length, paint(form, length, variant))
        }
    }

    @Test
    fun everyShelledFormHasArt() = assertEquals(forms.toSet(), ShelledForms.art.keys)

    @Test
    fun theLongestSideIsTheLength() = everyDrawing { name, length, canvas ->
        assertTrue("$name is ${canvas.width} × ${canvas.height}", maxOf(canvas.width, canvas.height) in length * 97 / 100 - 1..length)
    }

    @Test
    fun nothingIsCutOffAndNoRoomIsWasted() = everyDrawing { name, _, canvas ->
        assertEquals(name, 0, canvas.lost)
        assertTrue(name, (0 until canvas.width).any { canvas.toneAt(it, 0) != null })
        assertTrue(name, (0 until canvas.width).any { canvas.toneAt(it, canvas.height - 1) != null })
        assertTrue(name, (0 until canvas.height).any { canvas.toneAt(0, it) != null })
        assertTrue(name, (0 until canvas.height).any { canvas.toneAt(canvas.width - 1, it) != null })
    }

    @Test
    fun aDeepAnimalIsNotCutOffEither() {
        // An animal cut off by the sheet would have a long straight edge: its proportions would be off.
        for (form in forms) for (variant in 0..2) for (deep in listOf(.6, 1.5)) {
            val small = paint(form, 60, variant, deep = deep)
            val large = paint(form, 120, variant, deep = deep)
            val name = "$form $variant, depth $deep"
            assertEquals(name, small.height / small.width.toDouble(), large.height / large.width.toDouble(), .08)
        }
    }

    @Test
    fun theVariantsDiffer() {
        for (form in forms) for (length in lengths) {
            val drawn = (0..2).map { paint(form, length, it).pixels() }
            assertEquals("$form at $length", 3, drawn.toSet().size)
        }
    }

    @Test
    fun theSameCallGivesTheSamePixels() = everyDrawing { name, length, canvas ->
        val (form, variant) = name.split(' ')
        // Another size in between must leave no trace.
        paint(SpriteForm.valueOf(form), 33, variant.toInt())
        assertEquals(name, canvas.pixels(), paint(SpriteForm.valueOf(form), length, variant.toInt()).pixels())
    }

    @Test
    fun theFinishedSpriteHasOnlyTones() {
        val tones = Tone.entries.map { it.argb }.toSet() + 0
        everyDrawing { name, _, canvas -> assertTrue(name, canvas.finish(Tone.night, SpriteLook()).argb.all { it in tones }) }
    }

    @Test
    fun theColoursAreTheSpeciesOwn() {
        // Besides them only the bead of an eye, the highlight and the scallop's blue eyes.
        val allowed = green.run { b!! + e!! + f!! + x!! + o!! } + Tone.white + Tone.black
        everyDrawing { name, _, canvas ->
            val used = canvas.pixels().second.mapNotNull { it.first }.toSet()
            assertTrue("$name uses ${used - allowed.toSet()}", allowed.containsAll(used))
        }
        for (form in forms) {
            assertNotEquals("$form", paint(form, 40).pixels(), paint(form, 40, c = Colours.GenericShiny.over(green)).pixels())
        }
    }

    @Test
    fun aPatternSpotsAndDepthChangeTheDrawing() {
        for (form in forms) {
            // The arms of a brittle star are ringed as they are; its pattern colours the rings.
            val plain = paint(form, 60).pixels()
            assertNotEquals("$form", plain, paint(form, 60, pat = Pattern.bars).pixels())
            assertNotEquals("$form", plain, paint(form, 60, spots = Spots(14, .04, 5)).pixels())
            assertNotEquals("$form", plain, paint(form, 60, deep = 1.4).pixels())
        }
    }

    @Test
    fun theSecondFrameMovesAndKeepsTheSize() {
        for (form in forms) for (variant in 0..2) {
            val still = paint(form, 60, variant)
            val moved = paint(form, 60, variant, shortTail = true)
            assertFalse("$form $variant", still.pixels() == moved.pixels())
            assertEquals("$form $variant", still.width.toDouble(), moved.width.toDouble(), 4.0)
            assertEquals("$form $variant", still.height.toDouble(), moved.height.toDouble(), 4.0)
        }
    }

    @Test
    fun aSpeciesWithoutColoursGetsTheForms() {
        for (form in forms) assertTrue("$form", paint(form, 40, c = Colours()).pixels().second.any { it.first != null })
    }
}
