package com.example.reel_reps.core.sprite

import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Crabs, shrimps, starfish and other animals with a shell or on the floor.
 *
 * Each is drawn in units of about a hundredth of its length, `y` downwards, and scaled until its longest
 * side is the length asked for. The variants:
 *
 * | Form | 0 | 1 | 2 |
 * |---|---|---|---|
 * | crab | broad shell, two claws | fiddler, one huge claw | spider crab, long legs |
 * | hermitcrab | round shell | tall shell | round shell with an anemone |
 * | lobster | heavy claws | spiny, no claws | long slim claws |
 * | crayfish | claws forward | claws raised | stout with small claws |
 * | shrimp | arched | arched, long arms with claws | straight, like krill |
 * | isopod | domed plates | arched amphipod | long and flat |
 * | horseshoecrab | from the side | tadpole shrimp | from above |
 * | seaspider | sea spider | water spider with a round abdomen | high knees |
 * | starfish | five arms | sun star, many arms | cushion star |
 * | brittlestar | curling arms | spiny arms | branching basket star |
 * | urchin | short spines | long needles | thick pencils |
 * | seacucumber | warts | thorns and tube feet | feeding tentacles |
 * | clam | oval mussel | scallop fan | open giant clam |
 * | snail | pointed spire | flat coil | round shell |
 */
object ShelledForms {
    val art: Map<SpriteForm, TemplateArt> = mapOf(
        SpriteForm.crab to art(colours("rust copper orange", "peach sand", "copper rust", "wine", "ink")) { crab() },
        SpriteForm.hermitcrab to art(colours("brown wood tan", "sand peach", "orange rust", "brown", "ink")) { hermitCrab() },
        SpriteForm.lobster to art(colours("night navy sea", "mist sand", "navy night", "amber", "ink")) { lobster() },
        SpriteForm.crayfish to art(colours("brown wood clay", "tan sand", "rust wine", "brown", "ink")) { crayfish() },
        SpriteForm.shrimp to art(colours("rust pink peach", "sand white", "pink rust", "red", "wine")) { shrimp() },
        SpriteForm.isopod to art(colours("slate steel mist", "sand peach", "steel slate", "slate", "dusk")) { isopod() },
        SpriteForm.horseshoecrab to art(colours("brown wood clay", "tan clay", "wood brown", "brown", "ink")) { horseshoeCrab() },
        SpriteForm.seaspider to art(colours("rust copper orange", "amber peach", "copper rust", "wine", "brown")) { seaSpider() },
        SpriteForm.starfish to art(colours("rust orange amber", "yellow sand", "orange rust", "sand", "brown")) { starfish() },
        SpriteForm.brittlestar to art(colours("plum violet pink", "peach sand", "violet plum", "sand", "dusk")) { brittleStar() },
        SpriteForm.urchin to art(colours("night plum violet", "pink peach", "pink violet", "pink", "night")) { urchin() },
        SpriteForm.seacucumber to art(colours("brown wood clay", "tan sand", "amber copper", "brown", "ink")) { seaCucumber() },
        SpriteForm.clam to art(colours("brown wood clay", "tan sand", "peach clay", "brown", "ink")) { clam() },
        SpriteForm.snail to art(colours("brown wood tan", "sand peach", "tan clay", "brown", "ink")) { snail() },
    )

    private fun colours(b: String, e: String, f: String, x: String, o: String): Colours {
        fun tones(names: String) = names.split(' ').map(Tone::valueOf)
        return Colours(tones(b), tones(e), tones(f), Tone.valueOf(x), Tone.valueOf(o))
    }

    /** [own] are the colours of a species that names none. */
    private fun art(own: Colours, draw: Pen.() -> Unit): TemplateArt {
        // Units to pixels per pixel of length, measured once for each build of the animal.
        val measured = ConcurrentHashMap<Pair<Int, Double>, Double>()
        return TemplateArt { length, p ->
            val c = p.c.over(own)
            fun drawn(scale: Double, long: Int, moving: Boolean) = Pen(scale, long, c, p, moving).apply(draw)

            var scale = length * measured.getOrPut(p.variant to p.deep) { 1.0 / drawn(1.0, 100, false).longest }
            var pen = drawn(scale, length, false)
            var tries = 0
            while (pen.longest != length && tries++ < 3) {
                scale *= length / pen.longest.toDouble()
                pen = drawn(scale, length, false)
            }
            while (pen.longest > length) {
                scale *= .985
                pen = drawn(scale, length, false)
            }
            // The second frame keeps the scale of the first, so that only the limbs move.
            (if (p.shortTail) drawn(scale, length, true) else pen).canvas()
        }
    }
}

/** A point of an outline, or of a limb or body with its half thickness above ([r]) and below ([d]). */
private class Dot(val x: Double, val y: Double, val r: Double = 0.0, val d: Double = r)

private fun dots(vararg xy: Number) = xy.toList().chunked(2) { (x, y) -> Dot(x.toDouble(), y.toDouble()) }
private fun thick(vararg xyr: Number) = xyr.toList().chunked(3) { (x, y, r) -> Dot(x.toDouble(), y.toDouble(), r.toDouble()) }
private fun spine(vararg xyrd: Number) =
    xyrd.toList().chunked(4) { (x, y, r, d) -> Dot(x.toDouble(), y.toDouble(), r.toDouble(), d.toDouble()) }

/** The same points on the other side of the line at [y]. */
private fun List<Dot>.flipped(y: Double) = map { Dot(it.x, 2 * y - it.y, it.d, it.r) }
private fun List<Dot>.moved(dx: Double, dy: Double) = map { Dot(it.x + dx, it.y + dy, it.r, it.d) }

/** A curve through the points. */
private fun smooth(points: List<Dot>, closed: Boolean, steps: Int = 8): List<Dot> {
    val n = points.size
    if (n < 3) return points
    fun at(i: Int) = if (closed) points[(i + n) % n] else points[i.coerceIn(0, n - 1)]
    fun blend(a: Double, b: Double, c: Double, d: Double, t: Double) =
        .5 * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t * t * t)
    val out = ArrayList<Dot>()
    for (i in 0 until if (closed) n else n - 1) for (k in 0 until steps) {
        val t = k / steps.toDouble()
        val (p, q, u) = Triple(at(i - 1), at(i), at(i + 1))
        val w = at(i + 2)
        out += Dot(
            blend(p.x, q.x, u.x, w.x, t), blend(p.y, q.y, u.y, w.y, t),
            q.r + (u.r - q.r) * t, q.d + (u.d - q.d) * t,
        )
    }
    if (!closed) out += points.last()
    return out
}

private fun hash(n: Int): Double {
    var h = (n xor 61 xor (n ushr 16)) * 9
    h = h xor (h ushr 4)
    h *= 0x27d4eb2d
    h = h xor (h ushr 15)
    return (h.toLong() and 0xFFFFFFFFL) / 4294967296.0
}

/** The pixel that is being coloured. */
private class Px {
    var px = 0
    var py = 0

    /** Where it is, in units. */
    var x = 0.0
    var y = 0.0

    /** Along the body from its first point (0) to its last (1); across the width for other shapes. */
    var t = 0.0

    /** From the upper edge (0) to the lower one (1). */
    var v = 0.0

    /** Pixels from edge to edge. */
    var n = 0.0
}

/** Draws in units on a sheet that is larger than any animal, and cuts out what was drawn. */
private class Pen(val s: Double, val length: Int, val c: Colours, val p: TemplatePaint, val moving: Boolean) {
    private val origin = ceil(BEFORE * s).toInt() + 3
    private val size = origin + ceil(BEYOND * s).toInt() + 3
    private val tones = arrayOfNulls<Tone>(size * size)
    private val parts = arrayOfNulls<Part>(size * size)

    val variant = p.variant.coerceIn(0, 2)

    /** Multiplies heights. Round animals seen from above set it to 1 and use `p.deep` for their arms. */
    var tall = p.deep

    /** 1 in the second frame of moving. */
    val beat = if (moving) 1.0 else 0.0
    val small = length < 34
    val tiny = length < 18

    private fun column(x: Double) = origin + x * s
    private fun row(y: Double) = origin + y * tall * s

