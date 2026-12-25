package com.example.reel_reps.ui.pixel

import com.example.reel_reps.core.logging.NumberEntry

/** What a [Keypad] enters: its unit, and how far its two step keys go. */
enum class KeypadMode(val unit: String, val step: Double, val hasDecimals: Boolean = false) {
    Kg("kg", 2.5, hasDecimals = true),
    Reps("reps", 1.0),
    Seconds("sec", 5.0),

    // Measurements of the body.
    BodyKg("kg", 0.1, hasDecimals = true),
    Cm("cm", 0.5, hasDecimals = true),
    Percent("%", 0.1, hasDecimals = true),
    Lb("lb", 0.1, hasDecimals = true),
    Inch("in", 0.25, hasDecimals = true),
    NoUnit("", 1.0, hasDecimals = true);

    /** Null if [text] is not a value of this kind. */
    fun parse(text: String): Double? =
        if (hasDecimals) NumberEntry.parseKg(text) else NumberEntry.parseReps(text)?.toDouble()
}

/** The number being typed. While it is [untouched], the first digit replaces it. */
internal data class KeypadEntry(val text: String, val untouched: Boolean = true) {
    fun digit(digit: Char): KeypadEntry {
        val before = if (untouched || text == "0") "" else text
        val separator = before.indexOf(',').takeIf { it >= 0 } ?: before.indexOf('.')
        val full = if (separator < 0) before.length >= WHOLE_DIGITS else before.length - separator > DECIMALS
        return KeypadEntry(if (full) before else before + digit, untouched = false)
    }

    fun comma(): KeypadEntry {
        val before = if (untouched) "" else text
        if (',' in before || '.' in before) return this
        return KeypadEntry(before.ifEmpty { "0" } + ',', untouched = false)
    }

    fun backspace() = KeypadEntry(text.dropLast(1), untouched = false)

    /** Something unfinished such as "47," counts as what is there, and nothing at all as 0. */
    fun stepped(mode: KeypadMode, up: Boolean): KeypadEntry {
        val value = mode.parse(text.trimEnd(',', '.')) ?: 0.0
        val next = (if (up) value + mode.step else value - mode.step).coerceIn(0.0, MAX)
        return KeypadEntry(NumberEntry.formatKg(next))
    }

    private companion object {
        const val WHOLE_DIGITS = 3
        const val DECIMALS = 2
        const val MAX = 999.0
    }
}
