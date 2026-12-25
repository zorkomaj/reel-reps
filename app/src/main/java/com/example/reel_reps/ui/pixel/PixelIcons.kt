package com.example.reel_reps.ui.pixel

import androidx.compose.ui.graphics.Color
import java.util.concurrent.ConcurrentHashMap

/**
 * The icon grids of UI spec 5.5, under the spec's names, and the app's own [up] to [crateOut]. One
 * character is one art pixel.
 */
enum class Icon(grid: String) {
    hut(
        """
        ..rrwwrrwwrr..
        .rrrwwrrwwrrr.
        rrrwwwrrwwwrrr
        rrrwwwrrwwwrrr
        .r..ww..ww..r.
        ..tttttttttt..
        ..tNNNNttttt..
        ..tNNNNtcctt..
        ..tNNNNtcctt..
        ..tNNNNttttt..
        ..TNNNNTTTTT..
        """,
    ),
    book(
        """
        .GGGGGGGGGGG.
        GgGggggggggGw
        GgGgggggggggG
        GgGggwwwwgbgG
        GgGgwwwwwwwgG
        GgGgwkwwwwwgG
        GgGggwwwwgbgG
        GgGgggggggggG
        GgGggggggyggG
        GGGwwwwwwywwG
        .GGGGGGGGyGG.
        """,
    ),
    bowl(
        """
        ..ssssssssss..
        ...swwwwwws...
        .sbbwbbbbbbbs.
        sbbbbbbbbbbbbs
        sbbooobbobbbbs
        sbowoooobbbgbs
        sbbooobbobgbbs
        sbbbbbbbbbgbbs
        .sttttttttttss
        ..sTttttttTs..
        ...ssssssss...
        """,
    ),
    cup(
        """
        ..yyyyyyyy..
        aayywyyyaaaa
        a.yywyyyaa.a
        a.yywyyyaa.a
        aayyyyyyaaaa
        ..yyyyyyaa..
        ...yyyaaa...
        ....yya.....
        ....yaaa....
        ...NNNNNN...
        ...nnnnnn...
        """,
    ),
    cupS(
        """
        yywyyyaa
        a.ywya.a
        aaywyaaa
        ..yyaa..
        ...ya...
        ..NNNN..
        """,
    ),
    starS(
        """
        ...yy...
        ...ww...
        .yywwyy.
        .yywwyy.
        ...ww...
        ..y..y..
        """,
    ),
    fishS(
        """
        o..ooo..
        oooowooo
        oooooowo
        oooooooo
        o..ooo..
        """,
    ),
    boot(
        """
        .nnnnn.....
        .nTnnn.....
        .nTnnn.....
        .nTnnnn....
        .nnnnnnnn..
        .nnnnnnnnnn
        .NNNNNNNNNN
        .www...wwww
        """,
    ),
    lure(
        """
        ....ooooo...
        ..ooooyyyoo.o
        .wwoyyyyyyooo
        wwkwyyyyyyyo.
        wwwwyyyyyyooo
        .wwwwwyyyoo.o
        ...wwwww.....
        .....S.......
        ...S.S.......
        ...SSS.......
        """,
    ),
    push(
        """
        SS........SS
        SSssssssssSS
        SSssssssssSS
        SS........SS
        .....oo.....
        ....oooo....
        ...oooooo...
        .....oo.....
        .....oo.....
        """,
    ),
    pull(
        """
        SS........SS
        SSssssssssSS
        SSssssssssSS
        SS........SS
        .....bb.....
        .....bb.....
        ...bbbbbb...
        ....bbbb....
        .....bb.....
        """,
    ),
    legs(
        """
        ..gggggggg..
        ..ggggGGgg..
        ..gggGGggg..
        ..ggg..ggg..
        ..ggg..ggg..
        ..PPP..PPP..
        ..PPP..PPP..
        .wwwP.wwwP..
        .rrrr.rrrr..
        """,
    ),
    blank(
        """
        wwwwwwwww.
        wwwwwwwwww
        wwwwGGwwww
        wwwwGGwwww
        wwGGGGGGww
        wwGGGGGGww
        wwwwGGwwww
        wwwwGGwwww
        wwwwwwwwww
        """,
    ),
    bucket(
        """
        .ssssssssss.
        sbbbcbbbbbbs
        SssssssssssS
        .SssssssssZ.
        .SwsssssssZ.
        .SwsssssssZ.
        ..SwssssssZ.
        ..SssssssZ..
        ..SSSSSSZZ..
        """,
    ),
    pin(
        """
        ..rrrr..
        .rrwwrr.
        .rwwwwr.
        .rrwwrr.
        .rrrrrr.
        ..rrrr..
        ...rr...
        ...RR...
        """,
    ),
    lock(
        """
        ..SSSS..
        .SS..SS.
        .S....S.
        aaaaaaaa
        aayyyyaa
        aayNNyaa
        aayNNyaa
        aaaaaaaa
        """,
    ),
    bell(
        """
        SS......SS
        SSSssssSSS
        SSSssssSSS
        SS......SS
        """,
    ),
    tick(
        """
        ..........ww
        .........www
        ........wwww
        ww.....wwww.
        www...wwww..
        wwww.wwww...
        .wwwwwww....
        ..wwwww.....
        ...www......
        """,
    ),
    back(
        """
        ...ww......
        ..www......
        .wwwwwwwwww
        wwwwwwwwwww
        .wwwwwwwwww
        ..www......
        ...ww......
        """,
    ),
    up(
        """
        ....w....
        ...www...
        ..wwwww..
        .wwwwwww.
        wwwwwwwww
        ...www...
        ...www...
        """,
    ),
    down(
        """
        ...www...
        ...www...
        wwwwwwwww
        .wwwwwww.
        ..wwwww..
        ...www...
        ....w....
        """,
    ),
    cross(
        """
        ww...ww
        www.www
        .wwwww.
        ..www..
        .wwwww.
        www.www
        ww...ww
        """,
    ),
    glass(
        """
        ..wwww...
        .ww..ww..
        ww....ww.
        w......w.
        ww....ww.
        .ww..ww..
        ..wwwwww.
        ......www
        .......ww
        """,
    ),
    tape(
        """
        .yyyyyy.....
        yyaaaayy....
        yaNNNNay....
        yaNwwNay....
        yaNwwNay....
        yaNNNNay....
        yyaaaayyyyyy
        .yyyyyyyNyNy
        """,
    ),
    crateIn(
        """
        ....bb....
        ....bb....
        ..bbbbbb..
        ...bbbb...
        nT..bb..Tn
        nTT....TTn
        nTTTTTTTTn
        nNNNNNNNNn
        nTTTTTTTTn
        nnnnnnnnnn
        """,
    ),
    crateOut(
        """
        ....oo....
        ...oooo...
        ..oooooo..
        ....oo....
        nT..oo..Tn
        nTT.oo.TTn
        nTTTTTTTTn
        nNNNNNNNNn
        nTTTTTTTTn
        nnnnnnnnnn
        """,
    ),
    clock(
        """
        ..wwwww..
        .wwwkwww.
        wwwwkwwww
        wwwwkwwww
        wwwwkkkww
        wwwwwwwww
        wwwwwwwww
        .wwwwwww.
        ..wwwww..
        """,
    ),