    inner class Shape {
        val inside = BooleanArray(size * size)
        var along: FloatArray? = null
        var across: FloatArray? = null
        var thickness: FloatArray? = null
        var left = size
        var right = -1
        var top = size
        var bottom = -1

        fun set(x: Int, y: Int) {
            if (x < 1 || y < 1 || x >= size - 1 || y >= size - 1) return
            inside[y * size + x] = true
            left = minOf(left, x)
            right = maxOf(right, x)
            top = minOf(top, y)
            bottom = maxOf(bottom, y)
        }

        fun oval(x: Double, y: Double, rx: Double, ry: Double, turn: Double = 0.0) {
            val cx = column(x)
            val cy = row(y)
            val a = maxOf(rx * s, .6)
            val b = maxOf(ry * tall * s, .6)
            val reach = ceil(maxOf(a, b)).toInt() + 1
            val cosine = cos(turn * PI / 180)
            val sine = sin(turn * PI / 180)
            for (py in cy.toInt() - reach..cy.toInt() + reach) for (px in cx.toInt() - reach..cx.toInt() + reach) {
                val dx = px + .5 - cx
                val dy = py + .5 - cy
                val u = (dx * cosine - dy * sine) / a
                val w = (dx * sine + dy * cosine) / b
                if (u * u + w * w <= 1) set(px, py)
            }
        }

        fun area(points: List<Dot>, curved: Boolean = true) {
            val edge = if (curved) smooth(points, true) else points
            val xs = DoubleArray(edge.size) { column(edge[it].x) }
            val ys = DoubleArray(edge.size) { row(edge[it].y) }
            for (py in floor(ys.min()).toInt()..ceil(ys.max()).toInt()) {
                val y = py + .5
                val cuts = ArrayList<Double>()
                for (i in xs.indices) {
                    val j = (i + 1) % xs.size
                    if ((ys[i] <= y) != (ys[j] <= y)) cuts += xs[i] + (y - ys[i]) / (ys[j] - ys[i]) * (xs[j] - xs[i])
                }
                cuts.sort()
                for (i in 0 until cuts.size - 1 step 2) {
                    for (px in ceil(cuts[i] - .5).toInt()..floor(cuts[i + 1] - .5).toInt()) set(px, py)
                }
            }
        }

        /** A leg or arm: never thinner than one pixel, and never broken. */
        fun limb(points: List<Dot>, curved: Boolean = false) {
            val line = if (curved) smooth(points, false) else points
            for (i in 0 until line.size - 1) {
                val a = line[i]
                val b = line[i + 1]
                val ax = column(a.x)
                val ay = row(a.y)
                val bx = column(b.x)
                val by = row(b.y)
                val steps = maxOf(abs(floor(bx) - floor(ax)), abs(floor(by) - floor(ay)), 1.0).toInt()
                for (k in 0..steps) {
                    val t = k / steps.toDouble()
                    val x = ax + (bx - ax) * t
                    val y = ay + (by - ay) * t
                    val r = (a.r + (b.r - a.r) * t) * s
                    if (r < .8) {
                        set(floor(x).toInt(), floor(y).toInt())
                        if (r > .6) set(floor(x).toInt(), floor(y).toInt() + 1)
                    } else {
                        val reach = ceil(r).toInt()
                        for (py in y.toInt() - reach..y.toInt() + reach) for (px in x.toInt() - reach..x.toInt() + reach) {
                            if (hypot(px + .5 - x, py + .5 - y) <= r) set(px, py)
                        }
                    }
                }
            }
        }

        /** A body around a bent spine that runs from the head to the tail end. */
        fun body(points: List<Dot>) {
            val line = smooth(points, false, 5)
            val xs = DoubleArray(line.size) { column(line[it].x) }
            val ys = DoubleArray(line.size) { row(line[it].y) }
            val run = DoubleArray(line.size)
            for (i in 1 until line.size) run[i] = run[i - 1] + hypot(xs[i] - xs[i - 1], ys[i] - ys[i - 1])
            val t = FloatArray(size * size)
            val v = FloatArray(size * size)
            val n = FloatArray(size * size)
            val reach = line.maxOf { maxOf(it.r, it.d) } * s * tall + 2
            for (py in floor(ys.min() - reach).toInt()..ceil(ys.max() + reach).toInt()) {
                for (px in floor(xs.min() - reach).toInt()..ceil(xs.max() + reach).toInt()) {
                    if (px !in 1 until size - 1 || py !in 1 until size - 1) continue
                    var best = Double.MAX_VALUE
                    for (i in 0 until line.size - 1) {
                        val dx = xs[i + 1] - xs[i]
                        val dy = ys[i + 1] - ys[i]
                        val span = maxOf(dx * dx + dy * dy, 1e-9)
                        val k = (((px + .5 - xs[i]) * dx + (py + .5 - ys[i]) * dy) / span).coerceIn(0.0, 1.0)
                        val far = hypot(px + .5 - xs[i] - dx * k, py + .5 - ys[i] - dy * k)
                        // The spine runs to the left, so its right-hand side is the back.
                        val under = dx * (py + .5 - ys[i]) - dy * (px + .5 - xs[i]) < 0
                        val up = maxOf((line[i].r + (line[i + 1].r - line[i].r) * k) * s * tall, .55)
                        val down = maxOf((line[i].d + (line[i + 1].d - line[i].d) * k) * s * tall, .55)
                        val part = far / if (under) down else up
                        if (part <= 1 && part < best) {
                            best = part
                            val at = py * size + px
                            set(px, py)
                            t[at] = ((run[i] + (run[i + 1] - run[i]) * k) / run.last()).toFloat()
                            v[at] = ((up + if (under) far else -far) / (up + down)).toFloat()
                            n[at] = (up + down).toFloat()
                        }
                    }
                }
            }
            along = t
            across = v
            thickness = n
        }
    }

    /** Fills a shape. Where it covers something, one pixel of outline around it keeps the two apart. */
    fun paint(part: Part = Part.BODY, rim: Tone? = c.outline, shape: Shape.() -> Unit, tone: Px.() -> Tone) {
        val m = Shape().apply(shape)
        if (m.right < 0) return
        if (rim != null && !tiny) {
            for (y in m.top - 1..m.bottom + 1) for (x in m.left - 1..m.right + 1) {
                val i = y * size + x
                if (m.inside[i] || tones[i] == null || parts[i] == Part.THREAD) continue
                val beside = (x < size - 1 && m.inside[i + 1]) || (x > 0 && m.inside[i - 1]) ||
                    (y < size - 1 && m.inside[i + size]) || (y > 0 && m.inside[i - size])
                if (beside) tones[i] = rim
            }
        }
        val at = Px()
        for (x in m.left..m.right) {
            var first = -1
            var last = -1
            for (y in m.top..m.bottom) if (m.inside[y * size + x]) {
                if (first < 0) first = y
                last = y
            }
            if (first < 0) continue
            for (y in first..last) {
                val i = y * size + x
                if (!m.inside[i]) continue
                at.px = x
                at.py = y
                at.x = (x + .5 - origin) / s
                at.y = (y + .5 - origin) / s / tall
                at.t = m.along?.get(i)?.toDouble() ?: ((m.right - x + .5) / (m.right - m.left + 1))
                at.v = m.across?.get(i)?.toDouble() ?: ((y - first + .5) / (last - first + 1))
                at.n = m.thickness?.get(i)?.toDouble() ?: (last - first + 1.0)
                put(x, y, at.tone(), part)
            }
        }
    }

    // ---- shading ----

    /** Where the spots are, as fractions of the body. */
    private val spots = p.spots?.run {
        List(n) { i ->
            Dot(.06 + hash(seed + i * 31) * .88, vMin + hash(seed + i * 57 + 9) * (vMax - vMin), r * (.7 + hash(seed + i * 83) * .6))
        }
    }.orEmpty()

    /** The five bands of a fish, from a dark back to a light belly, with its highlight. */
    fun Px.lit(shine: Boolean = true, from: Double = .16, to: Double = .66): Tone {
        val shift = if (n > 7) (if ((px + py) and 1 == 1) .55 else -.55) / n else 0.0
        val band = BANDS.count { v + shift > it }
        if (shine && n > 6 && v > .2 && v < .2 + 1.7 / n && t > from && t < to && t !in .45..<.5) return c.highlight
        return c.ramp[band]
    }

    /** A shell seen from above: light in the middle, dark along the lower edge. */
    fun Px.domed(): Tone {
        val shift = if (n > 7) (if ((px + py) and 1 == 1) .5 else -.5) / n else 0.0
        val w = v + shift
        return when {
            n > 7 && v > .24 && v < .24 + 1.5 / n && t > .12 && t < .7 && t !in .4..<.46 -> c.highlight
            w < .12 -> c.back[1]
            w < .5 -> c.back[2]
            w < .8 -> c.back[1]
            else -> c.back[0]
        }
    }

