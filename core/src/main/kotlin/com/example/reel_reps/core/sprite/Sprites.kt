package com.example.reel_reps.core.sprite

/** Draws every animal of the roster. The same call always gives the same pixels. */
object Sprites {
    /** [length] is the body's length in art pixels, at least 10, without the tail for a fish. */
    fun raster(spec: SpriteSpec, length: Int, look: SpriteLook = SpriteLook()): Sprite =
        artist(spec).draw(maxOf(length, MIN_LENGTH), look)

    /** The largest drawing that fits the box: UI spec 5.2. */
    fun fit(spec: SpriteSpec, maxWidth: Int, maxHeight: Int, look: SpriteLook = SpriteLook()): Sprite {
        val artist = artist(spec)
        var length = artist.longest(maxWidth, maxHeight)
        var sprite = artist.draw(length, look)
        while ((sprite.width > maxWidth || sprite.height > maxHeight) && length > MIN_LENGTH) {
            // Half of what is too much, so that the largest size that fits is not jumped over.
            length -= maxOf(1, (maxOf((sprite.width - maxWidth).toDouble(), (sprite.height - maxHeight) * .8) / 2).toInt())
            sprite = artist.draw(length, look)
        }
        return sprite
    }

    private const val MIN_LENGTH = 10

    private interface Artist {
        /** A length to start from that is not too small for the box. */
        fun longest(maxWidth: Int, maxHeight: Int): Int
        fun draw(length: Int, look: SpriteLook): Sprite
    }

    /** A form without art yet is drawn as a seabass. */
    private fun artist(spec: SpriteSpec): Artist {
        val art = SoftForms.art[spec.form] ?: ShelledForms.art[spec.form] ?: OddForms.art[spec.form] ?: InventedForms.art[spec.form]
        if (art != null) return TemplateArtist(art, spec)
        val recipe = MockupForms.recipes[spec.form] ?: MoreFishForms.recipes[spec.form]
            ?: MockupForms.recipes.getValue(SpriteForm.seabass)
        return FishArtist(recipe.with(spec))
    }

    private class FishArtist(private val recipe: Recipe) : Artist {
        override fun longest(maxWidth: Int, maxHeight: Int) = (maxWidth / (1 + recipe.tail.len)).toInt()
        override fun draw(length: Int, look: SpriteLook) = FishRaster.raster(recipe, length, look)
    }

    private class TemplateArtist(private val art: TemplateArt, private val spec: SpriteSpec) : Artist {
        /** The longest side of a template may be its height. */
        override fun longest(maxWidth: Int, maxHeight: Int) = maxOf(maxWidth, maxHeight)

        override fun draw(length: Int, look: SpriteLook): Sprite {
            val own = spec.c ?: Colours()
            val colours = if (look.shiny) (spec.shiny ?: Colours.GenericShiny).over(own) else own
            val paint = TemplatePaint(colours, spec.pat ?: Pattern.none, spec.spots, spec.variant, spec.deep, look.shortTail)
            return art.paint(maxOf(length, MIN_LENGTH), paint).finish(colours.outline, look, colours.finOutline)
        }
    }

    /** The recipe of the form with everything the species has of its own. */
    private fun Recipe.with(spec: SpriteSpec) = copy(
        top = top.map { (t, h) -> t to h * spec.deep },
        bot = bot.map { (t, h) -> t to h * spec.deep },
        fins = (spec.fins ?: fins).map { fin -> fin.copy(h = fin.h.map { it * spec.finScale }) },
        finlets = spec.finlets ?: finlets,
        threads = spec.threads ?: threads,
        tail = spec.tail ?: tail,
        pec = spec.pec ?: pec,
        pat = spec.pat ?: pat,
        spots = spec.spots ?: spots,
        marks = spec.marks ?: marks,
        eye = spec.eye ?: eye,
        eyes = if (spec.eye == null) eyes else null,
        mouth = spec.mouth ?: mouth,
        c = spec.c?.over(c) ?: c,
        shiny = shiny?.let { spec.shiny?.over(it) ?: it } ?: spec.shiny,
    )
}
