package com.example.reel_reps.core.game

/** SplitMix64. The same seed and serial always give the same numbers. */
class Dice private constructor(private var state: Long) {
    /** 0.0 until 1.0. */
    fun next(): Double {
        state += GAMMA
        return (mix(state) ushr 11) * UNIT
    }

    companion object {
        /** 2^64 divided by the golden ratio, odd. */
        private const val GAMMA = -0x61c8864680b583ebL
        private const val UNIT = 1.0 / (1L shl 53)

        /** Mixed first, so that neighbouring serials do not walk through each other's numbers. */
        fun forCast(gameSeed: Long, serial: Long): Dice = Dice(mix(mix(gameSeed) + serial))

        private fun mix(value: Long): Long {
            var z = value
            z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
            z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
            return z xor (z ushr 31)
        }
    }
}