    /** The species' own pattern and spots over [base]: the rules of UI spec 5.2. [long] is the body's length in units. */
    fun Px.marked(base: Tone, long: Double, limit: Double = .8): Tone {
        val e = long * s
        for (spot in spots) {
            val dx = (t - spot.x) * e
            val dy = (v - spot.y) * n
            val r = maxOf(.75, spot.r * e)
            if (dx * dx + dy * dy < r * r) return c.pattern
        }
        if (v > limit) return base
        val hit = when (p.pat) {
            Pattern.waves -> v < .5 && sin((t * 9 + sin(v * 9 + t * 3) * .28) * 2 * PI) > .15
            Pattern.lines -> n > 5 && v > .14 && v < .74 && (v * n).toInt() % (if (n > 10) 3 else 2) == 1
            Pattern.band -> v > .4 && v < .4 + maxOf(.12, 1.4 / n)
            Pattern.bars -> (t * 6.2) % 1 < .36
            Pattern.zebra -> (t * 5.5 + sin(v * 4) * .12) % 1 < .4
            Pattern.net -> n > 7 && v > .1 && ((px + py * 2) % 6 == 0 || (px - py * 2 + 6000) % 6 == 0)
            Pattern.lateral -> abs(v - .45) < .75 / n
            Pattern.swirl -> sin(t * 30 + v * 9) * cos(v * 13 - t * 20) > .25
            Pattern.none -> false
        }
        return if (hit) c.pattern else base
    }

    // ---- parts that many animals have ----

    /** Legs and feelers: on small drawings a thread without outline, so that they stay apart. */
    fun leg(points: List<Dot>, curved: Boolean = false, tone: Tone = c.fin[0], joint: Tone = c.fin[1]) {
        val thin = small || points.first().r * s < .45
        paint(if (thin) Part.THREAD else Part.FIN, if (thin) null else c.outline, { limb(points, curved) }) {
            if (thin && small) c.outline else if (t < .001 || v > .72) joint else tone
        }
    }

    fun feeler(vararg xy: Number, tone: Tone = c.fin[1]) =
        paint(Part.THREAD, null, { limb(dots(*xy), true) }) { if (small) c.outline else tone }

    /** A black bead with a glint. */
    fun bead(x: Double, y: Double, r: Double) {
        val wide = maxOf(1, (r * 2 * s).roundToInt())
        val left = (column(x) - wide / 2.0).roundToInt()
        val top = (row(y) - wide / 2.0).roundToInt()
        for (b in 0 until wide) for (a in 0 until wide) {
            val corner = wide > 3 && (a == 0 || a == wide - 1) && (b == 0 || b == wide - 1)
            if (corner) continue
            val glint = wide > 1 && a in (wide - 1) / 2..wide / 2 && b == wide / 4 && (wide > 2 || a == 0)
            put(left + a, top + b, if (glint) Tone.white else Tone.black, Part.EYE)
        }
    }

    fun stalkedEye(x: Double, y: Double, toX: Double, toY: Double, r: Double) {
        if (!tiny) paint(Part.FIN, null, { limb(listOf(Dot(x, y, r * .5), Dot(toX, toY, r * .5))) }) { c.fin[0] }
        bead(toX, toY, r)
    }

    /** A pincer around [x], [y] that points [angle] degrees up from the right. [side] is 1 or -1: which finger is the thick one. */
    fun claw(x: Double, y: Double, big: Double, angle: Double, side: Int = 1, slim: Double = 1.0, tip: Tone = c.fin[1]) {
        val cosine = cos(angle * PI / 180)
        val sine = sin(angle * PI / 180)
        if (big * s < 8) {
            // Too small for an outline of its own: a palm and two fingers with a gap between them.
            fun at(u: Double, w: Double, r: Double) = Dot(x + big * (u * cosine + w * sine), y + big * (-u * sine + w * cosine), r)
            paint(Part.FIN, shape = {
                limb(listOf(at(-.3, 0.0, big * .2), at(.1, 0.0, big * .26)))
                for (w in doubleArrayOf(-.36, .36)) limb(listOf(at(.2, w, big * .1), at(.85, w, big * .1)))
            }) { if (v > .7) c.fin[1] else c.fin[0] }
            return
        }
        val open = if (big * s < 12) .16 else .05
        val edge = dots(
            -.42, 0, -.3, -.3, 0, -.44, .36, -.42 - open, .72, -.32 - open, 1.0, -.06 - open, .7, -.1 - open, .36, 0,
            .64, .1 + open, .94, .08 + open, .66, .28 + open, .24, .36, -.2, .28,
        ).map { Dot(x + big * (it.x * cosine + it.y * slim * sine * side), y + big * (-it.x * sine + it.y * slim * cosine * side)) }
        paint(Part.FIN, shape = { area(edge) }) {
            val u = ((this.x - x) * cosine - (this.y - y) * sine) / big
            when {
                u > .74 && big * s > 7 -> tip
                n > 6 && v > .22 && v < .22 + 1.5 / n && u in -.15.. .3 -> c.highlight
                v > .7 -> c.fin[1]
                else -> c.fin[0]
            }
        }
    }

    fun put(x: Int, y: Int, tone: Tone, part: Part = Part.BODY) {
        if (x !in 0 until size || y !in 0 until size) return
        tones[y * size + x] = tone
        parts[y * size + x] = part
        left = minOf(left, x)
        right = maxOf(right, x)
        top = minOf(top, y)
        bottom = maxOf(bottom, y)
    }

    /** One pixel, or a square of [r] units to each side. */
    fun speck(x: Double, y: Double, r: Double, tone: Tone, part: Part = Part.BODY) {
        val wide = maxOf(1, (r * 2 * s).roundToInt())
        for (b in 0 until wide) for (a in 0 until wide) {
            put((column(x) - wide / 2.0).roundToInt() + a, (row(y) - wide / 2.0).roundToInt() + b, tone, part)
        }
    }

    /** A line over what is there already; it never grows the animal. */
    fun crease(points: List<Dot>, tone: Tone = c.outline, curved: Boolean = true) {
        val m = Shape().apply { limb(points, curved) }
        for (y in m.top..m.bottom) for (x in m.left..m.right) {
            val i = y * size + x
            if (m.inside[i] && tones[i] != null && parts[i] == Part.BODY) tones[i] = tone
        }
    }

    // ---- the finished drawing ----

    private var left = size
    private var top = size
    private var right = 0
    private var bottom = 0
    val longest: Int get() = maxOf(right - left, bottom - top) + 1

    fun canvas(): SpriteCanvas {
        val canvas = SpriteCanvas(right - left + 1, bottom - top + 1)
        for (y in top..bottom) for (x in left..right) {
            val i = y * size + x
            tones[i]?.let { canvas.put(x - left, y - top, it, parts[i]!!) }
        }
        return canvas
    }

    private companion object {
        /** The room on the sheet to the left of and above 0, and to the right of and below it, in units. */
        const val BEFORE = 34
        const val BEYOND = 145
        val BANDS = doubleArrayOf(.16, .4, .66, .9)
    }
}

// ---- crabs ----

