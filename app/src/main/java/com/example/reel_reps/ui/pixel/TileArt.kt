package com.example.reel_reps.ui.pixel

/** The two repeating grounds. One cell is one art pixel. */
object TileArt {
    /** Cell x, y and width, from UI spec 3.0. */
    private val TAN_SPECKS = listOf(
        Triple(7, 9, 1), Triple(31, 4, 2), Triple(50, 17, 1), Triple(18, 28, 1),
        Triple(41, 36, 2), Triple(6, 47, 2), Triple(27, 55, 1), Triple(58, 50, 1),
    )
    private val WHITE_SPECKS = listOf(Triple(20, 14, 1), Triple(60, 30, 1), Triple(34, 45, 1), Triple(12, 60, 1))

    val sand: PixelMap by lazy {
        val painter = PixelPainter(64, 64)
        painter.rect(Pal.sand, 0, 0, 64, 64)
        for ((x, y, w) in TAN_SPECKS) painter.rect(Pal.tan, x, y, w)
        for ((x, y, w) in WHITE_SPECKS) painter.rect(Pal.white, x, y, w)
        painter.finish()
    }

    /** UI spec 3.4: ink with 1 cell in 8 left open to the screen behind. */
    val overlay: PixelMap by lazy {
        PixelMap(4, 4, PixelPainter(4, 4).apply { rect(Pal.ink, 0, 0, 4, 4) }.finish().argb.also {
            it[1 * 4 + 0] = 0
            it[3 * 4 + 2] = 0
        })
    }
}
