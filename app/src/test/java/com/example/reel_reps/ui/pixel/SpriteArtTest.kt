package com.example.reel_reps.ui.pixel

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.example.reel_reps.ui.today.IslandArt
import com.example.reel_reps.ui.workout.PierArt
import com.example.reel_reps.ui.workout.Tackle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The moment of the mockup's clock at which its reference pictures were taken. */
private const val REFERENCE_SECONDS = 4.3

/** Expected pixels were worked out by hand from the drawing code in the UI spec, section 5. */
class SpriteArtTest {
    private fun assertPixel(expected: Color?, map: PixelMap, x: Int, y: Int) =
        assertEquals("pixel $x, $y", hex(expected?.toArgb() ?: 0), hex(map[x, y]))

    private fun hex(argb: Int) = argb.toUInt().toString(16)

    /** The UI spec's check hash: FNV-1a over the RGBA bytes, row by row. */
    private fun hash(map: PixelMap): String {
        var hash = 0x811c9dc5.toInt()
        for (argb in map.argb) {
            for (byte in listOf(argb shr 16, argb shr 8, argb, argb shr 24)) {
                hash = (hash xor (byte and 0xff)) * 0x01000193
            }
        }
        return hash.toUInt().toString(16).padStart(8, '0')
    }

    private fun filled(map: PixelMap) = map.argb.count { it != 0 }

    @Test
    fun awningMatchesTheCheckHash() {
        val awning = AwningArt.awning(AwningStripe.Workout)
        assertEquals(206, awning.width)
        assertEquals(34, awning.height)
        assertEquals(6495, filled(awning))
        assertEquals("9df67826", hash(awning))
    }

    @Test
    fun awningStripesScallopsAndSeam() {
        val awning = AwningArt.awning(AwningStripe.Today)
        assertPixel(Pal.amber, awning, 0, 0)
        assertPixel(Pal.amber, awning, 14, 0)
        assertPixel(Pal.white, awning, 15, 0)
        assertPixel(Pal.amber, awning, 0, 19)
        assertPixel(Pal.orange, awning, 1, 19)
        assertPixel(Pal.mist, awning, 15, 20)
        for (x in 0 until awning.width) assertPixel(Pal.ink, awning, x, 21)
        assertPixel(Pal.orange, awning, 7, 29)
        assertPixel(Pal.ink, awning, 7, 31)
        assertPixel(Pal.brown, awning, 7, 32)
        assertPixel(Pal.ink, awning, 15, 27)
        assertPixel(Pal.brown, awning, 15, 28)
        assertPixel(null, awning, 15, 29)
    }

    @Test
    fun awningContinuesBeyondTheColumnWithoutMoving() {
        val plain = AwningArt.awning(AwningStripe.Records)
        val wide = AwningArt.awning(AwningStripe.Records, columnsLeft = 20, columnsRight = 5)
        assertEquals(231, wide.width)
        for (y in 0 until plain.height) for (x in 0 until plain.width) {
            assertEquals(plain[x, y], wide[x + 20, y])
        }
        assertPixel(Pal.orange, wide, 19, 0)
        assertPixel(Pal.white, wide, 18, 0)
        assertPixel(Pal.white, wide, 3, 0)
        assertPixel(Pal.orange, wide, 2, 0)
    }

    @Test
    fun lifeRingMatchesTheCheckHash() {
        val ring = LifeRingArt.ring
        assertEquals(41, ring.width)
        assertEquals(42, ring.height)
        assertEquals(1346, filled(ring))
        assertEquals("bc0fa8b0", hash(ring))
    }

    @Test
    fun lifeRingCentreAndRim() {
        val ring = LifeRingArt.ring
        assertPixel(Pal.mist, ring, 20, 20)
        assertPixel(Pal.steel, ring, 20, 21)
        assertPixel(Pal.amber, ring, 20, 12)
        assertPixel(Pal.yellow, ring, 20, 27)
        assertPixel(null, ring, 16, 0)
        assertPixel(Pal.ink, ring, 17, 0)
        assertPixel(Pal.ink, ring, 20, 41)
        assertPixel(Pal.amber, ring, 20, 4)
        assertPixel(Pal.orange, ring, 5, 20)
        assertPixel(Pal.rust, ring, 20, 35)
        assertPixel(Pal.mist, ring, 31, 31)
    }

    @Test
    fun iconGetsAnInkOutline() {
        val hut = PixelIcons.icon(Icon.hut)
        assertEquals(16, hut.width)
        assertEquals(13, hut.height)
        assertPixel(null, hut, 0, 0)
        assertPixel(Pal.ink, hut, 2, 1)
        assertPixel(Pal.red, hut, 3, 1)
        assertPixel(Pal.white, hut, 5, 1)
        assertPixel(Pal.brown, hut, 4, 7)
    }

    @Test
    fun iconOptions() {
        val flat = PixelIcons.icon(Icon.back, flat = true)
        assertEquals(11, flat.width)
        assertEquals(7, flat.height)
        assertPixel(Pal.white, flat, 3, 0)
        assertPixel(null, flat, 2, 0)
        assertPixel(Pal.ink, PixelIcons.icon(Icon.back, flat = true, mono = Pal.ink), 3, 0)
        val lined = PixelIcons.icon(Icon.back, mono = Pal.wood, line = Pal.clay)
        assertPixel(Pal.wood, lined, 4, 1)
        assertPixel(Pal.clay, lined, 4, 0)
    }