private fun Pen.crab() {
    val spider = variant == 2
    val fiddler = variant == 1
    // Legs, four on each side, the last pair first.
    for (i in 3 downTo 0) for (side in intArrayOf(-1, 1)) {
        val lift = if (i % 2 == 0) -beat * 2 else beat * 2
        val points = if (spider) {
            thick(12, 50 + i * 3, 2.2, 32 - i * 3, 34 + i * 11 + lift, 2, 46 - i * 5, 52 + i * 13 + lift, 1)
        } else {
            thick(16, 52 + i * 3, 3, 36 - i * 4, 47 + i * 8 + lift, 2.6, 46 - i * 6, 60 + i * 8 + lift, 1.1)
        }
        leg(points.map { Dot(50 + it.x * side, it.y, it.r) })
    }
    val reach = if (spider) 0.0 else 1.0
    // Arms.
    for (side in intArrayOf(-1, 1)) {
        val arm = when {
            spider -> thick(10, 48, 2.6, 22, 40, 2.4, 20, 26, 2.2)
            fiddler && side == 1 -> thick(18, 50, 4, 36, 52, 4, 40, 38, 4)
            fiddler -> thick(14, 50, 2.4, 22, 60, 2.2, 14, 64, 2)
            else -> thick(20, 48, 3.6, 35, 42, 3.6, 36, 30, 3.4)
        }
        paint(Part.FIN, shape = { limb(arm.map { Dot(50 + it.x * side, it.y, it.r) }) }) { if (v > .65) c.fin[1] else c.fin[0] }
    }
    val shell = when {
        spider -> dots(50, 26, 56, 30, 63, 38, 67, 50, 63, 62, 50, 68, 37, 62, 33, 50, 37, 38, 44, 30)
        fiddler -> dots(26, 36, 38, 33, 50, 32, 62, 33, 74, 36, 71, 48, 64, 60, 50, 64, 36, 60, 29, 48)
        else -> dots(20, 44, 25, 36, 36, 30, 50, 28, 64, 30, 75, 36, 80, 44, 71, 55, 62, 63, 50, 65, 38, 63, 29, 55)
    }
    if (!small && reach > 0 && !fiddler) {
        // Teeth along the front edge.
        for (i in 0..3) for (side in intArrayOf(-1, 1)) {
            val x = 50 + side * (18 + i * 4.0)
            speck(x, 30.2 + i * i * .5 + i * 1.2, 1.3, c.back[1])
        }
    }
    if (spider && !tiny) {
        for (side in intArrayOf(-1, 1)) {
            paint(shape = { limb(thick(50 + side * 4, 32, 1.6, 50 + side * 6, 21, .8)) }) { c.back[1] }
            if (!small) for (y in intArrayOf(40, 50, 60)) speck(50 + side * (if (y == 50) 18.5 else 15.0), y.toDouble(), 1.2, c.back[1])
        }
    }
    // On a small drawing the shell shrinks, to leave room between it and the claws.
    val room = if (small) .78 else 1.0
    paint(shape = { area(shell.map { Dot(50 + (it.x - 50) * room, 54 + (it.y - 54) * room) }) }) { marked(lit(), 60.0) }
    if (!small) {
        // The dents of the back and the mouth between the claws.
        crease(dots(41, 44, 45, 47, 44, 52), c.back[0])
        crease(dots(59, 44, 55, 47, 56, 52), c.back[0])
        if (!spider) for (side in intArrayOf(-1, 1)) crease(dots(50 + side * 2.5, 57, 50 + side * 1.5, 62), c.mouth)
    }
    when {
        spider -> {
            claw(29.0, 20.0, 13.0, 78.0, -1, .7)
            claw(71.0, 20.0, 13.0, 78.0, 1, .7)
        }
        fiddler -> {
            claw(37.0, 63.0, 8.0, 10.0, 1)
            claw(86.0, 30.0, 40.0, 118.0, 1, .8)
        }
        else -> {
            claw(15.0, 24.0, 21.0, 72.0, -1)
            claw(85.0, 23.0, 23.0, 108.0, 1)
        }
    }
    val high = if (fiddler) 14.0 else if (spider) 28.0 else if (small) 22.0 else 19.0
    val apart = if (spider) 8.5 else 7.5
    val root = if (fiddler) 34.0 else if (spider) 36.0 else 30.0
    stalkedEye(50 - apart, root, 50 - apart - 1, high, 2.6)
    stalkedEye(50 + apart, root, 50 + apart + 1, high, 2.6)
}

private fun Pen.hermitCrab() {
    // The far legs, then the shell, then the animal that looks out of it.
    leg(thick(70, 62, 2.6, 82, 58 - beat * 2, 2.4, 90, 76, 1.2))
    leg(thick(64, 64, 2.6, 72, 66 + beat * 2, 2.4, 76, 80, 1.2))
    if (variant == 1) spire(66.0, 52.0, -6.0, 18.0, 21.0) else globe(40.0, 42.0, 31.0)
    if (variant == 2) anemone(30.0, 13.0)
    // The mouth of the shell.
    paint(shape = { oval(61.0, 58.0, 10.0, 15.0, 20.0) }) { if (v < .3) c.outline else c.back[0] }
    leg(thick(62, 66, 3, 58, 70 - beat * 2, 2.6, 54, 82, 1.2))
    leg(thick(68, 66, 3, 67, 72 + beat * 2, 2.6, 66, 84, 1.2))
    paint(Part.FIN, shape = { oval(69.0, 57.0, 10.0, 9.0) }) { if (v > .66) c.fin[1] else c.fin[0] }
    paint(Part.FIN, shape = { limb(thick(72, 62, 3.4, 80, 68, 3.4)) }) { c.fin[0] }
    claw(84.0, 70.0, 19.0, -8.0)
    feeler(76, 52, 88, 44, 100, 48)
    feeler(76, 52, 86, 36, 97, 34)
    stalkedEye(70.0, 50.0, 73.0, 41.0, 2.4)
    stalkedEye(75.0, 52.0, 80.0, 43.0, 2.4)
}

private fun Pen.anemone(x: Double, y: Double) {
    for (i in -3..3) {
        val lean = i * 4.0 + beat
        paint(Part.FIN, shape = { limb(listOf(Dot(x + i * 2, y - 2, 1.6), Dot(x + i * 2 + lean, y - 15 + abs(i) * 2, 1.4)), false) }) {
            if (v < .3) c.belly[0] else c.fin[0]
        }
    }
    paint(Part.FIN, shape = { area(dots(x - 9, y - 4, x + 9, y - 4, x + 8, y + 4, x + 10, y + 9, x - 10, y + 9, x - 8, y + 4)) }) {
        if ((this.x - x + 30).toInt() % 6 < 2) c.belly[0] else if (v > .6) c.fin[1] else c.fin[0]
    }
}

// ---- shells of snails and hermits ----

/** A tall coiled shell from its wide end at [x0], [y0] to its point. */
private fun Pen.spire(x0: Double, y0: Double, x1: Double, y1: Double, wide: Double) {
    val whorls = if (small) 3 else 5
    var at = 0.0
    val ends = List(whorls + 1) { i -> if (i == 0) 0.0 else { at += .42 * Math.pow(.66, i - 1.0); at } }.map { it / at }
    for (i in whorls - 1 downTo 0) {
        val a = ends[i]
        val b = minOf(1.0, ends[i + 1] + .04)
        fun dot(t: Double, r: Double) = Dot(x0 + (x1 - x0) * t, y0 + (y1 - y0) * t, r)
        val r = wide * (1 - a * .93)
        val next = wide * (1 - b * .97)
        paint(shape = { body(listOf(dot(a, r * .9), dot(a + (b - a) * .45, r), dot(b, next * .86))) }) {
            val whole = a + (b - a) * t
            val base = lit(from = .1, to = .8)
            t = whole
            marked(base, 70.0)
        }
    }
}

/** A round shell whose coil winds to a low point at the upper left. */
private fun Pen.globe(x: Double, y: Double, r: Double) {
    paint(shape = { oval(x, y, r, r * .94) }) { marked(lit(), r * 2) }
    if (tiny) return
    coil(x - r * .22, y - r * .18, r * .62, 1.6, .16)
}

private fun Pen.coil(x: Double, y: Double, r: Double, turns: Double, start: Double) {
    val steps = 48
    val line = (0..steps).map { i ->
        val k = i / steps.toDouble()
        val angle = start * 2 * PI - k * turns * 2 * PI
        val far = r * (1 - k * .92)
        Dot(x + cos(angle) * far, y + sin(angle) * far, .9)
    }
    crease(line, c.outline, false)
}

// ---- long-bodied crustaceans ----

/** Dark seams between plates, with a light line behind each where there is room. */
private fun Pen.plated(px: Px, base: Tone, from: Double, to: Double, plates: Int, long: Double): Tone {
    if (px.t < from || px.t > to) return base
    val each = (to - from) / plates
    val wide = each * long * s
    if (wide < 2.4) return base
    val k = ((px.t - from) / each + (px.v - .5) * .16 + 4) % 1.0
    return when {
        k * wide < 1.0 -> c.outline
        wide > 5 && k * wide < 2.0 && px.v < .6 -> c.back[2]
        else -> base
    }
}

/** Five blades around the end of a tail. [angle] is where they point, in degrees up from the right. */
private fun Pen.tailFan(x: Double, y: Double, angle: Double, long: Double, spread: Double = 32.0) {
    val fold = if (moving) .75 else 1.0
    for (i in if (small) intArrayOf(-1, 1, 0) else intArrayOf(-2, 2, -1, 1, 0)) {
        val a = (angle + i * spread * fold * if (small) 1.3 else 1.0) * PI / 180
        val far = long * if (abs(i) == 2) .82 else 1.0
        fun at(k: Double, w: Double) = Dot(x + far * k * cos(a) + far * w * sin(a), y - far * k * sin(a) + far * w * cos(a))
        paint(Part.TAIL, shape = { area(listOf(at(0.0, 0.0), at(.5, -.15), at(.88, -.2), at(1.08, 0.0), at(.88, .2), at(.5, .15))) }) {
            val k = hypot(this.x - x, this.y - y) / far
            if (k > .8) c.fin[1] else if (i == 0) c.back[2] else c.fin[0]
        }
    }
}

