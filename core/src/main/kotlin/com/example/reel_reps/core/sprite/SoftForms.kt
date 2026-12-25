package com.example.reel_reps.core.sprite

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Octopuses, squids, jellies and other soft animals. The variants of each:
 *
 * | Form | 0 | 1 | 2 |
 * |---|---|---|---|
 * | octopus | sitting, arms curled | swimming, a cape between trailing arms | ear fins and a skirt (dumbo) |
 * | squid | arrow fins, two long tentacles | fins along the whole mantle | short mantle, webbed fan of arms |
 * | cuttlefish | arms held together | two arms raised | tufted skin, arms spread |
 * | nautilus | flames on the back half | flames all round, open navel | argonaut: ribbed shell, octopus inside |
 * | vampiresquid | cloak open to the front | hanging, cloak spread below | cloak turned inside out, spiny |
 * | jellyfish | wide bell, four rings, fringe | bell with long frilled arms | tall helmet, stout tentacles |
 * | boxjelly | bunches of ribbons | one thread at each corner | four banded tentacles |
 * | combjelly | ball with two feathery tentacles | two lobes | long ribbon |
 * | siphonophore | float with a crest (man o' war) | long chain of bells | raft with a sail (by-the-wind sailor) |
 * | nudibranch | frilled mantle, plume of gills | rows of soft tips | three pairs of finger fans (sea swallow) |
 */
object SoftForms {
    val art: Map<SpriteForm, TemplateArt> = mapOf(
        SpriteForm.octopus to art(
            Colours(
                listOf(Tone.wine, Tone.rust, Tone.copper), listOf(Tone.tan, Tone.peach), listOf(Tone.copper, Tone.rust),
                Tone.sand, Tone.brown,
            ),
            { sittingOctopus() }, { capedOctopus() }, { earedOctopus() },
        ),
        SpriteForm.squid to art(
            Colours(
                listOf(Tone.wine, Tone.red, Tone.pink), listOf(Tone.peach, Tone.white), listOf(Tone.pink, Tone.red),
                Tone.wine, Tone.brown,
            ),
            { arrowSquid() }, { longFinnedSquid() }, { umbrellaSquid() },
        ),
        SpriteForm.cuttlefish to art(
            Colours(
                listOf(Tone.brown, Tone.wood, Tone.tan), listOf(Tone.sand, Tone.white), listOf(Tone.sand, Tone.clay),
                Tone.brown, Tone.brown,
            ),
            { cuttlefish() }, { cuttlefish() }, { cuttlefish() },
        ),
        SpriteForm.nautilus to art(
            Colours(
                listOf(Tone.sand, Tone.white, Tone.white), listOf(Tone.white, Tone.sand), listOf(Tone.peach, Tone.tan),
                Tone.rust, Tone.brown,
            ),
            { nautilus() }, { nautilus() }, { argonaut() },
        ),
        SpriteForm.vampiresquid to art(
            Colours(
                listOf(Tone.ink, Tone.wine, Tone.wine), listOf(Tone.red, Tone.rust), listOf(Tone.wine, Tone.ink),
                Tone.aqua, Tone.ink,
            ),
            { cloakedVampire() }, { hangingVampire() }, { spinyVampire() },
        ),
        SpriteForm.jellyfish to art(
            Colours(
                listOf(Tone.violet, Tone.pink, Tone.peach), listOf(Tone.white, Tone.peach), listOf(Tone.pink, Tone.violet),
                Tone.white, Tone.plum,
            ),
            { moonJelly() }, { frilledJelly() }, { helmetJelly() },
        ),
        SpriteForm.boxjelly to art(
            Colours(
                listOf(Tone.steel, Tone.mist, Tone.white), listOf(Tone.white, Tone.mist), listOf(Tone.sea, Tone.steel),
                Tone.navy, Tone.slate,
            ),
            { boxJelly() }, { boxJelly() }, { boxJelly() },
        ),
        SpriteForm.combjelly to art(
            Colours(
                listOf(Tone.steel, Tone.mist, Tone.mist), listOf(Tone.white, Tone.mist), listOf(Tone.pink, Tone.sea),
                Tone.yellow, Tone.slate,
            ),
            { seaGooseberry() }, { lobedCombJelly() }, { ribbonCombJelly() },
        ),
        SpriteForm.siphonophore to art(
            Colours(
                listOf(Tone.violet, Tone.pink, Tone.mist), listOf(Tone.white, Tone.mist), listOf(Tone.sea, Tone.navy),
                Tone.white, Tone.plum,
            ),
            { manOfWar() }, { chainSiphonophore() }, { sailor() },
        ),
        SpriteForm.nudibranch to art(
            Colours(
                listOf(Tone.navy, Tone.sea, Tone.aqua), listOf(Tone.white, Tone.mist), listOf(Tone.amber, Tone.orange),
                Tone.yellow, Tone.navy,
            ),
            { frilledSlug() }, { tippedSlug() }, { seaSwallow() },
        ),
    )

    /** Colours the species leaves out are the form's own. */
    private fun art(own: Colours, vararg variants: Sketch.() -> Unit) = TemplateArt { length, p ->
        val c = p.c.over(own)
        val paint = variants[p.variant.coerceIn(variants.indices)]
        fun sketch(scale: Double, short: Boolean) = Sketch(scale, length, p, c, if (short) .82 else 1.0).also(paint)

        // The animals are drawn in their own units, so their size is only known afterwards. The scale is
        // always that of the full pose: an animal does not grow when it pulls its arms in.
        var scale = length.toDouble()
        var best = 0.0
        var bestSide = 0
        for (attempt in 1..7) {
            val side = sketch(scale, false).longestSide
            if (side in (bestSide + 1)..length) {
                best = scale
                bestSide = side
            }
            if (side == length) break
            scale *= (length + if (side > length) -.3 else .3) / side
        }
        sketch(if (best > 0) best else scale * .9, p.shortTail).toCanvas()
    }
}

/** The pixels from [i0], [j0] on that a new part covers. */
private class Mask(val i0: Int, val j0: Int, val i1: Int, val j1: Int) {
    val wide = i1 - i0 + 1
    private val covered = BooleanArray(wide * (j1 - j0 + 1))

    fun index(i: Int, j: Int) = (j - j0) * wide + i - i0
    fun add(i: Int, j: Int) {
        covered[index(i, j)] = true
    }
    fun has(i: Int, j: Int) = i in i0..i1 && j in j0..j1 && covered[index(i, j)]
}

/** One pixel of a body: [t] from its front (0) to its rear (1), [v] from top (0) to bottom (1) of a column [n] high. */
private class Spot(val i: Int, val j: Int, val x: Double, val y: Double, val t: Double, val v: Double, val n: Int, val wide: Int)

private class At(val x: Double, val y: Double)

private infix fun Double.by(y: Double) = At(this, y)

/**
 * A drawing without edges, in units of about the animal's length: x to the right, y down, [scale] art
 * pixels to a unit. [reach] shortens what trails behind in the second frame of swimming.
 */
private class Sketch(val scale: Double, val length: Int, val p: TemplatePaint, val c: Colours, val reach: Double) {
    /** 0 where nothing is drawn, else 1 + the tone + 32 × the part. The grid grows when a pixel falls outside. */
    private var side = ceil(scale * 1.7).toInt() + 8
    private var column0 = -ceil(scale * .3).toInt() - 4
    private var row0 = -ceil(scale * .6).toInt() - 4
    private var dots = IntArray(side * side)
    private var left = Int.MAX_VALUE
    private var right = Int.MIN_VALUE
    private var top = Int.MAX_VALUE
    private var bottom = Int.MIN_VALUE

    /** How many pixels of a body lay on the frame it was given, which was then too small for it. */
    private var cut = 0

    val variant = p.variant
    val deep = p.deep

    /** Lines between overlapping parts and other small details need room. */
    val fine = length >= 34
    val large = length >= 60

    val dark get() = c.back[0]
    val mid get() = c.back[1]
    val light get() = c.back[2]
    val pale get() = c.belly[0]
    val shade get() = c.belly[1]
    val fin get() = c.fin[0]
    val ray get() = c.fin[1]

    val longestSide get() = max(right - left, bottom - top) + 1

    private fun dotAt(i: Int, j: Int): Int {
        val x = i - column0
        val y = j - row0
        return if (x in 0 until side && y in 0 until side) dots[y * side + x] else 0
    }

    private fun partOf(dot: Int) = PARTS[(dot - 1) / 32]

    private fun grow() {
        val old = dots
        val was = side
        val more = was / 2
        side = was + 2 * more
        column0 -= more
        row0 -= more
        dots = IntArray(side * side)
        for (y in 0 until was) old.copyInto(dots, (y + more) * side + more, y * was, (y + 1) * was)
    }

    fun px(units: Double) = floor(units * scale).toInt()

    fun put(i: Int, j: Int, tone: Tone, part: Part = Part.BODY) {
        while (i - column0 !in 0 until side || j - row0 !in 0 until side) grow()
        dots[(j - row0) * side + i - column0] = 1 + tone.ordinal + 32 * part.ordinal
        left = min(left, i)
        right = max(right, i)
        top = min(top, j)
        bottom = max(bottom, j)
    }

    fun toCanvas(): SpriteCanvas {
        val canvas = SpriteCanvas(right - left + 1, bottom - top + 1)
        for (j in top..bottom) for (i in left..right) {
            val dot = dotAt(i, j)
            if (dot != 0) canvas.put(i - left, j - top, TONES[(dot - 1) % 32], partOf(dot))
        }
        // The canvas counts what is lost at its edge; what a frame cut off is lost as well.
        repeat(cut) { canvas.put(-1, -1, c.outline) }
        return canvas
    }

    /** Darkens what the [new] part is about to lie against. */
    private fun setApart(new: Mask) {
        for (j in new.j0 - 1..new.j1 + 1) for (i in new.i0 - 1..new.i1 + 1) {
            val dot = dotAt(i, j)
            if (dot == 0 || new.has(i, j) || partOf(dot) == Part.EYE) continue
            if (new.has(i + 1, j) || new.has(i - 1, j) || new.has(i, j + 1) || new.has(i, j - 1)) put(i, j, c.outline, partOf(dot))
        }
    }

    /** Fills everything [inside] the frame, coloured column by column like the body of a fish. */
    fun mass(
        x0: Double, y0: Double, x1: Double, y1: Double,
        part: Part = Part.BODY, apart: Boolean = fine, own: Pattern = Pattern.none, spotted: Boolean = false,
        paint: ((Spot) -> Tone)? = null, inside: (Double, Double) -> Boolean,
    ) {
        val mask = Mask(px(x0) - 1, px(y0) - 1, px(x1) + 1, px(y1) + 1)
        val highest = IntArray(mask.wide) { Int.MAX_VALUE }
        val lowest = IntArray(mask.wide) { Int.MIN_VALUE }
        for (j in mask.j0..mask.j1) for (i in mask.i0..mask.i1) {
            if (!inside((i + .5) / scale, (j + .5) / scale)) continue
            if (i == mask.i0 || i == mask.i1 || j == mask.j0 || j == mask.j1) cut++
            mask.add(i, j)
            highest[i - mask.i0] = min(highest[i - mask.i0], j)
            lowest[i - mask.i0] = max(lowest[i - mask.i0], j)
        }
        val front = mask.i0 + lowest.indexOfLast { it != Int.MIN_VALUE }
        val rear = mask.i0 + lowest.indexOfFirst { it != Int.MIN_VALUE }
        if (front < rear || front < mask.i0) return
        if (apart) setApart(mask)
        val wide = front - rear + 1
        val scattered = if (spotted) scatter() else emptyList()
        for (i in rear..front) {
            val first = highest[i - mask.i0]
            val last = lowest[i - mask.i0]
            if (last < first) continue
            val n = last - first + 1
            for (j in first..last) {
                if (!mask.has(i, j)) continue
                val s = Spot(i, j, (i + .5) / scale, (j + .5) / scale, (front - i + .5) / wide, (j - first + .5) / n, n, wide)
                put(i, j, paint?.invoke(s) ?: skin(s, own, scattered), part)
            }
        }
    }

    /** The five shades from back to belly, a checker row where they meet, the streak of light, the pattern. */
    fun skin(s: Spot, own: Pattern = Pattern.none, scattered: List<DoubleArray> = emptyList()): Tone {
        for (spot in scattered) {
            val radius = max(.75, spot[2] * length)
            val d = hypot((s.t - spot[0]) * s.wide, (s.v - spot[1]) * s.n)
            // Large spots are rings.
            if (d < radius && (radius < 2 || d > radius - 1.3)) return c.pattern
        }
        if (patterned(s, if (p.pat == Pattern.none) own else p.pat)) return c.pattern
        if (s.n > 6 && s.v > .2 && s.v < .2 + 1.7 / s.n && s.t > .2 && s.t < .7 && s.t !in .5..<.56) return c.highlight
        return shaded(s.v, s.n, s.i, s.j)
    }

    fun shaded(v: Double, n: Int, i: Int, j: Int): Tone {
        val checker = if (n > 7) (if ((i + j) and 1 == 1) .55 else -.55) / n else 0.0
        return c.ramp[BANDS.count { v + checker > it }]
    }

    private fun patterned(s: Spot, pattern: Pattern): Boolean = when (pattern) {
        Pattern.waves -> s.v < .55 && sin((s.t * 7 + sin(s.v * 9 + s.t * 3) * .28) * 2 * PI) > .2
        Pattern.lines -> s.n > 5 && s.v in .14.. .8 && (s.v * s.n).toInt() % (if (s.n > 10) 4 else 3) == 1
        Pattern.band -> s.v > .4 && s.v < .4 + max(.12, 1.4 / s.n)
        Pattern.bars -> s.v < .82 && s.t * 5.2 % 1 < .36
        Pattern.zebra -> s.v < .72 && (s.t * 6.5 + sin(s.v * 5) * .16) % 1 < .36
        Pattern.net -> s.n > 7 && s.v in .1.. .8 && ((s.i + s.j * 2).mod(6) == 0 || (s.i - s.j * 2).mod(6) == 0)
        Pattern.lateral -> abs(s.v - .5) < .75 / s.n
        Pattern.swirl -> sin(s.t * 26 + s.v * 9) * cos(s.v * 13 - s.t * 12) > .3
        Pattern.none -> false
    }

    private fun scatter(): List<DoubleArray> {
        val spots = p.spots ?: return emptyList()
        return List(spots.n) { i ->
            doubleArrayOf(
                // Evenly spread, and smaller than on a fish: these bodies are short, spots would run together.
                .08 + (chance(spots.seed) + i * .754878).mod(1.0) * .84,
                spots.vMin + (chance(spots.seed + 9) + i * .569840).mod(1.0) * (spots.vMax - spots.vMin),
                spots.r * (.55 + chance(spots.seed + i * 83) * .35),
            )
        }
    }

    /**
     * A tapering arm along a smooth curve through [path], [w0] thick at its root and [w1] at its tip.
     * [paint] gets the way along it (0 to 1) and across it (-1 on the upper side to 1 on the lower).
     */
    fun limb(
        path: List<At>, w0: Double, w1: Double, part: Part = Part.FIN, apart: Boolean = fine,
        paint: (Double, Double) -> Tone = { _, q -> if (q < -.25) mid else if (q < .4) light else pale },
    ) {
        val line = smooth(path)
        val room = ceil(max(w0, w1) / 2 * scale).toInt() + 1
        val mask = Mask(
            px(line.minOf { it.x }) - room, px(line.minOf { it.y }) - room, px(line.maxOf { it.x }) + room, px(line.maxOf { it.y }) + room,
        )
        // For every pixel its distance from the nearest point of the line, and where on the arm that is.
        val near = DoubleArray(mask.wide * (mask.j1 - mask.j0 + 1)) { Double.MAX_VALUE }
        val way = DoubleArray(near.size)
        val side = DoubleArray(near.size)
        for ((index, at) in line.withIndex()) {
            val s = index / (line.size - 1.0)
            val radius = (w0 + (w1 - w0) * s) / 2 * scale
            val cx = at.x * scale
            val cy = at.y * scale
            val before = line[max(0, index - 2)]
            val after = line[min(line.size - 1, index + 2)]
            val across = hypot(after.x - before.x, after.y - before.y).coerceAtLeast(1e-9)
            // The normal that points down, or to the right where the arm hangs straight.
            var nx = -(after.y - before.y) / across
            var ny = (after.x - before.x) / across
            if (ny < -.05 || (abs(ny) <= .05 && nx < 0)) {
                nx = -nx
                ny = -ny
            }
            val r = ceil(radius).toInt()
            for (j in floor(cy).toInt() - r..floor(cy).toInt() + r) for (i in floor(cx).toInt() - r..floor(cx).toInt() + r) {
                val dx = i + .5 - cx
                val dy = j + .5 - cy
                val d = hypot(dx, dy)
                val home = i == floor(cx).toInt() && j == floor(cy).toInt()
                if (d > radius && !home) continue
                val share = d / max(radius, .5)
                val at = mask.index(i, j)
                if (share >= near[at]) continue
                near[at] = share
                way[at] = s
                side[at] = if (radius < .9) 0.0 else (dx * nx + dy * ny) / radius
                mask.add(i, j)
            }
        }
        if (apart) setApart(mask)
        for (j in mask.j0..mask.j1) for (i in mask.i0..mask.i1) {
            if (mask.has(i, j)) put(i, j, paint(way[mask.index(i, j)], side[mask.index(i, j)]), part)
        }
    }

    /** A line one pixel wide, without an outline. */
    fun thread(path: List<At>, tone: Tone, other: Tone = tone) {
        val line = smooth(path)
        var last: Pair<Int, Int>? = null
        var n = 0
        for (at in line) {
            val here = px(at.x) to px(at.y)
            if (here == last) continue
            last = here
            if (dotAt(here.first, here.second) == 0) put(here.first, here.second, if (n % 4 == 3) other else tone, Part.THREAD)
            n++
        }
    }

    /** Points about half an art pixel apart. */
    private fun smooth(path: List<At>): List<At> {
        val line = ArrayList<At>()
        for (k in 0 until path.size - 1) {
            val a = path[max(0, k - 1)]
            val b = path[k]
            val d = path[k + 1]
            val e = path[min(path.size - 1, k + 2)]
            val steps = max(1, ceil(hypot(d.x - b.x, d.y - b.y) * scale * 2.4).toInt())
            for (step in 0 until steps) {
                val s = step / steps.toDouble()
                fun on(a: Double, b: Double, d: Double, e: Double) =
                    .5 * (2 * b + (d - a) * s + (2 * a - 5 * b + 4 * d - e) * s * s + (3 * b - a - 3 * d + e) * s * s * s)
                line += At(on(a.x, b.x, d.x, e.x), on(a.y, b.y, d.y, e.y))
            }
        }
        return line + path.last()
    }

    /** [path] with its end rolled up in a circle of radius [r]; [turn] is 1 clockwise on screen, -1 the other way. */
    fun curled(path: List<At>, r: Double, turn: Int): List<At> {
        val end = path.last()
        val before = path[path.size - 2]
        val heading = atan2(end.y - before.y, end.x - before.x)
        val cx = end.x - sin(heading) * r * turn
        val cy = end.y + cos(heading) * r * turn
        return path + (1..6).map { k ->
            val angle = heading - turn * PI / 2 + turn * k * .85
            val shrink = r * (1 - k * .1)
            At(cx + cos(angle) * shrink, cy + sin(angle) * shrink)
        }
    }

    /** The eye of the mockup's fish, looking right. [size] 1 is that of a fish as long as the animal. */
    fun eye(x: Double, y: Double, size: Double = 1.0, iris: Tone = Tone.white, slit: Boolean = false) {
        val i = px(x)
        val j = px(y)
        fun dot(a: Int, b: Int, tone: Tone) = put(i + a, j + b, tone, Part.EYE)
        val big = size * length
        val black = Tone.black
        when {
            big < 20 -> dot(0, 0, black)
            big < 34 -> {
                dot(0, 0, black)
                dot(-1, 0, iris)
                dot(-1, -1, iris)
                dot(0, -1, iris)
            }
            big < 60 -> {
                for (b in -1..1) for (a in -1..1) dot(a, b, if (a >= 0 && b >= 0) black else iris)
                if (slit) for (a in -1..1) for (b in -1..1) dot(a, b, if (b == 0) black else iris)
            }
            else -> {
                val r = if (big > 92) 3 else 2
                for (b in -r until r) for (a in -r until r) {
                    val q = hypot(a + .5, b + .5)
                    if (q >= r + .1) continue
                    dot(a, b, if (if (slit) b == 0 || (b == -1 && r > 2) else q < r - .75) black else iris)
                }
                if (!slit) dot(-1, -1, Tone.white)
            }
        }
    }

    // ---- shapes ----

    fun oval(cx: Double, cy: Double, rx: Double, ry: Double, tilt: Double = 0.0): (Double, Double) -> Boolean {
        val cos = cos(tilt)
        val sin = sin(tilt)
        return { x, y ->
            val a = ((x - cx) * cos + (y - cy) * sin) / rx
            val b = ((y - cy) * cos - (x - cx) * sin) / ry
            a * a + b * b <= 1
        }
    }

    /** A turned frame around [ox], [oy]: across and along an axis that points down when [tilt] is 0. [out] leads back. */
    inner class Frame(val ox: Double, val oy: Double, val tilt: Double) {
        fun across(x: Double, y: Double) = (x - ox) * cos(tilt) + (y - oy) * sin(tilt)
        fun along(x: Double, y: Double) = (y - oy) * cos(tilt) - (x - ox) * sin(tilt)
        fun out(across: Double, along: Double) =
            At(ox + across * cos(tilt) - along * sin(tilt), oy + across * sin(tilt) + along * cos(tilt))
    }

    // ---- octopus ----

    private fun arm(path: List<At>, w: Double, curl: Double, turn: Int, back: Boolean = false) {
        val whole = if (curl * scale > 1.6) curled(path, curl, turn) else path
        limb(whole, w, w * .3) { s, q ->
            when {
                back -> if (q < .3) dark else mid
                q > .35 -> if (large && (s * whole.size * 3).toInt() % 2 == 0) shade else pale
                q < -.35 -> mid
                else -> light
            }
        }
    }

    fun sittingOctopus() {
        val r = reach
        arm(listOf(.50 by .47, .34 by .50, .20 by .44, .10 by .47), .075, .045, -1, true)
        arm(listOf(.62 by .47, .78 by .50, .90 by .42, .93 by .33), .075, .045, -1, true)
        arm(listOf(.52 by .52, .46 by .62, .36 by .68, .29 by .72), .075, .03, 1, true)
        val neck = oval(.55, .39, .14, .125)
        val web = oval(.55, .51, .19, .08)
        mass(.1, -.2, .8, .65) { x, y -> neck(x, y) || web(x, y) }
        mass(.1, -.3, .8, .65, apart = false, spotted = true, inside = oval(.415, .43 - .22 * deep, .215, .19 * deep, .6))
        arm(listOf(.44 by .53, .32 by .60, .16 by .60, .05 by .64 * r), .085, .04, 1)
        arm(listOf(.66 by .52, .78 by .60, .92 by .60, 1.0 by .54 * r), .085, .04, -1)
        arm(listOf(.50 by .55, .43 by .66, .32 by .74 * r), .085, .035, 1)
        arm(listOf(.61 by .55, .70 by .67, .82 by .72 * r), .085, .035, -1)
        arm(listOf(.56 by .56, .56 by .67, .60 by .76 * r), .085, .03, -1)
        eye(.605, .365, 1.2, slit = true)
    }

    fun capedOctopus() {
        val back = .5 - .5 * reach
        fun middle(s: Double) = .035 + .055 * sin(s * 2.6)
        fun half(s: Double) = .06 + .2 * deep * s.coerceAtLeast(0.0).pow(.75)
        // The cape, with the arms as its ribs.
        mass(back, -.4, .62, .5, Part.FIN, paint = { s -> if ((s.v * 5 + sin(s.x * 9) * .3).mod(1.0) < .24) ray else fin }) { x, y ->
            val s = (.62 - x) / (.62 - back)
            s in 0.0..(.9 - .1 * abs(sin(y * 26))) && abs(y - middle(s)) < half(s)
        }
        for ((k, a) in listOf(-.95, -.5, .0, .5, .95).withIndex()) {
            limb(
                (0..6).map { n ->
                    val s = n / 6.0 * (1 - .05 * (k % 2))
                    At(.62 - (.62 - back) * s, middle(s) + a * half(s))
                },
                .055, .02,
            )
        }
        val mantle = oval(.82, .02, .185, .155 * deep, -.08)
        val head = oval(.64, .04, .1, .1)
        mass(.5, -.3, 1.05, .4, spotted = true) { x, y -> mantle(x, y) || head(x, y) }
        eye(.655, .02, 1.2, slit = true)
    }

    fun earedOctopus() {
        val ears = oval(.17, .14, .17, .075, .55)
        val otherEar = oval(.83, .14, .17, .075, -.55)
        val ribs = { s: Spot -> if ((s.i + s.j).mod(4) == 0) ray else fin }
        mass(-.1, -.1, .5, .4, Part.FIN, paint = ribs, inside = ears)
        mass(.5, -.1, 1.1, .4, Part.FIN, paint = ribs, inside = otherEar)
        val dome = oval(.5, .26, .24, .25 * deep)
        val low = .3 + .36 * reach
        mass(.1, -.2, .9, .9, spotted = true) { x, y ->
            val s = (y - .28) / (low - .28)
            dome(x, y) || (s in 0.0..1.0 - .16 * abs(cos((x - .5) * 22)) && abs(x - .5) < .235 + .1 * s * s)
        }
        // The arms show as ribs in the skirt.
        for (k in -2..2) {
            val x = .5 + k * .1
            limb(listOf(x by .46, x + k * .018 by .55, x + k * .03 by low + .02), .03, .02, Part.BODY, false) { _, _ -> mid }
        }
        eye(.62, .30, 1.0)
        if (fine) eye(.40, .30, 1.0)
    }

    // ---- squid ----

    /** The arms of a squid that swims to the left and looks to the right. */
    private fun squidArms(x: Double, y: Double, reachTo: Double, tentacles: Double) {
        val end = x + (reachTo - x) * reach
        val far = x + (tentacles - x) * reach
        for (side in listOf(-1, 1)) {
            val club = At(far, y + side * .055)
            limb(listOf(x by y + side * .01, (x + end) / 2 by y + side * .02, end by y + side * .02, club), .018, .018) { _, _ -> if (side < 0) mid else light }
            limb(listOf(far - .085 by y + side * .024, far - .04 by y + side * .038, club), .034, .02) { _, q -> if (q < 0) mid else pale }
        }
        for ((k, a) in listOf(-.068, .072, -.03, .034).withIndex()) {
            limb(
                listOf(x - .03 by y + a * .75, x + (end - x) * .45 by y + a * 1.05, end - .03 * (k % 2) by y + a * if (k < 2) 1.25 else .9), .05, .012,
            ) { _, q -> if (k == 0 || q < -.3) mid else if (q > .3) pale else light }
        }
    }

    fun arrowSquid() {
        squidArms(.66, .0, .90, 1.10)
        for (side in listOf(-1, 1)) mass(-.01, -.3, .4, .3, Part.FIN, paint = ::finSkin) { x, y ->
            val h = if (x < .1) .2 * (x / .1).pow(.8) else .2 * (1 - (x - .1) / .24)
            x > 0 && y * side in 0.0..h
        }
        mass(-.02, -.3, .76, .3, spotted = true) { x, y ->
            abs(y) < when {
                x < 0 || x > .69 -> 0.0
                x < .53 -> .1 * deep * (x / .53).pow(.42)
                else -> .068 + .016 * sin((x - .53) / .16 * PI)
            }
        }
        collar(.525, .09 * deep)
        eye(.62, -.005, 1.05)
    }

    private fun finSkin(s: Spot) = if (s.i.mod(if (length > 44) 3 else 2) == 0) ray else fin

    /** The rim of the mantle, where the head comes out. */
    private fun collar(x: Double, half: Double) {
        if (!fine) return
        for (j in px(-half)..px(half - .001)) if (dotAt(px(x), j) != 0) put(px(x), j, c.outline)
    }

    fun longFinnedSquid() {
        squidArms(.72, .0, .94, 1.08)
        for (side in listOf(-1, 1)) mass(-.02, -.4, .65, .4, Part.FIN, paint = ::finSkin) { x, y ->
            val s = x / .6
            s in 0.0..1.0 && y * side in 0.0..(.225 * sin(PI * s.pow(1.1)).coerceAtLeast(.0).pow(.7) + .008 * sin(x * 60))
        }
        mass(-.02, -.3, .78, .3, spotted = true) { x, y ->
            abs(y) < when {
                x < .015 || x > .755 -> 0.0
                x < .61 -> .115 * deep * (x / .61).pow(.5)
                else -> .074 + .014 * sin((x - .61) / .145 * PI)
            }
        }
        collar(.61, .105 * deep)
        eye(.685, -.005, 1.05)
    }

    fun umbrellaSquid() {
        val root = .52
        val tip = root + .46 * reach
        // The web between the arms.
        mass(root - .05, -.5, 1.0, .5, Part.FIN, paint = { s -> if (s.v < .5) ray else fin }) { x, y ->
            val s = (x - root) / (tip - root)
            x > root - .04 && hypot(x - root, y) < .33 - .05 * abs(cos(atan2(y, x - root) * 7)) && abs(y) < .07 + .25 * max(0.0, s).pow(.8)
        }
        for ((k, a) in listOf(-.30, .30, -.19, .19, -.07, .07).withIndex()) {
            val path = listOf(root - .03 by a * .25, root + .16 by a * .72, tip - .12 by a * 1.05, tip - .02 - abs(a) * .2 by a * 1.0)
            limb(curled(path, .025, if (a < 0) 1 else -1), .05, .016) { _, q -> if (k == 0 || q < -.2) mid else if (q > .4) pale else light }
        }
        for (side in listOf(-1, 1)) mass(-.02, -.4, .3, .4, Part.FIN, paint = ::finSkin) { x, y ->
            y * side > 0 && oval(.09, side * .07, .1, .09)(x, y)
        }
        val mantle = oval(.24, .0, .225, .155 * deep)
        val head = oval(.46, .0, .115, .125)
        mass(-.02, -.4, .6, .4, spotted = true) { x, y -> mantle(x, y) || head(x, y) }
        eye(.485, -.02, 1.35)
    }

    // ---- cuttlefish ----

    fun cuttlefish() {
        val half = .17 * deep
        fun back(x: Double) = when {
            x < 0 || x > .66 -> 0.0
            else -> half * (1 - ((x - .36) / .37).pow(2).coerceAtMost(1.0)).pow(.45)
        }
        // The fin runs round the whole body and ripples.
        mass(-.08, -.4, .7, .4, Part.FIN, paint = { s -> if (((s.x * 13 + s.y * 3).mod(1.0)) < .35) ray else fin }) { x, y ->
            val s = (x + .05) / .7
            s in 0.0..1.0 && abs(y) < (half + .048 + .01 * sin(x * 50)) * (1 - abs(2 * s - 1).pow(2.8)).coerceAtLeast(.0).pow(.46)
        }
        val droop = if (variant == 2) .5 else 1.0
        if (variant == 1) {
            limb(curled(listOf(.80 by -.05, .88 by -.12, .89 by -.22, .93 by -.24 - .08 * reach), .025, 1), .05, .02) { _, q -> if (q < .1) mid else light }
            limb(curled(listOf(.76 by -.06, .80 by -.14, .79 by -.24, .82 by -.27 - .08 * reach), .025, 1), .05, .02) { _, q -> if (q < .1) dark else mid }
        }
        val end = .86 + .15 * reach
        val spreads = if (variant == 2) listOf(-.13, .17, -.04, .08) else listOf(-.02, .13, .02, .075)
        for ((k, a) in spreads.withIndex()) {
            limb(
                listOf(.80 by a * .3, .89 by a * .55, end - .015 * k by a + .05 * droop), if (variant == 2) .07 else .062, .022,
            ) { _, q -> if (q < -.3 || k == 0) mid else if (q > .4) pale else light }
        }
        val head = oval(.74, .0, .115, .095 + .02 * deep)
        mass(-.02, -.4, .9, .4, own = if (p.spots == null) Pattern.zebra else Pattern.none, spotted = true) { x, y ->
            abs(y) < back(x) || head(x, y)
        }
        if (fine) for (j in px(-half * .55)..px(half * .55)) put(px(.65), j, c.outline)
        if (variant == 2) for ((k, x) in listOf(.10, .22, .34, .46, .58, .73).withIndex()) {
            val y = -max(back(x), if (x > .7) .1 else 0.0) + .01
            limb(listOf(x by y + .02, x - .02 by y - .05, x - .05 by y - .115), .06, .012) { s, _ -> if (s > .55) light else if (k % 2 == 0) c.pattern else mid }
        }
        eye(.765, -.02, 1.2, slit = true)
    }

    // ---- nautilus ----

    /**
     * How far the shell reaches from its navel at an angle that is [turned] from the hood, over the back
     * and under to the mouth. It grows all the way; from the lip on, the mouth cuts back into it.
     */
    private fun whorl(turned: Double): Double {
        val lip = 5.25
        val whole = .205 * exp(.112 * turned)
        return if (turned < lip) whole else whole * (1 - .8 * ((turned - lip) / (2 * PI - lip)).pow(.6))
    }

    fun nautilus() {
        val open = variant == 1
        val cx = .40
        val cy = .38
        val stretch = deep.pow(.5)
        // Tentacles in the mouth of the shell.
        for ((k, a) in listOf(-.10, -.055, -.01, .035, .085, .13).withIndex()) {
            val far = .75 + (.24 - .06 * abs(k - 2.5) / 2.5) * reach
            limb(listOf(.64 by .47 + a * .5, .78 by .48 + a * .95, far by .5 + a * 1.35 + .02 * (k % 2)), .036, .016) { _, q -> if (k % 2 == 0) ray else if (q > .3) shade else fin }
        }
        val flesh = oval(.66, .46, .125, .15)
        mass(.5, .2, .85, .7, paint = { s -> if (s.v < .3) ray else fin }, inside = flesh)
        fun turned(x: Double, y: Double) = (atan2(-(y - cy) / stretch, x - cx) - .55).mod(2 * PI)
        fun away(x: Double, y: Double) = hypot(x - cx, (y - cy) / stretch)
        mass(-.1, -.2, .9, 1.0, paint = { s ->
            val a = turned(s.x, s.y)
            val r = away(s.x, s.y) / whorl(a)
            val flame = (a * 2.15 + r * 1.1).mod(1.0) < .46
            val striped = if (open) a < 5.0 && r > .4 else a < 3.3 && r > .34
            val navel = if (open) .3 else .13
            when {
                r < navel * .45 -> c.outline
                r < navel -> if (open && fine) c.pattern else dark
                open && r < navel + .06 && fine -> c.outline
                striped && flame && p.pat != Pattern.lines -> c.pattern
                p.pat == Pattern.lines && (r * 9).mod(2.0) < .8 -> c.pattern
                fine && !striped && r > .3 && (a * 2.6 + r * 1.3).mod(1.0) < .11 -> shade
                else -> if (s.v < .12) mid else if (s.v in .16.. .24 && s.t in .3.. .75) c.highlight else shaded(.2 + s.v * .8, s.n, s.i, s.j)
            }
        }) { x, y ->
            val a = turned(x, y)
            away(x, y) < whorl(a)
        }
        // The leathery hood over the head.
        mass(.4, .0, .85, .6, paint = { s -> if (s.v < .35) c.pattern else if ((s.i + s.j).mod(3) == 0 && large) dark else ray }) { x, y ->
            oval(.62, .30, .15, .085, .5)(x, y)
        }
        eye(.685, .43, .95)
    }

    fun argonaut() {
        val cx = .40
        val cy = .38
        val stretch = deep.pow(.5)
        for ((k, a) in listOf(-.16, -.05, .06, .15).withIndex()) {
            val far = .74 + .24 * reach
            limb(curled(listOf(.68 by .38 + a * .5, .80 by .38 + a, far by .42 + a * 1.4), .02, if (k < 2) -1 else 1), .05, .018) { _, q -> if (q < -.2) ray else fin }
        }
        mass(.4, .1, .95, .7, paint = { s -> if (s.v < .25) ray else if (s.v < .7) fin else shade }) { x, y -> oval(.68, .36, .13, .125)(x, y) }
        fun turned(x: Double, y: Double) = (atan2(-(y - cy) / stretch, x - cx) - .4).mod(2 * PI)
        fun away(x: Double, y: Double) = hypot(x - cx, (y - cy) / stretch)
        mass(-.1, -.2, .9, 1.1, paint = { s ->
            val a = turned(s.x, s.y)
            val r = away(s.x, s.y) / whorl(a)
            when {
                r < .1 -> c.outline
                r > .9 && (a * 5).mod(1.0) < .5 -> c.pattern
                r > .2 && (a * 3.2 + r * .9).mod(1.0) < .3 -> dark
                else -> shaded(.2 + s.v * .8, s.n, s.i, s.j)
            }
        }) { x, y ->
            val a = turned(x, y)
            away(x, y) < whorl(a) * (1 + .035 * sin(a * 10 * PI))
        }
        // The broad arm that holds the shell.
        limb(listOf(.68 by .27, .60 by .14, .46 by .10, .34 by .17), .07, .03) { _, q -> if (q < 0) ray else fin }
        eye(.72, .35, 1.1)
    }

    // ---- vampire squid ----

    private fun vampireEye(x: Double, y: Double, size: Double) = eye(x, y, size, c.pattern)

    fun cloakedVampire() {
        val tip = .5 + .46 * reach
        fun half(x: Double) = .13 + .20 * deep * ((x - .42) / (tip - .42)).coerceIn(0.0, 1.0).pow(.75)
        // Arm tips beyond the edge of the cloak, then the inside of the cloak with its soft spines.
        for (a in listOf(-.9, -.45, .0, .45, .9)) {
            val y = a * half(tip)
            limb(listOf(tip - .14 by y * .9, tip - .03 by y, tip + .04 by y * 1.03), .05, .014) { _, q -> if (q < 0) mid else shade }
        }
        for (side in listOf(-1, 1)) mass(-.02, -.5, .4, .5, Part.FIN, paint = ::finSkin) { x, y -> oval(.13, side * .2 * deep.pow(.5), .1, .075, side * -.8)(x, y) }
        val mantle = oval(.21, .0, .20, .145 * deep)
        mass(-.02, -.5, 1.0, .5, spotted = true) { x, y ->
            val edge = tip - .09 * abs(cos(y / half(tip) * PI * 1.1))
            mantle(x, y) || (x in .2..edge && abs(y) < half(x))
        }
        if (fine) for (a in listOf(-.68, -.25, .25, .68)) {
            limb(listOf(.52 by a * .14, .68 by a * half(.68), tip - .07 by a * half(tip)), .02, .02, Part.BODY, false) { _, _ -> shade }
        }
        vampireEye(.40, -.01, 1.35)
    }

    fun hangingVampire() {
        val low = .36 + .3 * reach
        for (side in listOf(-1, 1)) mass(-.1, -.2, 1.1, .4, Part.FIN, paint = ::finSkin) { x, y -> oval(.5 + side * .23, .07, .12, .06, side * -.5)(x, y) }
        for (k in -3..3) {
            val x = .5 + k * .145
            limb(listOf(.5 + k * .1 by low - .14, x by low - .02, x + k * .012 by low + .07 - abs(k) * .025), .05, .014) { _, _ -> if (k % 2 == 0) mid else shade }
        }
        val mantle = oval(.5, .17, .185, .2 * deep)
        mass(-.1, -.3, 1.1, .9, spotted = true) { x, y ->
            val s = (y - .2) / (low - .2)
            val half = .18 + .28 * max(0.0, s).pow(1.4)
            mantle(x, y) || (s in 0.0..1.0 - .05 * abs(x - .5) / .4 - .14 * abs(cos((x - .5) / .145 * PI / 2 + PI / 2)) && abs(x - .5) < half)
        }
        if (fine) for (k in -2..2) {
            limb(listOf(.5 + k * .06 by .36, .5 + k * .09 by .47, .5 + k * .135 by low - .05), .018, .018, Part.BODY, false) { _, _ -> shade }
        }
        vampireEye(.61, .25, 1.2)
        if (fine) vampireEye(.39, .25, 1.2)
    }

    fun spinyVampire() {
        val ry = .26 * deep
        for (row in 0..6) for (side in listOf(-1, 1)) {
            val x = .16 + row * .115
            val y = ry * sqrt(1 - ((x - .5) / .46).pow(2))
            limb(listOf(x by side * (y - .03), x + .02 by side * (y + .03), x + .055 by side * (y + .035 + .05 * reach)), .06, .012) { _, _ -> if (row % 2 == 0) shade else pale }
        }
        for (side in listOf(-1, 1)) mass(-.2, -.4, .3, .4, Part.FIN, paint = ::finSkin) { x, y -> oval(.03, side * .12, .1, .055, side * .5)(x, y) }
        mass(-.02, -.5, 1.0, .5, spotted = true) { x, y -> oval(.5, .0, .47, ry)(x, y) }
        // Rows of soft spines on the lining of the cloak.
        if (length >= 22) for (row in -1..1) for (k in 0..5) {
            val x = .20 + k * .11 + (row and 1) * .055
            val y = row * ry * .5
            if (x < .62 || row != 0) limb(listOf(x by y, x + .055 by y - .012), .04, .012, Part.BODY, fine && large) { _, _ -> if (row == 1) mid else shade }
        }
        vampireEye(.78, -.02, 1.2)
    }

    // ---- jellies ----

    /** The bell of a jelly in [f]: [r] wide to each side and [h] high, with a hollow showing under its edge. */
    private fun bell(f: Frame, r: Double, h: Double, lobes: Int, power: Double = 2.0, decorate: (Double, Double, Spot) -> Tone? = { _, _, _ -> null }) {
        val reachOut = max(r, h) * 1.25
        val hollow = r * .2
        mass(f.ox - reachOut, f.oy - reachOut, f.ox + reachOut, f.oy + reachOut, Part.BODY, paint = { _ -> dark }) { x, y ->
            (f.across(x, y) / (r * .93)).pow(2) + (f.along(x, y) / (hollow * 1.15)).pow(2) <= 1
        }
        mass(f.ox - reachOut, f.oy - reachOut, f.ox + reachOut, f.oy + reachOut, apart = false, paint = { s ->
            val a = f.across(s.x, s.y) / r
            val b = -f.along(s.x, s.y) / h
            val around = b + .28 * a * a
            val n = (h * scale).toInt()
            val v = (1 - around / 1.05).coerceIn(0.0, 1.0)
            decorate(a, around, s)
                ?: if (n > 6 && abs(hypot(a * .95, b) - .76) < .75 / n && a in -.62.. -.12 && b > .2) c.highlight
                else if (around < .09) shade
                else if (n > 5) shaded(.08 + v * .8, n, s.i, s.j) else shaded(.1 + v * .7, n, s.i, s.j)
        }) { x, y ->
            val a = f.across(x, y) / r
            val b = -f.along(x, y)
            // The front edge hangs lower than the hollow behind it.
            val edge = -hollow * sqrt(max(0.0, 1 - a * a)) * .55 - .012 * abs(sin(a * lobes * PI / 2))
            abs(a) <= 1 && b > edge && (abs(a).pow(power) + (max(0.0, b) / h).pow(power)) <= 1
        }
    }

    fun moonJelly() {
        val f = Frame(.5, .3, .16)
        val r = .47
        for (k in 0..14) {
            val a = -.92 + k * .1314
            val root = f.out(a * r, .05 * sqrt(1 - a * a))
            val drop = (.13 + .05 * (k % 3)) * reach
            if (length >= 30 || k % 2 == 0) thread(listOf(root, At(root.x - .02, root.y + drop * .6), At(root.x - .055, root.y + drop + .05)), if (k % 2 == 0) fin else ray)
        }
        for ((k, a) in listOf(-.38, -.12, .14, .40).withIndex()) {
            val root = f.out(a * r, .02)
            limb(
                listOf(root, At(root.x - .02, root.y + .13), At(root.x - .07 + .01 * k, root.y + .16 + .12 * reach)), .07, .025,
            ) { s, q -> frill(s * 26 + k, q) }
        }
        bell(f, r, .30 * deep, 15) { a, around, _ ->
            // Four rings, seen from the side as horseshoes.
            val ring = listOf(-.5, -.17, .17, .5).any { centre ->
                val d = hypot((a - centre) / .125, (around - .52 + .1 * abs(centre)) / .19)
                if (length < 34) d < .7 else d in .62..1.12
            }
            when {
                ring -> c.pattern
                p.pat != Pattern.none && p.pat != Pattern.band && abs(sin(a * 9)) > .9 && around < .35 -> c.pattern
                else -> null
            }
        }
    }

    /** A soft arm whose folded edges show in the shade colour. */
    private fun frill(at: Double, q: Double): Tone = if (abs(q) > .55 + .35 * sin(at)) (if (q > 0) shade else light) else pale

    /**
     * What trails behind a jelly in the frame [f], from [a] across its edge, [spread] times as far out at
     * the end, [long] and with a wave of [sway] to each side.
     */
    private fun trail(f: Frame, a: Double, spread: Double, start: Double, long: Double, sway: Double, phase: Double): List<At> {
        val end = start + (long - start) * reach
        return (0..8).map { n ->
            val s = n / 8.0
            f.out(a * (1 + (spread - 1) * s) + sway * (sin(phase + s * 6.5) - sin(phase)) * (.35 + .65 * s), start + (end - start) * s)
        }
    }

    fun frilledJelly() {
        val f = Frame(.72, .24, 1.02)
        val r = .235
        for (k in 0..6) {
            val a = -.92 + k * .307
            if (length >= 24 || k % 2 == 0) {
                thread(trail(f, a * r, 1.35, .02, .62 + .1 * (k * 5 % 4) / 3.0, .035, k * .5), if (k % 2 == 0) fin else ray)
            }
        }
        for ((k, a) in listOf(-.55, .55, -.2, .22).withIndex()) {
            limb(trail(f, a * r, 1.1, .0, .50 + .06 * k, .03, k * 1.3), .1, .03) { s, q -> frill(s * 30 + k * 2, q) }
        }
        bell(f, r, .27 * deep, 9) { a, around, s ->
            val stripes = p.pat == Pattern.lines || p.pat == Pattern.bars || p.pat == Pattern.zebra
            when {
                stripes && around in .08.. .8 && abs(sin(a * (1.2 - around * .4) * 5.5)) > .86 -> c.pattern
                p.pat == Pattern.net && (s.i + s.j).mod(4) == 0 -> c.pattern
                else -> speckle(a, around)
            }
        }
    }

    /** The species' own spots, over the bell. */
    private fun speckle(a: Double, b: Double): Tone? {
        for (spot in scatter()) if (hypot((a - (spot[0] * 2 - 1)) * .25, (b - .15 - spot[1] * .8) * .25) < max(.7 / scale, spot[2])) return c.pattern
        return null
    }

    fun helmetJelly() {
        val f = Frame(.60, .42, .75)
        val r = .23
        for ((k, a) in listOf(-.95, .95, -.6, .6, -.2, .2).withIndex()) {
            limb(trail(f, a * r * .92, 1.8, -.01, .46 - .03 * (k % 3), .035, k * .9 + .4), .05, .02) { _, q ->
                if (k < 2) ray else if (q > .3) shade else fin
            }
        }
        bell(f, r, .44 * deep, 8, 1.6) { a, around, _ ->
            when {
                // The groove that sets the cap apart from the lobed skirt of the helmet.
                abs(around - .3) < max(.022, .5 / (.44 * scale)) -> c.outline
                around < .3 -> if (around < .08) light else if (abs(sin(a * 7)) < .22 && fine) dark else if (around > .22) dark else mid
                abs(around - .37) < .03 && large -> c.pattern
                else -> speckle(a, around)
            }
        }
    }

    // ---- box jelly ----

    fun boxJelly() {
        val f = Frame(.68, .34, .5)
        val r = if (variant == 1) .15 else .19
        val h = (if (variant == 1) .42 else .36) * deep
        val corners = listOf(-1.0, 1.0, -.38, .52)
        for ((k, a) in corners.withIndex()) {
            val root = f.out(a * r * .85, .0)
            val foot = f.out(a * r * 1.18, .1)
            when (variant) {
                1 -> limb(trail(f, a * r * 1.18, 1.5, .1, .78, .04, k * .8), .014, .014, Part.THREAD, false) { s, _ -> if ((s * 26).toInt() % 3 == 0) ray else fin }
                2 -> limb(trail(f, a * r * 1.18, 1.5, .1, .62, .03, k * .5), .055, .03) { s, _ -> if ((s * 9).mod(1.0) < .45) c.pattern else fin }
                else -> for (n in -1..1) {
                    val path = trail(f, a * r * 1.18, 1.35 + n * .22 * if (a < 0) -1 else 1, .1, .66 + .06 * n, .028, k * .4)
                    limb(path, .024, .014, Part.FIN, false) { _, _ -> if (n == 0) ray else fin }
                }
            }
            limb(listOf(root, foot), .06, .045) { _, _ -> if (k < 2) shade else pale }
        }
        val box = { x: Double, y: Double ->
            val a = f.across(x, y) / r
            val b = f.along(x, y) / h
            b > -1 && b < .06 - .05 * abs(cos(a * PI)) && abs(a) < 1 && abs(a).pow(5) + max(0.0, -b).pow(5) < 1
        }
        mass(.3, -.6, 1.5, .8, paint = { s ->
            val a = f.across(s.x, s.y) / r
            val b = -f.along(s.x, s.y) / h
            val ridge = .3 + .06 * b
            when {
                abs(a - ridge) < .55 / (r * scale) && b < .86 -> c.outline
                b > .84 -> light
                b < .07 -> shade
                // The bunch of eyes in a hollow of each side.
                hypot((a + .36) * r, (b - .26) * h) * scale < (if (large) 1.6 else .8) -> c.pattern
                variant == 1 && fine && chance(s.i * 31 + s.j * 977) < .07 -> c.pattern
                // What it digests shows through, high in the bell.
                fine && b in .60.. .68 + .08 * abs(sin(a * 7)) && a in -.8.. .15 -> if (b < .64) light else mid
                abs(a + .72) * r * scale < .6 && b in .3.. .75 && fine -> c.highlight
                a > ridge -> if (b > .45) dark else mid
                else -> shaded(.35 + (1 - b) * .5, (h * scale).toInt(), s.i, s.j)
            }
        }, inside = box)
    }

    // ---- comb jellies ----

    /** The colour of a comb row: its plates break light into colours that follow each other. */
    private fun comb(at: Double): Tone = listOf(fin, c.pattern, ray, c.highlight)[(at * max(4.0, length / 5.0)).toInt().mod(4)]

    fun seaGooseberry() {
        val f = Frame(.70, .26, 1.0)
        for ((k, side) in listOf(-1, 1).withIndex()) {
            val path = trail(f, side * .12, 1.7, .1, .66 + .06 * k, .05, k * 2.2 + .5)
            for (n in 1 until path.size) for (half in 0..1) {
                if (length < 34 && half == 1 || length < 22) continue
                val x = (path[n].x + path[n - half].x) / 2
                val y = (path[n].y + path[n - half].y) / 2
                thread(listOf(x by y, x - .02 by y + .05, x - .015 by y + .1), if (half == 0) shade else fin)
            }
            limb(path, .02, .012) { _, _ -> if (fine) ray else fin }
        }
        combBody(f, .20 * deep, .25)
    }

    private fun combBody(f: Frame, r: Double, h: Double) {
        mass(.2, -.4, 1.2, .8, paint = { s ->
            val a = f.across(s.x, s.y) / r
            val b = f.along(s.x, s.y) / h
            val round = a / sqrt(max(.02, 1 - b * b))
            val n = (2 * h * scale).toInt()
            val rows = if (length < 34) listOf(-.45, .45) else listOf(-.82, -.32, .32, .82)
            when {
                abs(b) < .84 && rows.any { abs(round - it) * r * sqrt(max(.02, 1 - b * b)) * scale < if (length > 90) 1.1 else .55 } -> comb(b + 1)
                abs(round) < .13 && b in -.1.. .7 && fine -> light
                abs(round + .57) < .09 && b in -.55.. -.1 && fine -> c.highlight
                else -> shaded((b + 1) / 2, n, s.i, s.j)
            }
        }) { x, y ->
            val a = f.across(x, y) / r
            val b = f.along(x, y) / h
            a * a + b * b <= 1
        }
    }

    fun lobedCombJelly() {
        val f = Frame(.42, .30, -1.25)
        val h = .42
        val r = .25 * deep
        val lobe = .56 + .10 * reach
        // Two broad lobes on either side of the mouth, which opens to the front.
        mass(-.3, -.5, 1.2, 1.1, paint = { s ->
            val a = f.across(s.x, s.y) / r
            val b = f.along(s.x, s.y) / h
            val rows = if (length < 34) listOf(-.55, .55) else listOf(-.74, -.25, .25, .74)
            val wide = if (b < -.2) sqrt(max(.03, 1 - ((b + .2) / .8).pow(2))) else 1.0
            when {
                b in -.88.. .68 && rows.any { abs(a - it * wide) * r * scale < if (length > 90) 1.1 else .6 } && (b < .25 || abs(a) > .4) -> comb(b + 1)
                // The seam between the lobes.
                fine && b > .1 && abs(a) * r * scale < .55 -> c.outline
                fine && abs(a) < .09 && b in -.6.. .0 -> light
                fine && abs(a - .5) < .06 && b in -.35.. .3 -> c.highlight
                else -> shaded((1 - a * .9) / 2, (2 * r * scale).toInt(), s.i, s.j)
            }
        }) { x, y ->
            val a = f.across(x, y) / r
            val b = f.along(x, y) / h
            (a / .9).pow(2) + ((b + .2) / .8).pow(2) <= 1 || ((abs(a) - .5) / .52).pow(2) + ((b - .3) / lobe).pow(2) <= 1
        }
    }

    fun ribbonCombJelly() {
        val half = .068 * deep
        fun middle(x: Double) = .115 * sin(x * 2 * PI * 1.5 + .4 + (1 - reach) * 3) * (.7 + .6 * abs(x - .5))
        fun wide(x: Double) = half * (1 - abs(2 * x - 1).pow(5)).coerceAtLeast(0.0).pow(.5)
        mass(-.02, -.4, 1.02, .4, paint = { s ->
            val edge = min(s.v, 1 - s.v) * s.n
            when {
                edge < 1 && s.n > 3 -> comb(s.x * 2)
                abs(s.x - .5) * scale < 1 && s.v in .25.. .75 && s.n > 4 -> c.outline
                s.n > 9 && abs(edge - s.n * .3) < .5 -> if (s.v < .5) c.highlight else mid
                else -> shaded(s.v, s.n, s.i, s.j)
            }
        }) { x, y -> x in 0.0..1.0 && abs(y - middle(x)) < wide(x) }
    }

    // ---- siphonophores ----

    fun manOfWar() {
        for (k in 0..7) {
            val x = .28 + k * .062
            val long = (.30 + .22 * (k * 3 % 5) / 4.0) * reach
            val path = listOf(x by .22, x - .05 by .24 + long * .4, x - .04 by .24 + long * .7, x - .15 by .27 + long)
            if (k % 2 == 0) limb(path, .028, .014, apart = false) { s, _ -> if ((s * 16).toInt() % 2 == 0) ray else fin }
            else if (length >= 22) thread(path, fin, ray)
        }
        // The feeding bodies in a knot under the float.
        for (k in 0..6) {
            val x = .27 + k * .072
            limb(listOf(x by .20, x - .01 by .27, x - .03 by .29 + .03 * (k % 3)), .06, .025) { _, q -> if (k % 2 == 0) ray else if (q > .2) shade else fin }
        }
        val height = .23 * deep
        fun over(x: Double): Double {
            val s = (x - .04) / .92
            if (s !in 0.0..1.0) return -1.0
            return height * (sin(PI * s.pow(.8)).coerceAtLeast(0.0).pow(.62))
        }
        fun crest(x: Double) = over(x) + if (x in .16.. .82) .055 * sin((x - .16) / .66 * PI).pow(.5) * (1 + .25 * sin(x * 48)) else 0.0
        mass(.0, -.5, 1.0, .3, paint = { s ->
            val up = .2 - s.y
            when {
                up > over(s.x) - .02 -> if ((s.x * 48 / (2 * PI)).mod(1.0) < .4) dark else mid
                abs(up - over(s.x) * .66) * scale < .8 && s.n > 7 && s.t in .25.. .7 && s.t !in .5.. .55 -> c.highlight
                else -> c.ramp[min(4, 1 + BANDS.count { s.v * .95 + (if (s.n > 7 && (s.i + s.j) % 2 == 0) .5 / s.n else 0.0) > it })]
            }
        }) { x, y ->
            val up = .2 - y
            val s = (x - .04) / .92
            s in 0.0..1.0 && up < crest(x) && up > -.05 * sin(PI * s).coerceAtLeast(0.0).pow(.5) + .06 * max(0.0, s - .8) / .2
        }
    }

    fun chainSiphonophore() {
        fun stem(s: Double): At = At(.80 - .8 * s, .24 + .13 * sin(s * 2 * PI * 1.5 + .2) * (.75 + .35 * s) * (.6 + .4 * reach))
        val beads = if (length < 34) 9 else 17
        for (k in 1..beads) {
            val at = stem(k / beads.toDouble())
            val long = (.09 + .055 * (k % 3)) * reach
            thread(listOf(at, At(at.x - .012, at.y + long * .6), At(at.x - .04, at.y + long)), fin, ray)
        }
        limb((0..16).map { stem(it / 16.0) }, .026, .016) { _, q -> if (q < 0) mid else light }
        for (k in 1..beads) {
            val at = stem(k / beads.toDouble())
            val r = if (k % 2 == 0) .026 else .018
            mass(at.x - .05, at.y - .05, at.x + .05, at.y + .06, inside = oval(at.x, at.y + .008, r, r), paint = { s ->
                if (k % 2 == 0) c.pattern else if (s.v < .4) mid else light
            })
        }
        // Two big swimming bells pull the chain.
        for ((k, spot) in listOf(.80 by .34, .92 by .20).withIndex()) {
            val f = Frame(spot.x, spot.y, 1.0 - k * .2)
            val r = .068 * deep.pow(.5)
            mass(spot.x - .2, spot.y - .2, spot.x + .2, spot.y + .2, paint = { s ->
                val b = f.along(s.x, s.y)
                if (b > .072) dark else if (s.v in .24.. .24 + 1.5 / s.n && s.n > 6 && s.t > .2) c.highlight else shaded(s.v, s.n, s.i, s.j)
            }) { x, y -> (abs(f.across(x, y)) / r).pow(2.6) + (abs(f.along(x, y)) / .105).pow(2.6) <= 1 && f.along(x, y) < .092 }
        }
    }

    fun sailor() {
        for (k in 0..12) {
            val x = .12 + k * .063
            val long = (.06 + .045 * (k * 2 % 3)) * reach
            limb(listOf(x by .43, x - .01 by .45 + long * .5, x - .045 by .45 + long), .028, .014, apart = false) { _, _ -> if (k % 2 == 0) ray else fin }
        }
        // The stiff sail stands slantwise across the raft.
        fun up(y: Double) = (.4 - y) / (.36 * deep)
        mass(.0, -.3, 1.0, .45, paint = { s ->
            val ring = hypot(s.x - .44, (s.y - .42) * 1.15) * 13
            if (fine && ring.mod(1.0) < 1 / max(2.6, scale / 13)) light
            else if (s.t < .2 || up(s.y) < .12) shade else pale
        }) { x, y ->
            val up = up(y)
            up in 0.0..1.0 && x > .13 + .23 * up.pow(1.3) && x < .86 - .44 * up.pow(.75)
        }
        // The raft, with its rim turned up.
        mass(-.02, .3, 1.02, .55, paint = { s ->
            if (s.v < .3) (if ((s.x * 11).mod(1.0) < .3) light else mid) else if (s.v < .7) dark else ray
        }) { x, y -> oval(.5, .41 - .05 * abs(x - .5), .49, .058)(x, y) }
    }

    // ---- sea slugs ----

    private fun horns(x: Double, y: Double, high: Double) {
        limb(listOf(x - .07 by y, x - .065 by y - high * .6, x - .09 by y - high), .04, .03) { s, _ -> if (s > .4) ray else mid }
        limb(listOf(x by y, x + .02 by y - high * .6, x + .015 by y - high), .045, .035) { s, _ -> if (s > .4) fin else mid }
    }

    fun frilledSlug() {
        // The plume of gills near the tail.
        for ((k, a) in listOf(-.13, .12, -.07, .065, .0).withIndex()) {
            val root = .23
            val tip = At(root + a, -.10 * deep - .19 * reach + abs(a) * .55)
            val path = listOf(root + a * .15 by .0, root + a * .6 by -.08 * deep - .07, tip)
            limb(path, .035, .05) { s, q -> if (s > .3 && (s * 9).toInt() % 2 == 0 && abs(q) > .2) ray else if (k < 2) ray else fin }
        }
        horns(.86, -.04, .19)
        fun back(x: Double) = .15 * deep * (1 - ((x - .54) / .47).pow(2)).coerceAtLeast(0.0).pow(.55) - .015
        // The foot, then the mantle with its frilled edge.
        mass(.0, .0, 1.05, .25, paint = { s -> if (s.v < .3 || (s.v > .8 && s.n > 4)) shade else pale }) { x, y ->
            val s = x / .98
            s in 0.0..1.0 && y in .0.. .125 && y > .125 * (1 - (s / .14).coerceAtMost(1.0).pow(.4)) && y < .125 * ((1 - s) / .05).coerceAtMost(1.0).pow(.4)
        }
        mass(-.02, -.4, 1.05, .25, own = Pattern.none, spotted = true, paint = { s ->
            val hem = .055 + .022 * sin(s.x * 44)
            when {
                s.y > hem - .035 -> if (s.y > hem - .035 + max(.017, .6 / scale)) fin else ray
                else -> null
            } ?: skin(s, scattered = scatter())
        }) { x, y -> x in .04..1.01 && y > -back(x) && y < .055 + .022 * sin(x * 44) && back(x) > -.01 }
        slugFace(.945, .035)
    }

    private fun slugFace(x: Double, y: Double) {
        put(px(x), px(y), Tone.black, Part.EYE)
        if (large) {
            put(px(x) - 1, px(y), Tone.black, Part.EYE)
            put(px(x), px(y) - 1, Tone.white, Part.EYE)
            put(px(x) - 1, px(y) - 1, Tone.black, Part.EYE)
        }
    }

    fun tippedSlug() {
        fun back(x: Double) = when {
            x < 0 || x > .93 -> 0.0
            x < .55 -> .115 * deep * (x / .55).pow(.75)
            else -> .115 * deep * (1 - ((x - .6) / .36).coerceAtLeast(0.0).pow(3)).pow(.6)
        }
        val tips = if (length < 34) 6 else 9
        fun row(front: Boolean) {
            for (k in 0 until tips) {
                val x = .13 + (k + if (front) .5 else 0.0) * .56 / tips
                val y = -back(x) + if (front) .075 else .02
                val high = (.13 + .09 * sin(PI * (k + .5) / tips)) * (.55 + .45 * reach) * (if (front) .8 else 1.0)
                limb(listOf(x by y, x - .02 by y - high * .5, x - .065 by y - high), .055, .035) { s, q ->
                    if (s > .82) c.pattern else if (s > .55) fin else if (q > .2 && front) fin else ray
                }
            }
        }
        row(false)
        horns(.80, -.08 * deep, .16)
        limb(listOf(.90 by .0, .97 by -.02, 1.02 by -.07), .035, .018) { _, _ -> light }
        mass(-.02, -.3, 1.0, .2, spotted = true) { x, y -> y > -back(x) && y < .085 * (x / .1).coerceIn(0.0, 1.0).pow(.5) * (if (x > .86) sqrt(max(0.0, 1 - ((x - .86) / .07).pow(2))) else 1.0) }
        row(true)
        slugFace(.87, -.02)
    }

    fun seaSwallow() {
        fun half(x: Double) = when {
            x < 0 || x > .96 -> 0.0
            x < .72 -> .012 + .075 * deep * (x / .72).pow(1.1)
            else -> .087 * deep * sqrt(max(0.0, 1 - ((x - .72) / .24).pow(2)))
        }
        for ((root, size) in listOf(.70 to 1.0, .45 to .72, .24 to .46)) for (side in listOf(-1, 1)) {
            val palm = At(root - .03, side * (half(root) + .10 * size))
            val fingers = if (length < 34) 5 else 7
            for (k in 0 until fingers) {
                val spread = (k / (fingers - 1.0) - .5) * 2.3
                val far = .19 * size * (1 - .12 * abs(spread)) * (.7 + .3 * reach)
                val end = At(palm.x + sin(spread - .15) * far, palm.y + side * cos(spread - .15) * far)
                limb(listOf(palm, At((palm.x + end.x) / 2 + .01, (palm.y + end.y) / 2), end), .034 * (.5 + .5 * size), .016, apart = false) { s, _ ->
                    if (s > .72) c.pattern else if (k % 2 == 0) ray else fin
                }
            }
            limb(listOf(root by .0, palm), .09 * size, .075 * size) { _, _ -> mid }
        }
        for (side in listOf(-1, 1)) limb(listOf(.92 by side * .03, .97 by side * .045, 1.0 by side * .075), .03, .018) { _, _ -> ray }
        mass(-.02, -.3, 1.0, .3, paint = { s ->
            val q = abs(s.y) / max(.001, half(s.x))
            // A pale back between two dark stripes.
            if (s.n > 3 && q in .42.. .8) dark else if (q < .42) (if (s.n > 7 && s.v < .5) c.highlight else pale) else mid
        }) { x, y -> abs(y) < half(x) }
        slugFace(.89, -.02)
    }

    private companion object {
        val TONES = Tone.entries
        val PARTS = Part.entries

        /** UI spec 5.2: where the shades of a fish change. */
        val BANDS = doubleArrayOf(.16, .4, .66, .9)

        /** The mockup's own shuffle of a number into 0 to 1. */
        fun chance(seed: Int): Double {
            var n = (seed xor 61 xor (seed ushr 16)) * 9
            n = n xor (n ushr 4)
            n *= 0x27d4eb2d
            n = n xor (n ushr 15)
            return (n.toLong() and 0xffffffffL) / 4294967296.0
        }
    }
}
