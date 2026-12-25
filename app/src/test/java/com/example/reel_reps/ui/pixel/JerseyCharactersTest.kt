package com.example.reel_reps.ui.pixel

import java.io.File
import java.nio.ByteBuffer
import org.junit.Assert.assertEquals
import org.junit.Test

class JerseyCharactersTest {
    /** The characters a font file has a drawing for, from the format 4 part of its `cmap` table. */
    private fun charactersOf(file: String): Set<Char> {
        val font = ByteBuffer.wrap(File("src/main/res/font/$file").readBytes())
        fun u16(at: Int) = font.getShort(at).toInt() and 0xffff
        val record = (0 until u16(4)).map { 12 + 16 * it }.single { font.getInt(it) == 0x636d6170 }
        val cmap = font.getInt(record + 8)
        val table = (0 until u16(cmap + 2)).map { cmap + font.getInt(cmap + 4 + 8 * it + 4) }.first { u16(it) == 4 }
        val segments = u16(table + 6) / 2
        val ends = table + 14
        val starts = ends + 2 * segments + 2
        val deltas = starts + 2 * segments
        val offsets = deltas + 2 * segments
        return buildSet {
            for (s in 0 until segments) for (code in u16(starts + 2 * s)..u16(ends + 2 * s)) {
                val offset = u16(offsets + 2 * s)
                val glyph = when {
                    offset == 0 -> code
                    else -> u16(offsets + 2 * s + offset + 2 * (code - u16(starts + 2 * s))).takeIf { it != 0 }
                }?.let { (it + u16(deltas + 2 * s)) and 0xffff } ?: 0
                if (glyph != 0) add(code.toChar())
            }
        }
    }

    @Test
    fun theListIsWhatBothFontsCanDraw() {
        val both = charactersOf("jersey10_regular.ttf") intersect charactersOf("jersey15_regular.ttf")
        val visible = both.filter { it == ' ' || !it.isWhitespace() && !it.isISOControl() && it.category != CharCategory.FORMAT }
        val listed = (Char.MIN_VALUE..Char.MAX_VALUE).filter(::jerseyCanDraw)
        assertEquals(visible.sorted().map(::hex), listed.map(::hex))
    }

    private fun hex(char: Char) = char.code.toString(16)
}