private fun Pen.lobster() {
    val y = 50.0
    val spiny = variant == 1
    val slim = variant == 2
    // Seen from above, claws to the right.
    for (i in 0..3) for (side in intArrayOf(-1, 1)) {
        val x = 66.0 - i * 6
        val sway = if (i % 2 == 0) beat * 2 else -beat * 2
        leg(thick(x, y + side * 7, 2, x + 2 - i * 3 + sway, y + side * 20, 1.8, x - 5 - i * 4 + sway, y + side * 28, 1))
    }
    if (spiny) {
        for (side in intArrayOf(-1, 1)) {
            paint(Part.FIN, shape = {
                limb(thick(76, y + side * 5, 3.2, 90, y + side * 13, 2.8, 98, y + side * 26, 1.6, 90, y + side * 40, 1, 66, y + side * 46, .6), true)
            }) { if ((this.x + this.y).toInt() % 9 < 3) c.pattern else c.fin[0] }
        }
        feeler(80, y - 3, 92, y - 5, 101, y - 2)
        feeler(80, y + 3, 92, y + 5, 101, y + 2)
    } else {
        for (side in intArrayOf(-1, 1)) {
            feeler(78, y + side * 3, 84, y + side * 18, 76, y + side * 36, 58, y + side * 44, 36, y + side * 46)
            feeler(79, y + side * 2, 88, y + side * 3, 96, y + side * 1)
        }
        for (side in intArrayOf(-1, 1)) {
            val out = if (slim) 15 else 20
            paint(Part.FIN, shape = { limb(thick(70, y + side * 7, 2.8, 77, y + side * out, 3, 86, y + side * out, 3.2)) }) {
                if (v > .65) c.fin[1] else c.fin[0]
            }
        }
    }
    tailFan(16.0, y, 180.0, 18.0)
    val long = 64.0
    paint(shape = {
        body(spine(80, y, 1.5, 1.5, 73, y, 6.5, 6.5, 62, y, 10.5, 10.5, 50, y, 10.5, 10.5, 44, y, 9.5, 9.5, 32, y, 9.5, 9.5, 14, y, 6.5, 6.5))
    }) { plated(this, marked(domed(), long, .95), .46, 1.0, 6, long) }
    if (!small) crease(dots(64, y - 8, 59, y, 64, y + 8), c.back[0])
    if (!spiny) {
        if (slim) {
            claw(96.0, y - 15, 32.0, 4.0, 1, .5)
            claw(96.0, y + 15, 32.0, -4.0, -1, .5)
        } else {
            claw(97.0, y - 22, 32.0, 6.0, 1, 1.05)
            claw(95.0, y + 21, 28.0, -6.0, -1, .9)
        }
    }
    bead(76.0, y - 6, 1.9)
    bead(76.0, y + 6, 1.9)
}

private fun Pen.crayfish() {
    val raised = variant == 1
    val stout = variant == 2
    feeler(80, 46, 92, 30, 84, 12, 56, 8)
    feeler(82, 48, 98, 38, 104, 26)
    // The far claw, behind the head.
    if (raised) {
        paint(Part.FIN, shape = { limb(thick(72, 54, 3, 86, 44, 3, 84, 30, 3)) }) { c.fin[1] }
        claw(83.0, 22.0, 20.0, 80.0, -1, .9)
    } else {
        paint(Part.FIN, shape = { limb(thick(72, 54, 2.8, 86, 48, 2.8, 92, 44, 2.8)) }) { c.fin[1] }
        claw(97.0, 42.0, if (stout) 13.0 else 18.0, 16.0, 1, .85)
    }
    for (i in 3 downTo 0) {
        val x = 70.0 - i * 6
        val lift = if (i % 2 == 0) beat * 2 else -beat * 2
        leg(thick(x, 60, 2, x + 3 - i * 3, 70 + lift, 1.8, x + 2 - i * 5, 82 + lift, 1))
    }
    tailFan(11.0, 66.0, 232.0, 18.0, 28.0)
    val fat = if (stout) 1.4 else 1.0
    val long = 80.0
    paint(shape = {
        body(
            spine(
                88, 46, 1, 1, 80, 49, 7 * fat, 6, 68, 52, 12 * fat, 9, 54, 52, 12.5 * fat, 10, 48, 51, 10.5 * fat, 9.5,
                34, 50, 10.5 * fat, 9, 20, 54, 8.5 * fat, 7.5, 10, 65, 6 * fat, 5.5,
            ),
        )
    }) { plated(this, marked(lit(), long), .47, 1.0, 6, long) }
    if (!small) {
        crease(dots(68, 41, 63, 50, 66, 60), c.back[0])
        // Swimming legs under the tail.
        for (i in 0..3) leg(thick(44 - i * 7, 60 + i, 1.3, 42 - i * 7, 66 + i * 1.5, 1.0))
    }
    if (raised) {
        paint(Part.FIN, shape = { limb(thick(74, 58, 3.6, 92, 60, 3.6, 100, 46, 3.6)) }) { if (v > .6) c.fin[1] else c.fin[0] }
        claw(101.0, 36.0, 24.0, 82.0, 1)
    } else {
        paint(Part.FIN, shape = { limb(thick(74, 59, 3.4, 88, 65, 3.4, 95, 62, 3.4)) }) { if (v > .6) c.fin[1] else c.fin[0] }
        claw(101.0, 61.0, if (stout) 16.0 else if (small) 28.0 else 25.0, 6.0)
    }
    stalkedEye(80.0, 45.0, 83.0, 40.5, 2.3)
}

private fun Pen.shrimp() {
    val armed = variant == 1
    val straight = variant == 2
    if (straight) {
        feeler(88, 46, 102, 40, 108, 26)
        feeler(88, 48, 104, 50, 112, 60)
        for (i in 0..5) leg(thick(78 - i * 5, 54, 1.4, 80 - i * 5 - beat * 2, 63, 1.2, 73 - i * 5 - beat * 2, 71, .8))
        for (i in 0..4) leg(thick(46 - i * 6, 54, 1.8, 42 - i * 6 + beat * 3, 63, 1.4))
        tailFan(12.0, 50.0, 184.0, 17.0, 24.0)
    } else {
        feeler(84, 42, 98, 28, 88, 10, 50, 6)
        feeler(86, 46, 104, 44, 110, 62)
        for (i in 0..4) {
            val sway = if (i % 2 == 0) beat * 2 else -beat * 2
            leg(thick(77 - i * 5, 54, 1.4, 82 - i * 6 + sway, 66, 1.2, 74 - i * 7 + sway, 80, .8))
        }
        for (i in 0..3) leg(thick(48 - i * 7, 50 + i * 2, 1.8, 47 - i * 7 + beat * 2, 60 + i * 2, 1.4))
        tailFan(13.0, 70.0, 238.0, 19.0, 24.0)
    }
    if (armed) {
        for (far in 1 downTo 0) {
            val up = far * -17.0
            paint(Part.FIN, shape = { limb(thick(74, 55, 1.8, 88, 66 + up, 1.8, 103, 60 + up, 1.8)) }) { if (far == 1) c.fin[1] else c.fin[0] }
            claw(108.0, 58.5 + up, 18.0, 14.0, 1, .5)
        }
    }
    val long = if (straight) 80.0 else 92.0
    val line = if (straight) {
        spine(92, 47, .8, .8, 84, 48, 5, 5, 70, 48, 8, 8, 56, 47, 8, 8, 40, 47, 7, 7, 24, 48, 5.5, 5.5, 10, 50, 3.5, 3.5)
    } else {
        spine(88, 44, 1, 1, 80, 45, 7, 6, 66, 43, 10.5, 10, 54, 39, 11, 11, 40, 38, 11, 10, 25, 46, 9.5, 8, 17, 58, 7, 6, 13, 70, 4, 4)
    }
    // The spike of the forehead.
    paint(shape = { area(if (straight) dots(80, 43, 98, 42, 82, 47) else dots(72, 34, 84, 35, 102, 27, 88, 41, 76, 42), false) }) { c.back[0] }
    if (!small && !straight) for (i in 0..2) speck(80.0 + i * 6, 33.6 - i * 1.6, .8, c.back[0])
    paint(shape = { body(line) }) { plated(this, marked(lit(), long, .95), .4, 1.0, 6, long) }
    bead(if (straight) 85.0 else 83.0, if (straight) 45.5 else 41.0, 2.8)
}

