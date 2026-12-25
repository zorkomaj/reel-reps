package com.example.reel_reps.ui.pixel

/**
 * The characters both Jersey fonts have a drawing for, as pairs of first and last. Android would draw
 * any other in a font of its own. A test compares this with the font files.
 */
private const val RANGES =
    "\u0020\u007E\u00A1\u00A3\u00A5\u00A5\u00A7\u00AB\u00AE\u00B0\u00B4\u00B4\u00B6\u00B8\u00BA\u00BB" +
        "\u00BF\u0107\u010A\u0113\u0116\u011B\u011E\u0123\u0126\u0127\u012A\u012B\u012E\u0133\u0136\u0137" +
        "\u0139\u013E\u0141\u0148\u014A\u014D\u0150\u015B\u015E\u0161\u0164\u0165\u016A\u017E\u0218\u021B" +
        "\u0237\u0237\u02C6\u02C7\u02D8\u02DD\u0300\u0304\u0306\u0308\u030A\u030C\u0312\u0312\u0326\u0328" +
        "\u1E80\u1E85\u1E9E\u1E9E\u1EF2\u1EF3\u2013\u2014\u2018\u201A\u201C\u201E\u2022\u2022\u2026\u2026" +
        "\u2039\u203A\u20AC\u20AC\u2122\u2122\u2212\u2212\u2698\u2698"

internal fun jerseyCanDraw(char: Char): Boolean =
    (RANGES.indices step 2).any { char in RANGES[it]..RANGES[it + 1] }

/**
 * [text] as the fonts can draw it: "?" for each character they lack, so that nothing is hidden and
 * nothing is drawn in another font. Only what is shown changes, never what is stored.
 */
internal fun jerseyText(text: String): String {
    if (text.all { it == '\n' || jerseyCanDraw(it) }) return text
    return buildString {
        var i = 0
        while (i < text.length) {
            val code = text.codePointAt(i)
            i += Character.charCount(code)
            when {
                code == '\n'.code || code <= 0xFFFF && jerseyCanDraw(code.toChar()) -> append(code.toChar())
                Character.isWhitespace(code) || Character.isSpaceChar(code) -> append(' ')
                !isPartOfTheOneBefore(code) -> append('?')
            }
        }
    }
}

/** Joiners, accents of their own, and the skin tones of emoji. */
private fun isPartOfTheOneBefore(code: Int): Boolean = when (Character.getType(code).toByte()) {
    Character.FORMAT, Character.NON_SPACING_MARK, Character.ENCLOSING_MARK, Character.CONTROL -> true
    Character.MODIFIER_SYMBOL -> code > 0xFFFF
    else -> false
}
