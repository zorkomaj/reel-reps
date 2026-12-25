package com.example.reel_reps.core.sprite

import kotlinx.serialization.Serializable

/** The colours of UI spec 1.1 under the spec's names, the same as the app's `Pal`. The roster files use these names. */
@Suppress("EnumEntryName")
@Serializable
enum class Tone(val argb: Int) {
    ink(0xFF3E2731.toInt()),
    brown(0xFF733E39.toInt()),
    wood(0xFFB86F50.toInt()),
    clay(0xFFC28569.toInt()),
    tan(0xFFE4A672.toInt()),
    peach(0xFFE8B796.toInt()),
    sand(0xFFEAD4AA.toInt()),
    white(0xFFFFFFFF.toInt()),
    red(0xFFE43B44.toInt()),
    wine(0xFFA22633.toInt()),
    rust(0xFFBE4A2F.toInt()),
    copper(0xFFD77643.toInt()),
    orange(0xFFF77622.toInt()),
    amber(0xFFFEAE34.toInt()),
    yellow(0xFFFEE761.toInt()),
    leaf(0xFF63C74D.toInt()),
    green(0xFF3E8948.toInt()),
    pine(0xFF265C42.toInt()),
    deep(0xFF193C3E.toInt()),
    navy(0xFF124E89.toInt()),
    sea(0xFF0099DB.toInt()),
    aqua(0xFF2CE8F5.toInt()),
    mist(0xFFC0CBDC.toInt()),
    steel(0xFF8B9BB4.toInt()),
    slate(0xFF5A6988.toInt()),
    dusk(0xFF3A4466.toInt()),
    night(0xFF262B44.toInt()),
    black(0xFF181425.toInt()),
    plum(0xFF68386C.toInt()),
    violet(0xFFB55088.toInt()),
    pink(0xFFF6757A.toInt()),
}
