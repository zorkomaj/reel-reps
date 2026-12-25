package com.example.reel_reps.core.sprite

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MoreFishFormsTest {
    /** Form, then size and hash at lengths 30, 50 and 80. Look at the fish before changing a line here. */
    private val drawings = """
        carp 38x17 47efd99a 62x27 a4b19e38 99x42 e59db41b
        minnow 38x13 726046c2 64x21 c83d9a51 100x31 6c72c262
        trout 37x13 45b08487 61x22 4f894272 96x34 43ad2de1
        pike 37x12 c2510b3c 61x18 2ef0f97d 96x29 3e8973d8
        catfish 38x14 da2383cf 62x23 c4544252 97x35 00884f92
        sturgeon 39x11 faff470f 64x18 21c68151 101x27 09789465
        perch 38x18 d9623afa 62x29 a6b9e120 98x45 d548004a
        cichlid 39x18 9b620ca3 63x31 35d40fef 100x49 61f8a22e
        discfish 38x25 9433314b 63x41 a5211737 100x65 35354101
        gar 37x10 2dbdafef 60x15 e53c0178 95x24 947af6b1
        arapaima 36x12 ae8102b5 58x19 7be5253c 92x29 7f07fa84
        snakehead 37x11 cda40284 61x17 2cd0e0ca 96x27 5cbc32d3
        loach 37x10 16cd8992 60x16 7a144331 94x24 860df6de
        goby 38x13 c2df71dd 62x20 3d0bf0ed 97x33 b1d036f9
        blenny 37x13 36475abb 60x21 47ff7705 94x32 7d7ab096
        lionfish 39x24 3a914997 64x40 f9a871de 101x63 42e70961
        scorpionfish 38x18 d016766e 62x29 5996fcf2 98x45 0f8b8d16
        triggerfish 38x23 ece56fd9 62x37 fc82553b 97x58 02fe22b8
        boxfish 39x20 fefaedfc 63x33 4c15ff8e 100x51 533d3e17
        puffer 39x17 531de6ee 63x28 b4cc2179 100x43 9b75ebc5
        butterflyfish 37x24 f56a4c43 61x40 3a9dba56 96x63 5d3ca05b
        angelfish 39x24 3354311f 63x39 df6a9ba5 100x61 ac03f0b9
        parrotfish 38x16 60b053d8 62x27 f325e446 98x41 da431c54
        grouper 38x18 f8a40ab9 62x28 d340d02a 98x44 05161c32
        barracuda 36x11 d50fd108 60x17 1d3e2a01 96x26 a1ac0772
        billfish 35x15 2d7c64b3 58x24 27805933 94x39 fd1af472
        flyingfish 39x19 520e6f5f 63x30 721756d1 101x47 53385a7b
        shark 41x14 0bf59a91 67x24 0da0cf57 106x38 4e4ba572
        hammerhead 41x14 82c69386 67x25 2848c924 106x40 27738301
        lanternfish 38x14 1ae29818 62x22 59263d66 99x34 7773350f
        hatchetfish 38x21 a9c4166c 64x33 9a6b8566 100x51 83531179
        dragonfish 36x11 68fb609a 58x18 ec271f04 93x29 b2fb978e
        gulper 34x11 2daac907 56x17 e5206c9c 88x26 6808206b
        grenadier 32x16 ab9177b9 55x26 c2593361 88x42 a0306ed6
    """.trim().lines().map { it.trim() }

    /** The forms that `SpriteForm` lists as fish with new recipes. */
    private val forms = SpriteForm.entries.filter { it in SpriteForm.carp..SpriteForm.grenadier }

    /** FNV-1a, 32 bits, over red, green, blue and alpha of each pixel, as in [FishRasterTest]. */
    private fun Sprite.hash(): String {
        var hash = 0x811c9dc5.toInt()
        for (pixel in argb) for (shift in intArrayOf(16, 8, 0, 24)) hash = (hash xor (pixel ushr shift and 0xff)) * 0x01000193
        return hash.toUInt().toString(16).padStart(8, '0')
    }

    private fun draw(form: SpriteForm, length: Int, look: SpriteLook = SpriteLook()) = Sprites.raster(SpriteSpec(form), length, look)

    @Test
    fun everyNewFishHasARecipe() {
        assertEquals(34, forms.size)
        assertEquals(forms, MoreFishForms.recipes.keys.toList())
    }

    @Test
    fun theFishStayAsTheyWereDrawn() {
        val drawn = forms.map { form ->
            "$form " + listOf(30, 50, 80).joinToString(" ") { length ->
                draw(form, length).let { "${it.width}x${it.height} ${it.hash()}" }
            }
        }
        assertEquals(drawings.joinToString("\n"), drawn.joinToString("\n"))
    }

    /** Not even as silhouettes, which is how the journal shows a fish that is not caught yet. */
    @Test
    fun noTwoFishLookTheSame() {
        val all = MockupForms.recipes.keys + MoreFishForms.recipes.keys
        for (length in listOf(22, 40, 82)) for (look in listOf(SpriteLook(), SpriteLook(silhouette = Tone.wood))) {
            val same = all.groupBy { form -> draw(form, length, look).let { Triple(it.width, it.height, it.argb.toList()) } }
                .values.filter { it.size > 1 }
            assertTrue("$same at $length", same.isEmpty())
        }
    }

    @Test
    fun theCurvesRunFromSnoutToTail() {
        for ((form, recipe) in MoreFishForms.recipes) for (edge in listOf(recipe.top, recipe.bot)) {
            assertEquals("$form", .0, edge.first().first, .0)
            assertEquals("$form", 1.0, edge.last().first, .0)
            assertTrue("$form", edge.zipWithNext().all { (a, b) -> a.first < b.first })
        }
    }

    /** Fixed colours in a recipe would hide those of the species that share the form. */
    @Test
    fun finsTakeTheColoursOfTheSpecies() {
        for ((form, recipe) in MoreFishForms.recipes) {
            assertTrue("$form", recipe.fins.all { it.c == null } && recipe.tail.c == null && recipe.pec?.c == null)
        }
    }
}
