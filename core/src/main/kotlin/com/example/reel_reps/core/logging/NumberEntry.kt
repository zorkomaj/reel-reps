package com.example.reel_reps.core.logging

import java.math.BigDecimal
import java.math.RoundingMode

/** Reads and writes the numbers typed for a set. */
object NumberEntry {
    private const val MAX_KG = 999.0

    // [0-9] because \d also takes other scripts' digits on Android.
    private val KG = Regex("[0-9]{1,3}(?:[.,][0-9]{1,2})?")
    private val WHOLE_NUMBER = Regex("[0-9]{1,3}")

    /** Kilograms from 0 to 999 with at most two decimals after a dot or a comma, otherwise null. */
    fun parseKg(text: String): Double? = text.trim()
        .takeIf(KG::matches)
        ?.replace(',', '.')
        ?.toDouble()
        ?.takeIf { it <= MAX_KG }

    /** A whole number from 0 to 999, otherwise null. Seconds are read with it too. */
    fun parseReps(text: String): Int? = text.trim().takeIf(WHOLE_NUMBER::matches)?.toInt()

    /** At most two decimals, always with a dot and without trailing zeros: "45", "47.5". */
    fun formatKg(kg: Double): String =
        BigDecimal.valueOf(kg).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
}