private fun Pen.isopod() {
    val amphipod = variant == 1
    val flat = variant == 2
    if (amphipod) {
        feeler(84, 52, 98, 50, 104, 62)
        feeler(84, 48, 98, 40, 106, 44)
        for (i in 0..6) {
            val back = if (i > 3) -6 else 3
            leg(thick(76 - i * 7, 64, 2, 78 - i * 8 + back, 76 + beat * (i % 2 * 4 - 2), 1.6, 72 - i * 8 + back, 86, 1))
        }
        for (i in 0..2) leg(thick(16 + i * 5, 72, 1.6, 8 + i * 5, 82, 1.0))
        paint(shape = {
            body(spine(90, 56, 4, 5, 82, 50, 8, 9, 68, 44, 11, 14, 50, 42, 12, 16, 32, 48, 11, 13, 20, 60, 8, 8, 14, 74, 4, 4))
        }) { plated(this, marked(lit(), 100.0), .14, 1.0, if (small) 5 else 9, 100.0) }
        bead(85.0, 50.0, 2.6)
        return
    }
    feeler(88, 50, 100, 42, 108, 46)
    feeler(88, 54, 100, 54, 106, 62)
    val under = if (flat) 56.0 else 62.0
    for (i in 0..6) {
        val x = 80.0 - i * 8.0
        val sway = beat * (i % 2 * 4 - 2)
        leg(thick(x, under - 4, 2.2, x + 4 - i * 1.6 + sway, under + 7, 2, x + 1 - i * 2.4 + sway, under + 15, 1))
    }
    // The tail shield with its two forks.
    for (side in intArrayOf(-1, 1)) {
        paint(Part.TAIL, shape = { limb(thick(12, under - 7, 3, -1, under - 5 + side * 5, 1.6)) }) { c.fin[0] }
    }
    val line = if (flat) {
        spine(95, 52, 3, 3, 86, 51, 7, 6, 70, 50, 9, 7, 50, 50, 9.5, 7, 28, 51, 8.5, 6.5, 8, 53, 5, 4)
    } else {
        spine(94, 58, 5, 4, 86, 55, 12, 7, 70, 53, 18, 9, 50, 52, 20, 10, 28, 54, 16, 8, 10, 58, 8, 4)
    }
    paint(shape = { body(line) }) { plated(this, marked(lit(), 90.0), .16, .84, if (small) 5 else 9, 90.0) }
    bead(87.0, if (flat) 49.0 else 53.0, 3.2)
}

private fun Pen.horseshoeCrab() {
    when (variant) {
        1 -> {
            feeler(16, 55, 2, 50, -14, 52)
            feeler(16, 58, 2, 64, -14, 62)
            for (i in 0..8) leg(thick(78 - i * 6, 62, 1.4, 74 - i * 6 + beat * 2, 71, .9))
            paint(shape = { body(spine(60, 56, 6, 6, 40, 56, 5.5, 5.5, 14, 57, 2.5, 2.5)) }) { plated(this, lit(false), 0.0, 1.0, 9, 46.0) }
            paint(shape = { area(dots(95, 58, 92, 46, 78, 36, 60, 34, 42, 42, 32, 56, 44, 60, 60, 64, 82, 65)) }) { marked(lit(), 63.0) }
            if (!small) crease(dots(74, 40, 58, 42, 40, 52), c.back[0])
            bead(84.0, 46.0, 2.4)
            bead(78.0, 43.0, 2.4)
        }
        2 -> {
            // From above, the shield to the right.
            paint(Part.TAIL, shape = { limb(thick(22, 50, 2.6, -18, 50 + beat * 3, .8)) }) { c.fin[0] }
            for (i in 0..4) for (side in intArrayOf(-1, 1)) {
                leg(thick(40 - i * 4.5, 50 + side * (20 - i * 2.6), 1.4, 33 - i * 4.5, 50 + side * (30 - i * 3.0), .8))
            }
            paint(shape = { area(dots(52, 30, 36, 31, 22, 43, 18, 50, 22, 57, 36, 69, 52, 70)) }) { marked(domed(), 40.0) }
            paint(shape = {
                area(dots(92, 50, 88, 32, 74, 20, 56, 18, 38, 24, 50, 32, 53, 42, 54, 50, 53, 58, 50, 68, 38, 76, 56, 82, 74, 80, 88, 68))
            }) { marked(domed(), 54.0) }
            if (!small) {
                crease(dots(82, 50, 56, 50), c.back[0])
                crease(dots(78, 36, 64, 34, 52, 38), c.back[0])
                crease(dots(78, 64, 64, 66, 52, 62), c.back[0])
                crease(dots(46, 50, 24, 50), c.back[0])
            }
            bead(70.0, 34.0, 2.2)
            bead(70.0, 66.0, 2.2)
        }
        else -> {
            paint(Part.TAIL, shape = { limb(thick(14, 58, 2.8, -26, 60 - beat * 4, .8)) }) { if (v > .6) c.fin[1] else c.fin[0] }
            for (i in 0..4) leg(thick(78 - i * 9, 62, 2, 77 - i * 9 + beat * (i % 2 * 4 - 2), 72, 1.2))
            if (!tiny) for (i in 0..4) {
                paint(Part.FIN, shape = { limb(thick(34 - i * 5, 62 - i * .5, 1.8, 28 - i * 5, 69 - i, .8)) }) { c.fin[0] }
            }
            paint(shape = { area(dots(48, 32, 34, 36, 20, 48, 10, 58, 22, 63, 48, 65)) }) { marked(lit(), 38.0) }
            paint(shape = { area(dots(97, 62, 95, 48, 86, 35, 70, 26, 54, 27, 42, 36, 34, 50, 28, 64, 42, 62, 60, 65, 84, 67)) }) { marked(lit(), 69.0) }
            if (!small) {
                crease(dots(88, 50, 74, 38, 56, 38, 44, 50), c.back[0])
                crease(dots(36, 44, 24, 54), c.back[0])
            }
            paint(Part.EYE, shape = { oval(72.0, 43.0, 4.0, 2.8) }) { if (v < .4 && t > .5) Tone.white else Tone.black }
        }
    }
}

private fun Pen.seaSpider() {
    if (variant == 1) {
        for (i in 0..3) for (far in 0..1) {
            val foot = doubleArrayOf(102.0, 84.0, 40.0, 6.0)[i] + far * 7 + beat * (i % 2 * 4 - 2)
            val knee = doubleArrayOf(88.0, 76.0, 50.0, 30.0)[i] + far * 5
            leg(thick(66 - i * 2, 52, 2.2, knee, 20 + far * 5 + abs(1.5 - i) * 4, 2, foot, 78 - far * 6, 1))
        }
        paint(shape = { oval(34.0, 50.0, 22.0, 17.0, 8.0) }) { marked(lit(), 44.0) }
        paint(shape = { oval(66.0, 52.0, 13.0, 10.0) }) { lit(false) }
        bead(74.0, 48.0, 2.2)
        bead(69.0, 46.0, 1.8)
        return
    }
    val high = variant == 2
    for (far in 1 downTo 0) for (i in 0..3) {
        val x = 67.0 - i * 8.5
        val out = (1.5 - i) * if (high) 14 else 21
        val lift = if (high) 34.0 else 22.0
        val sway = beat * ((i + far) % 2 * 4 - 2)
        val shift = far * 6.0
        leg(
            thick(
                x, 50, 2, x + out * .7 + shift, 50 - lift + abs(1.5 - i) * 5 - far * 4, 1.9,
                x + out * 1.5 + shift + sway, 62 - far * 5, 1.6, x + out * 1.75 + shift + sway, 82 - far * 7, .9,
            ),
        )
    }
    // Trunk, snout and the stub at the back.
    paint(shape = { body(spine(88, 54, 2.6, 2.6, 78, 52, 3.4, 3.4, 71, 50, 4.6, 4.6, 52, 50, 4, 4, 38, 50, 3.4, 3.4, 30, 46, 1.4, 1.4)) }) {
        plated(this, marked(lit(), 64.0), .3, .9, 4, 64.0)
    }
    bead(72.0, 45.0, 1.8)
}

// ---- stars, urchins, sea cucumbers ----

/** Colours a pixel on the ridge of an arm lighter than on its lower side. */
private fun Pen.ridge(off: Double, px: Px): Tone {
    val shift = if ((px.px + px.py) and 1 == 1) .1 else -.1
    return when {
        off + shift < -.55 -> c.back[1]
        // A species with two equal tones still shows the ridge.
        c.back[1] == c.back[2] && off + shift in -.3..<-.05 -> c.belly[1]
        off + shift < .15 -> c.back[2]
        off + shift < .6 -> c.back[1]
        else -> c.back[0]
    }
}