    @Test
    fun everyIconHasTheSizeInTheSpec() {
        val sizes = mapOf(
            Icon.hut to (14 to 11), Icon.book to (13 to 11), Icon.bowl to (14 to 11), Icon.cup to (12 to 11),
            Icon.fishS to (8 to 5), Icon.starS to (8 to 6), Icon.cupS to (8 to 6),
            Icon.push to (12 to 9), Icon.pull to (12 to 9), Icon.legs to (12 to 9), Icon.blank to (10 to 9),
            Icon.lure to (13 to 10), Icon.boot to (11 to 8), Icon.bucket to (12 to 9), Icon.bell to (10 to 4),
            Icon.pin to (8 to 8), Icon.tick to (12 to 9), Icon.back to (11 to 7),
            Icon.lock to (8 to 8), Icon.clock to (9 to 9), Icon.gear to (11 to 11),
            // Drawn for the app, not in the spec.
            Icon.up to (9 to 7), Icon.down to (9 to 7), Icon.cross to (7 to 7), Icon.glass to (9 to 9),
            Icon.tape to (12 to 8), Icon.crateIn to (10 to 10), Icon.crateOut to (10 to 10),
        )
        assertEquals(Icon.entries.toSet(), sizes.keys)
        for ((icon, size) in sizes) {
            val map = PixelIcons.icon(icon)
            assertEquals(icon.name, size, map.width - 2 to map.height - 2)
        }
    }

    @Test
    fun iconsAreDrawnOnce() {
        assertTrue(PixelIcons.icon(Icon.cup) === PixelIcons.icon(Icon.cup))
    }

    @Test
    fun sandTileHasItsSpecks() {
        val sand = TileArt.sand
        assertEquals(64, sand.width)
        assertEquals(64, sand.height)
        assertEquals(11, sand.argb.count { it == Pal.tan.toArgb() })
        assertEquals(4, sand.argb.count { it == Pal.white.toArgb() })
        assertPixel(Pal.tan, sand, 7, 9)
        assertPixel(Pal.tan, sand, 32, 4)
        assertPixel(Pal.sand, sand, 33, 4)
        assertPixel(Pal.white, sand, 20, 14)
    }

    @Test
    fun overlayTileHasTwoHoles() {
        val overlay = TileArt.overlay
        assertEquals(4, overlay.width)
        assertEquals(4, overlay.height)
        for (y in 0..3) for (x in 0..3) {
            val hole = (x == 0 && y == 1) || (x == 2 && y == 3)
            assertPixel(if (hole) null else Pal.ink, overlay, x, y)
        }
    }

    /**
     * The hash is of a separate port of the mockup's code, which matched the reference picture in
     * every pixel that the awning and the clock leave open.
     */
    @Test
    fun pierSceneMatchesTheReferencePicture() {
        val scene = PierArt.scene(REFERENCE_SECONDS, Tackle.Hanging)
        assertEquals(206, scene.width)
        assertEquals(84, scene.height)
        assertEquals("2c5b4528", hash(scene))
    }

    /**
     * The hashes equal the output of the mockup's own `scene()`. Only [Tackle.Settled] has no source
     * in the mockup, which shows a bite there: it is the resting scene with the float lying still.
     */
    @Test
    fun pierSceneDuringARestMatchesTheMockup() {
        val expected = listOf(
            Triple(1.3, Tackle.Hanging, "d3a33536"),
            Triple(4.3, Tackle.Flying(.25), "dbf0bf6c"),
            Triple(4.3, Tackle.Flying(.5), "cb3fcffb"),
            Triple(4.3, Tackle.Bobbing, "5e801f36"),
            Triple(4.6, Tackle.Bobbing, "205a1a8e"),
            Triple(4.3, Tackle.Settled, "23f19507"),
            Triple(1.3, Tackle.Biting, "c9f199fb"),
        )
        for ((seconds, tackle, hash) in expected) {
            assertEquals("$tackle at $seconds", hash, hash(PierArt.scene(seconds, tackle)))
        }
    }

    /** The other of the two positions, 2 pixels higher and with the rod's tip 1 further to the left. */
    @Test
    fun aBiteJumps() {
        val low = PierArt.scene(1.3, Tackle.Biting)
        val high = PierArt.scene(1.0, Tackle.Biting)
        assertPixel(Pal.white, low, 84, 38)
        assertPixel(Pal.red, low, 84, 39)
        assertPixel(Pal.white, high, 84, 36)
        assertPixel(Pal.red, high, 84, 37)
        assertPixel(Pal.white, low, 113, 30)
        assertPixel(Pal.white, high, 112, 30)
    }

    @Test
    fun pierSceneContinuesBeyondTheColumnWithoutMoving() {
        val plain = PierArt.scene(REFERENCE_SECONDS, Tackle.Hanging)
        val wide = PierArt.scene(REFERENCE_SECONDS, Tackle.Hanging, columnsLeft = 5, columnsRight = 5)
        assertEquals(216, wide.width)
        for (y in 0 until plain.height) for (x in 0 until plain.width) assertEquals(plain[x, y], wide[x + 5, y])
        assertEquals("nothing is left open", wide.width * wide.height, filled(wide))
        assertPixel(Pal.tan, wide, 215, 53)
    }

    /** The hash is of the canvas that the mockup itself draws in a browser. */
    @Test
    fun islandMatchesTheMockupsOwnDrawing() {
        val island = IslandArt.map
        assertEquals(198, island.width)
        assertEquals(196, island.height)
        assertEquals("9e461291", hash(island))
    }

    @Test
    fun enlargedKeepsEveryPixelSquare() {
        val big = PixelMap(2, 1, intArrayOf(1, 2)).enlarged(3)
        assertEquals(6, big.width)
        assertEquals(3, big.height)
        assertEquals(List(3) { listOf(1, 1, 1, 2, 2, 2) }.flatten(), big.argb.toList())
    }
}
