package com.example.reel_reps.core.sprite

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** UI spec 5.2: the check values taken from the mockup itself. They prove that its fish come out pixel for pixel. */
class FishRasterTest {
    /** Form, then size, filled pixels and hash at lengths 30, 50 and 80. */
    private val drawings = """
        seabass 37x15 294 3bfb694c 62x24 728 65dfbc9d 98x37 1726 565460d6
        seabream 39x20 428 a9ed024f 64x33 1089 b5376f6b 101x53 2634 7db91115
        mackerel 36x12 231 a8e0d54c 60x19 544 8de87f20 96x30 1282 b8492293
        garfish 34x8 135 db73bd04 57x12 322 17033e1e 90x18 672 3ade2985
        redmullet 38x16 308 2aa0e670 63x25 751 8c10f762 99x39 1782 5078832e
        mullet 38x13 288 dd477608 62x21 712 fa80a8b2 98x32 1681 5925d294
        flounder 38x22 494 f44d516c 62x35 1282 1f56cd52 98x55 3157 3ce5cf62
        horsemackerel 38x13 280 980ba4af 62x20 683 1653c354 98x33 1620 f2342d51
        blackbream 39x21 440 e36ffdc0 64x34 1122 968fb560 100x54 2748 3cb73693
        johndory 39x32 582 dc5a436c 63x52 1543 4a9c8342 100x82 3785 2f25d2ac
        conger 33x12 175 6c433953 54x18 409 3f6991b9 86x27 949 3af2e69c
        dentex 39x20 405 00c5f9d7 64x32 1027 691c22cd 101x52 2485 d5d88ec3
        tuna 35x18 308 145ae9cc 60x28 740 c5cdd99b 95x44 1740 a3ae1c77
        oarfish 33x14 191 caff9858 54x21 434 5d8c726a 86x32 1015 43f5347f
        gurnard 37x17 312 0bfde754 61x27 790 325fb851 96x41 1898 c5b9882c
        ballan 38x16 397 cff5f927 62x27 1030 d4ef4ddc 98x41 2504 81c1330a
        cuckoo 38x14 343 6e32156d 62x21 855 6b5c9691 97x33 2046 7acbfedd
        comber 38x16 354 31b51402 62x26 875 209f6232 97x39 2100 fa9fafe4
        ray 48x16 370 5671690d 87x24 896 a1d5ed06 141x38 2074 be0f1e8a
    """.table()

    /** Form, then the size in each of the [boxes]. */
    private val fitted = """
        seabass 22x9 40x16 52x21 82x32 80x30
        seabream 21x12 39x20 52x27 81x43 80x42
        mackerel 22x9 38x13 52x16 82x25 80x25
        garfish 22x6 39x8 52x11 82x16 80x16
        redmullet 21x9 40x15 52x22 82x32 79x31
        mullet 22x8 40x15 52x17 82x28 80x27
        flounder 22x14 37x21 52x30 82x46 80x45
        horsemackerel 21x9 40x14 52x18 82x27 80x27
        blackbream 22x13 40x21 52x28 82x44 79x43
        johndory 19x14 26x21 37x30 57x46 57x46
        conger 22x8 40x14 52x17 82x26 80x25
        dentex 22x12 40x21 52x28 81x42 80x41
        tuna 21x10 39x19 51x24 82x37 80x38
        oarfish 22x9 40x15 52x21 82x31 80x29
        gurnard 22x11 39x17 52x23 82x35 80x35
        ballan 22x10 40x18 52x22 82x35 80x34
        cuckoo 22x8 40x14 52x17 82x27 79x27
        comber 22x10 40x17 52x22 82x33 79x33
        ray 15x8 27x12 46x16 80x22 78x22
    """.table()

    private val boxes = listOf(22 to 14, 40 to 21, 52 to 31, 82 to 46, 80 to 46)

    private fun String.table() = trim().lines().map { it.trim().split(" ") }

    private fun Sprite.size() = "${width}x$height"

    /** FNV-1a, 32 bits, over red, green, blue and alpha of each pixel, row by row. */
    private fun Sprite.hash(): String {
        var hash = 0x811c9dc5.toInt()
        for (pixel in argb) for (shift in intArrayOf(16, 8, 0, 24)) hash = (hash xor (pixel ushr shift and 0xff)) * 0x01000193
        return hash.toUInt().toString(16).padStart(8, '0')
    }

    private fun Sprite.check() = "${size()} ${argb.count { it != 0 }} ${hash()}"

    private fun draw(form: SpriteForm, length: Int, look: SpriteLook = SpriteLook()) = Sprites.raster(SpriteSpec(form), length, look)

    private fun assertSame(expected: Sprite, actual: Sprite) {
        assertEquals(expected.size(), actual.size())
        assertArrayEquals(expected.argb, actual.argb)
    }