private fun Pen.starfish() {
    tall = 1.0
    val arms = if (variant == 1) 11 else 5
    val outer = if (variant == 2) 44.0 else 50.0
    val inner = when (variant) {
        1 -> 25.0
        2 -> 31.0
        else -> 18.0
    } * (.6 + .4 * p.deep)
    val turn = -PI / 2 + .12
    fun at(a: Double, r: Double) = Dot(50 + cos(a) * r, 50 + sin(a) * r)
    val edge = (0 until arms).flatMap { i ->
        val a = turn + i * 2 * PI / arms
        val half = PI / arms
        val bend = beat * .06
        if (variant == 2) {
            listOf(at(a - half * .25 + bend, outer * .95), at(a + half * .25 + bend, outer * .95), at(a + half, inner))
        } else {
            listOf(
                at(a - half * .5, inner + (outer - inner) * .36), at(a - half * .13 + bend, outer * .95), at(a + half * .13 + bend, outer * .95),
                at(a + half * .5, inner + (outer - inner) * .36), at(a + half, inner * .92),
            )
        }
    }
    fun thorns(tone: Tone) {
        if (variant != 1 || tiny) return
        for (i in 0 until arms) for (side in intArrayOf(-1, 1)) for (k in 0..1) {
            val a = turn + i * 2 * PI / arms + side * (.07 + k * .05)
            val r = outer * (.88 - k * .16)
            val to = at(a + side * .06, r + 3.5)
            paint(Part.FIN, null, { limb(listOf(at(a, r), to)) }) { tone }
        }
    }
    thorns(c.fin[0])
    paint(shape = { area(edge) }) {
        val a = atan2(y - 50, x - 50)
        val far = hypot(x - 50, y - 50)
        val each = 2 * PI / arms
        val near = ((a - turn) / each).roundToInt() * each + turn
        val across = far * sin(a - near)
        val wide = maxOf(3.0, (if (variant == 2) 30.0 else inner * .8) * (1 - far / (outer * 1.15)) + 2)
        val lower = across * if (cos(near) >= 0) 1 else -1
        val base = if (far < inner * .55 && variant != 2) ridge(minOf(.5, (y - 50) / inner), this) else ridge(lower / wide, this)
        t = x / 100
        v = y / 100
        n = 100 * s
        if (p.pat == Pattern.none) marked(base, 100.0, 1.0) else marked(base, 100.0, .95)
    }
    // Knobs along the ridges.
    if (!tiny) for (i in 0 until arms) {
        val a = turn + i * 2 * PI / arms
        val steps = if (small) 2 else if (variant == 1) 3 else 5
        for (k in 1..steps) {
            val d = at(a, outer * (.12 + .72 * k / steps))
            speck(d.x, d.y, if (small) .5 else 1.0, c.belly[0])
        }
        if (length >= 60 && variant != 1) for (k in 1..3) for (side in intArrayOf(-1, 1)) {
            val d = at(a + side * .34 / k, outer * (.1 + .2 * k))
            speck(d.x, d.y, .7, c.belly[1])
        }
    }
    speck(52.0, 47.0, 1.8, c.belly[0])
}

private fun Pen.brittleStar() {
    tall = 1.0
    val branching = variant == 2
    val spiny = variant == 1
    fun arm(a: Double, from: Double, long: Double, curl: Double, wide: Double): List<Dot> = (0..10).map { i ->
        val k = i / 10.0
        val bend = a + curl * sin(k * PI * 1.9) * (.35 + .4 * k) + beat * .08 * k
        Dot(50 + cos(bend) * (from + long * k), 50 + sin(bend) * (from + long * k), wide * (1 - k * .75))
    }
    for (i in 0 until 5) {
        val a = -PI / 2 + .2 + i * 2 * PI / 5
        val curl = doubleArrayOf(.6, .5, -.55, .6, .5)[i]
        val line = arm(a, 4.0, 50.0, if (branching) curl * .4 else curl, (if (branching) 3.0 else 3.6) * p.deep)
        if (branching) {
            // Each arm forks twice, and the ends curl in.
            for (side in intArrayOf(-1, 1)) for (k in if (length < 60) intArrayOf(4, 7) else intArrayOf(3, 5, 7)) {
                val root = line[k]
                val way = atan2(root.y - 50, root.x - 50) + side * .75
                val far = 21.0 - k * 1.2
                val tip = way - side * .9
                val mid = Dot(root.x + cos(way) * far * .6, root.y + sin(way) * far * .6, 1.2)
                val end = Dot(mid.x + cos(tip) * far * .6, mid.y + sin(tip) * far * .6, .9)
                val twig = listOf(Dot(root.x, root.y, 1.7), mid, end)
                paint(if (small) Part.THREAD else Part.FIN, null, { limb(twig, true) }) { if (small) c.outline else c.fin[0] }
            }
        }
        if (spiny && !tiny) for (k in 2..9) for (side in intArrayOf(-1, 1)) {
            val root = line[k]
            val way = atan2(line[k].y - line[k - 1].y, line[k].x - line[k - 1].x) + side * 1.15
            val end = Dot(root.x + cos(way) * (8 - k * .4), root.y + sin(way) * (8 - k * .4), .4)
            paint(Part.THREAD, null, { limb(listOf(Dot(root.x, root.y, .4), end)) }) { if (small) c.outline else c.fin[1] }
        }
        paint(shape = { limb(line, true) }) {
            val far = hypot(x - 50, y - 50)
            val ring = (far / 4.2).toInt() % 2 == 0
            when {
                length >= 34 && ring -> if (p.pat == Pattern.none) c.back[0] else c.pattern
                length < 34 && far.toInt() % 12 < 4 -> c.back[0]
                else -> c.back[2]
            }
        }
    }
    paint(shape = { oval(50.0, 50.0, 11.5, 11.5) }) { marked(domed(), 23.0) }
    if (!small) for (i in 0 until 5) {
        val a = -PI / 2 + .2 + i * 2 * PI / 5
        crease(listOf(Dot(50.0, 50.0), Dot(50 + cos(a) * 8, 50 + sin(a) * 8)), c.belly[0], false)
    }
}

private fun Pen.urchin() {
    val ball = when (variant) {
        1 -> 19.0
        2 -> 22.0
        else -> 33.0
    }
    val far = 50.0
    val spines = when {
        variant == 2 -> if (small) 9 else 13
        variant == 1 -> if (small) 13 else 25
        else -> if (small) 15 else 31
    }
    tall = 1.0
    val high = .55 + .45 * p.deep
    for (i in 0 until spines) {
        val a = (i + .25) * 2 * PI / spines + beat * .04
        val reach = far * (if (variant == 0) .9 + .1 * hash(i * 7 + 3) else .82 + .18 * hash(i * 7 + 3))
        val low = sin(a) > .25
        val root = Dot(50 + cos(a) * ball * .8, 50 + sin(a) * ball * .8 * high, if (variant == 2) 3.4 else 1.5)
        val end = Dot(50 + cos(a) * reach, 50 + sin(a) * reach * (.9 * high + .1), if (variant == 2) 2.8 else .5)
        val thin = variant == 1 || small
        paint(if (thin && variant != 2) Part.THREAD else Part.FIN, if (thin) null else c.outline, { limb(listOf(root, end)) }) {
            when {
                variant == 2 -> if ((hypot(x - 50, y - 50) / 5).toInt() % 2 == 0) c.fin[1] else c.fin[0]
                low -> c.fin[1]
                else -> c.fin[0]
            }
        }
    }
    paint(shape = { oval(50.0, 50.0, ball, ball * .94 * high) }) {
        val shade = hypot(x - 50 + ball * .3, (y - 50) / high + ball * .4) / ball + if ((px + py) and 1 == 1) .06 else -.06
        marked(if (shade < .62) c.back[2] else if (shade < 1.15) c.back[1] else c.back[0], ball * 2)
    }
    // Rows of knobs and the spines that point at the viewer.
    if (tiny) return
    val rows = if (small) 3 else 5
    for (r in 0 until rows) {
        val y = 50 + (r - (rows - 1) / 2.0) * ball * 1.5 / rows * high
        val half = ball * .86 * Math.sqrt(maxOf(0.0, 1 - Math.pow((y - 50) / (ball * high), 2.0)))
        val count = maxOf(1, (half * 2 / (if (small) 13 else 9)).toInt())
        for (i in 0..count) {
            val x = 50 - half + half * 2 * (i + if (r % 2 == 0) 0.0 else .5) / count
            if (x > 50 + half) continue
            if (variant == 0 && !small) {
                val lean = (x - 50) * .22
                crease(listOf(Dot(x, y), Dot(x + lean, y - 5 + (y - 50) * .2)), c.fin[0], false)
                speck(x, y, .8, c.back[0])
            } else {
                speck(x, y, if (variant == 2) 2.2 else 1.0, if (variant == 2) c.fin[0] else c.belly[0])
            }
        }
    }
}

