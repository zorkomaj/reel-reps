package com.example.reel_reps.ui.pixel

/** The mockup's `rnd`, which all of its art uses: the same number from 0 to 1 for the same [n]. */
internal fun noise(n: Int): Double {
    var x = (n xor 61 xor (n ushr 16)) * 9
    x = x xor (x ushr 4)
    x *= 0x27d4eb2d
    x = x xor (x ushr 15)
    return x.toUInt().toDouble() / 4294967296.0
}