    @Test
    fun theFishAreTheMockups() {
        assertEquals(MockupForms.recipes.keys.map { it.name }, drawings.map { it[0] })
        val drawn = drawings.map { (form) ->
            "$form " + listOf(30, 50, 80).joinToString(" ") { draw(SpriteForm.valueOf(form), it).check() }
        }
        assertEquals(drawings.joinToString("\n") { it.joinToString(" ") }, drawn.joinToString("\n"))
    }

    @Test
    fun theyFillTheirBoxesAsInTheMockup() {
        val drawn = fitted.map { (form) ->
            "$form " + boxes.joinToString(" ") { (w, h) -> Sprites.fit(SpriteSpec(SpriteForm.valueOf(form)), w, h).size() }
        }
        assertEquals(fitted.joinToString("\n") { it.joinToString(" ") }, drawn.joinToString("\n"))
    }

    @Test
    fun theOtherLooksAreTheMockups() {
        assertEquals("60x19 544 ec9c43fc", draw(SpriteForm.mackerel, 50, SpriteLook(shiny = true)).check())
        assertEquals("60x28 740 db07823a", draw(SpriteForm.tuna, 50, SpriteLook(shiny = true)).check())
        assertEquals("54x18 409 07f21e75", draw(SpriteForm.conger, 50, SpriteLook(silhouette = Tone.wood)).check())
        assertEquals("67x14 405 48464545", draw(SpriteForm.garfish, 61, SpriteLook(shortTail = true)).check())
    }

    @Test
    fun theSeededChanceIsTheMockups() {
        assertEquals(
            listOf(0.7525831111706793, 0.15457419236190617, 0.19831150281243026, 0.45138718420639634),
            listOf(0, 1, 7, 100).map(FishRaster::rnd),
        )
    }

    @Test
    fun everyFormDrawsAtEveryLength() {
        for (form in SpriteForm.entries) for (length in listOf(0, 10, 11, 30, 60, 120)) {
            for (look in listOf(SpriteLook(), SpriteLook(shiny = true), SpriteLook(shortTail = true))) {
                assertTrue("$form at $length", draw(form, length, look).argb.count { it != 0 } > 10)
            }
        }
    }

    @Test
    fun aFormWithoutArtIsASeabass() {
        val done = MockupForms.recipes.keys + MoreFishForms.recipes.keys +
            SoftForms.art.keys + ShelledForms.art.keys + OddForms.art.keys + InventedForms.art.keys
        for (form in SpriteForm.entries - done) assertSame(draw(SpriteForm.seabass, 40), draw(form, 40))
    }

    @Test
    fun aSpeciesColoursAreLaidOverItsForms() {
        val red = Colours(b = listOf(Tone.wine, Tone.red, Tone.pink))
        val spec = SpriteSpec(SpriteForm.mackerel, c = red)
        val plain = Sprites.raster(spec, 50)
        assertTrue(plain.argb.contains(Tone.wine.argb))
        assertFalse(plain.argb.contains(Tone.leaf.argb))
        assertTrue("the form's fins stay", plain.argb.contains(Tone.green.argb))

        // The form's own shiny colours hold until the species brings some.
        val shiny = SpriteLook(shiny = true)
        assertSame(draw(SpriteForm.mackerel, 50, shiny), Sprites.raster(spec, 50, shiny))
        val own = Sprites.raster(spec.copy(shiny = Colours(b = listOf(Tone.navy, Tone.sea, Tone.aqua))), 50, shiny)
        assertTrue(own.argb.contains(Tone.sea.argb))
        assertTrue("the form's shiny fins stay", own.argb.contains(Tone.orange.argb))
    }

    @Test
    fun depthAndFinsAreScaled() {
        fun height(deep: Double, fins: Double) = Sprites.raster(SpriteSpec(SpriteForm.seabream, deep = deep, finScale = fins), 50).height
        assertTrue(height(1.4, 1.0) > height(1.0, 1.0))
        assertTrue(height(.6, 1.0) < height(1.0, 1.0))
        assertTrue(height(1.0, 1.6) > height(1.0, 1.0))
    }

    @Test
    fun aSpeciesPartsReplaceItsForms() {
        val plain = draw(SpriteForm.seabass, 60)
        val changed = SpriteSpec(
            SpriteForm.seabass, pat = Pattern.zebra, marks = emptyList(), fins = emptyList(),
            tail = Tail(TailKind.round, len = .3, h = .1), eye = Eye(c = Tone.aqua),
        )
        val sprite = Sprites.raster(changed, 60)
        assertTrue(sprite.width > plain.width)
        assertTrue(sprite.height < plain.height)
        assertTrue(sprite.argb.contains(Tone.aqua.argb))
    }

    @Test
    fun everyFormFitsTheBoxes() {
        for (form in SpriteForm.entries) for ((w, h) in boxes) {
            val sprite = Sprites.fit(SpriteSpec(form), w, h)
            assertTrue("$form is ${sprite.size()} in ${w}x$h", sprite.width <= w && sprite.height <= h)
        }
    }
}