private fun Pen.seaCucumber() {
    val crown = variant == 2
    val thorny = variant == 1
    // The crown of the mouth.
    val arms = if (crown) 7 else 5
    for (i in 0 until arms) {
        val a = (i - (arms - 1) / 2.0) * (if (crown) .36 else .38) + beat * .08
        val long = if (crown) 25.0 else 15.0
        val root = Dot(86.0, 47.0, 1.8)
        val end = Dot(86 + cos(a) * long, 47 + sin(a) * long * 1.15, 1.2)
        paint(Part.FIN, shape = { limb(listOf(root, end)) }) { if (i % 2 == 0) c.fin[0] else c.fin[1] }
        if (crown && !small) for (k in intArrayOf(2, 3)) for (side in intArrayOf(-1, 1)) {
            val from = Dot(86 + cos(a) * long * k * .3, 47 + sin(a) * long * 1.15 * k * .3, .7)
            val to = Dot(from.x + cos(a + side * .9) * 5, from.y + sin(a + side * .9) * 5, .6)
            paint(Part.FIN, null, { limb(listOf(from, to)) }) { c.fin[0] }
        }
    }
    val line = spine(90, 45, 6, 6, 80, 47, 12, 12, 62, 50, 15.5, 14, 42, 51, 16, 13.5, 22, 48, 14, 13, 6, 40, 8, 8)
    // Warts or thorns that stand out from the back, tube feet below.
    val bumps = if (small) 5 else 9
    for (i in 0 until bumps) {
        val k = (i + .5) / bumps
        val x = 12 + k * 68
        val top = 50 - (if (k < .12) 16.0 else 15.2)
        if (thorny) {
            paint(shape = {
                if (tiny) {
                    if (i % 2 == 0) limb(dots(x, top + 4, x, top - 7))
                } else {
                    area(dots(x - 3.4, top + 4, x - 1, top - 8, x + 3.4, top + 4), false)
                }
            }) { if (v < .5) c.fin[0] else c.back[1] }
        } else if (!tiny) {
            paint(rim = null, shape = { oval(x, top - .4, 2.8, 3.4) }) { c.back[1] }
        }
        if (!tiny) leg(thick(x, 62, 1.5, x + beat * 2 - 1, 68.5, 1.4))
    }
    paint(shape = { body(line) }) { marked(lit(), 84.0) }
    if (!tiny) for (i in 0 until bumps * 2) {
        val x = 14 + (i + .5) / (bumps * 2) * 66
        val y = if (i % 2 == 0) 45.0 else 53.0
        speck(x, y, 1.1, if (thorny) c.fin[0] else c.back[0])
        if (!small) speck(x + .8, y - 1.6, .6, c.belly[0])
    }
}

// ---- clams and snails ----

private fun Pen.clam() {
    when (variant) {
        1 -> {
            // The far valve shows its rim above the near one.
            val count = if (small) 6 else 9
            fun fan(lift: Double, r: Double) = (0..count * 2).map { i ->
                val a = PI * (.9 - .8 * i / (count * 2.0))
                val far = r * (if (i % 2 == 1) 1.03 else .96) * (.88 + .12 * sin(a))
                Dot(50 + cos(a) * far * 1.1, 82 - sin(a) * far * 1.3 - lift)
            }
            paint(shape = { area(fan(3.0 + beat * 2, 52.0) + dots(56, 80, 44, 80)) }) { if (v < .3) c.belly[1] else c.fin[1] }
            if (!small) for (i in 1 until count) {
                val a = PI * (.9 - .8 * i / count)
                val far = 49.5 * (.88 + .12 * sin(a))
                speck(50 + cos(a) * far * 1.1, 80.5 - sin(a) * far * 1.3, 1.0, Tone.sea)
            }
            paint(shape = { area(dots(30, 74, 70, 74, 67, 86, 33, 86), false) }) { if (v > .5) c.fin[1] else c.back[2] }
            paint(shape = { area(fan(0.0, 48.0) + dots(56, 84, 50, 86, 44, 84)) }) {
                val a = atan2((82 - y) / 1.3, (x - 50) / 1.1)
                val far = hypot((x - 50) / 1.1, (82 - y) / 1.3) / 48
                val rib = ((a / PI - .1) / .8 * count + 20) % 1.0
                val wide = far * 55 * s * PI * .8 / count
                val base = when {
                    far > .82 -> c.back[1]
                    far > .5 -> c.back[2]
                    far > .24 -> c.belly[1]
                    else -> c.belly[0]
                }
                val ring = p.pat != Pattern.none && ((far * 5.5) % 1.0) < .22
                when {
                    wide > 2.6 && rib < 1.1 / wide -> c.back[0]
                    ring -> c.pattern
                    wide > 5 && rib < 2.3 / wide -> c.belly[0]
                    else -> base
                }
            }
        }
        2 -> {
            // Seen from the front: two fluted valves with the coloured mantle between them.
            val folds = 4
            fun wave(y: Double, high: Double, left: Double, right: Double) = (0..folds * 4).map { i ->
                val k = i / (folds * 4.0)
                Dot(left + (right - left) * k, y - cos(k * folds * 2 * PI) * high * -1 - sin(k * PI) * 5)
            }
            paint(shape = { area(wave(30.0, 5.0, 6.0, 94.0) + dots(92, 56, 8, 56), false) }) { if (v < .3) c.belly[0] else c.belly[1] }
            paint(Part.FIN, shape = { area(wave(38.0 - beat, 5.0, 4.0, 96.0) + dots(95, 62, 5, 62), false) }) {
                val spot = hypot((x + 200) % 11 - 5.5, ((y - cos(x / 98 * folds * 2 * PI) * 5 + 200) % 9 - 4.5) * 1.2)
                if (n > 6 && v < 2 / n) c.fin[1] else if (!small && spot < 1.6) c.pattern else if (!small && spot < 3) c.fin[1] else c.fin[0]
            }
            if (!small) crease(dots(30, 46, 50, 42, 70, 46), c.outline)
            paint(shape = {
                area(wave(60.0, 8.0, 1.0, 99.0) + dots(96, 72, 88, 82, 72, 90, 50, 92, 28, 90, 12, 82, 4, 72), false)
            }) {
                val k = ((x - 50) / (1 + (y - 50) * -.006) + 50 - 1) / 98 * folds
                val fold = (k + 8) % 1.0
                val base = if (fold < .12 || fold > .9) c.back[0] else if (fold < .35) c.back[1] else if (fold < .7) c.back[2] else c.back[1]
                val scale = ((y + sin(fold * PI) * 5) / 8.5) % 1.0
                if (length >= 34 && scale * 8.5 * s < 1.1) c.belly[0] else if (v > .9) c.back[0] else base
            }
        }
        else -> {
            // The foot, the far valve, the near valve.
            paint(Part.FIN, shape = { area(dots(66, 60, 88, 62, 101 - beat * 4, 74, 92, 80, 76, 74, 62, 70)) }) { if (v > .55) c.fin[1] else c.fin[0] }
            val shell = dots(4, 50, 10, 38, 22, 29, 34, 26, 52, 28, 74, 33, 90, 42, 97, 52, 90, 62, 72, 70, 48, 73, 24, 70, 9, 61)
            paint(shape = { area(shell.moved(1.0, 4.0)) }) { c.belly[1] }
            paint(shape = { area(shell) }) {
                val x0 = x - 30
                val y0 = y - 28
                // Growth lines are smaller copies of the edge around the beak of the shell.
                val far = maxOf(hypot(x0 / (if (x0 > 0) 67.0 else 27.0), y0 / 45.0), .0)
                val base = lit()
                val lines = if (small) 2.6 else 4.6
                val line = (far * lines) % 1.0
                val made = marked(base, 92.0, .92)
                if (made == base && !tiny && far > .25 && line * 44 / lines * s < 1.0) c.back[0] else made
            }
            paint(shape = { oval(29.0, 28.0, 7.0, 4.0, 10.0) }) { c.back[1] }
        }
    }
}

private fun Pen.snail() {
    // The far tentacle, the foot, the shell, the head's near side.
    feeler(88, 62, 95, 52, 101, 47)
    paint(Part.FIN, shape = {
        area(dots(2 + beat * 4, 82, 16, 76, 34, 72, 60, 68, 78, 60, 90, 60, 98, 67, 97, 75, 90, 81, 96, 85, 60, 86, 20, 86))
    }) {
        when {
            y > 81.5 -> c.fin[1]
            n > 8 && v > .16 && v < .16 + 1.4 / n && x > 80 -> c.highlight
            (px + py) and 1 == 0 && v > .55 -> c.fin[1]
            else -> c.fin[0]
        }
    }
    when (variant) {
        1 -> {
            paint(shape = { oval(47.0, 45.0, 33.0, 31.0) }) { marked(lit(), 66.0) }
            if (tiny) crease(listOf(Dot(40.0, 45.0), Dot(54.0, 45.0)), c.outline, false) else coil(48.0, 45.0, 25.0, if (small) 1.5 else 2.4, .12)
        }
        2 -> {
            paint(shape = { oval(19.0, 19.0, 7.0, 6.0, 40.0) }) { lit(false) }
            paint(shape = { oval(27.0, 26.0, 14.0, 12.0, 40.0) }) { lit(false) }
            globe(48.0, 46.0, 31.0)
        }
        else -> spire(64.0, 52.0, -4.0, 14.0, 24.0)
    }
    // The opening of the shell over the neck.
    if (!small) paint(shape = { limb(thick(72, 42, 2.2, 78, 54, 2.4, 73, 66, 2.2), true) }) { c.belly[0] }
    feeler(92, 63, 100, 56, 107, 54)
    bead(91.0, 65.0, 2.2)
}