    /** Not in the mockup: the way to the Back room, drawn like its other icons. */
    gear(
        """
        ....sss....
        .ss.sss.sS.
        .sssssssSS.
        ..sssssSS..
        ssss...SSSS
        ssss...SSSS
        sssS...SSSS
        ..ssSSSSS..
        .sssSSSSSZ.
        .sS.SSS.SZ.
        ....SSZ....
        """,
    );

    internal val rows: List<String> = grid.trimIndent().lines()
}

object PixelIcons {
    private val COLORS = mapOf(
        'k' to Pal.ink, 'w' to Pal.white, 'r' to Pal.red, 'R' to Pal.wine, 'o' to Pal.orange,
        'y' to Pal.yellow, 'a' to Pal.amber, 'g' to Pal.leaf, 'G' to Pal.green, 'D' to Pal.pine,
        'b' to Pal.sea, 'B' to Pal.navy, 'c' to Pal.aqua, 's' to Pal.mist, 'S' to Pal.steel,
        'Z' to Pal.slate, 't' to Pal.sand, 'T' to Pal.tan, 'n' to Pal.wood, 'N' to Pal.brown,
        'p' to Pal.pink, 'P' to Pal.peach, 'u' to Pal.violet,
    )

    private data class Key(val icon: Icon, val flat: Boolean, val mono: Color?, val line: Color)

    private val drawn = ConcurrentHashMap<Key, PixelMap>()

    /**
     * The icon with a one pixel outline in [line] around every filled pixel, so 2 larger each way
     * than its grid, or without one if [flat]. [mono] paints every filled pixel in one colour.
     */
    fun icon(icon: Icon, flat: Boolean = false, mono: Color? = null, line: Color = Pal.ink): PixelMap =
        drawn.getOrPut(Key(icon, flat, mono, line)) { draw(icon.rows, if (flat) 0 else 1, mono, line) }

    private fun draw(rows: List<String>, edge: Int, mono: Color?, line: Color): PixelMap {
        val width = rows.maxOf { it.length }
        val height = rows.size
        fun at(x: Int, y: Int): Char? = rows.getOrNull(y)?.getOrNull(x)?.takeIf { it != '.' }

        val painter = PixelPainter(width + edge * 2, height + edge * 2)
        for (y in -edge until height + edge) for (x in -edge until width + edge) {
            val char = at(x, y)
            if (char != null) {
                painter.rect(mono ?: COLORS.getValue(char), x + edge, y + edge)
            } else if (edge > 0 && listOf(at(x - 1, y), at(x + 1, y), at(x, y - 1), at(x, y + 1)).any { it != null }) {
                painter.rect(line, x + edge, y + edge)
            }
        }
        return painter.finish()
    }
}
