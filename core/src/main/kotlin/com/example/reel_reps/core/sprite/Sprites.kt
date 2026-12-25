package com.example.reel_reps.core.sprite

/** Draws every animal of the roster. The same call always gives the same pixels. */
object Sprites {
    /** [length] is the body's length in art pixels, at least 10, without the tail for a fish. */
    fun raster(spec: SpriteSpec, length: Int, look: SpriteLook = SpriteLook()): Sprite {
        val base = spec.c ?: Colours()
        val colours = if (look.shiny) (spec.shiny ?: Colours.GenericShiny).over(base) else base
        val height = maxOf(3, (length * .4 * spec.deep).toInt())
        val canvas = SpriteCanvas(length, height)
        for (y in 0 until height) for (x in 0 until length) {
            val dx = (x + .5) / length * 2 - 1
            val dy = (y + .5) / height * 2 - 1
            if (dx * dx + dy * dy <= 1) canvas.put(x, y, colours.ramp[y * 5 / height])
        }
        return canvas.finish(colours.outline, look)
    }

    /** The largest drawing that fits the box: UI spec 5.2. */
    fun fit(spec: SpriteSpec, maxWidth: Int, maxHeight: Int, look: SpriteLook = SpriteLook()): Sprite {
        var length = maxOf(maxWidth - 2, 10)
        var sprite = raster(spec, length, look)
        while ((sprite.width > maxWidth || sprite.height > maxHeight) && length > 10) sprite = raster(spec, --length, look)
        return sprite
    }
}
