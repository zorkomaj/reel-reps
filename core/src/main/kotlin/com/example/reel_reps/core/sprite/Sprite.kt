package com.example.reel_reps.core.sprite

/** A finished drawing, one colour per art pixel, row by row. 0 is see-through. */
class Sprite(val width: Int, val height: Int, val argb: IntArray) {
    init {
        require(argb.size == width * height) { "${argb.size} pixels for $width × $height" }
    }
}

/**
 * How to draw an animal. [silhouette] paints all of it in one colour, with its outline in [edge].
 * [shortTail] is the second frame of swimming: the tail at 0.8 of its length.
 */
data class SpriteLook(
    val shiny: Boolean = false,
    val silhouette: Tone? = null,
    val edge: Tone? = silhouette,
    val shortTail: Boolean = false,
)
