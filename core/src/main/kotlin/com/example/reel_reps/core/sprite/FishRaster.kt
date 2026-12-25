package com.example.reel_reps.core.sprite

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.sqrt

/**
 * The fish generator of UI spec 5.2, step by step and number by number: the odd constants are the
 * mockup's. Sines and powers come from StrictMath, so that the phone draws the pixels the tests check.
 */
internal object FishRaster {
    /** [length] is the body's, without the tail. Fish face right. */
    fun raster(recipe: Recipe, length: Int, look: SpriteLook = SpriteLook()): Sprite =
        FishDrawing(recipe, maxOf(length, 1), look).draw()

    /** A smooth curve through [points], of which there are at least two. */
    fun curve(points: List<Pair<Double, Double>>, t: Double): Double {
        val last = points.lastIndex
        if (t <= points[0].first) return points[0].second
        if (t >= points[last].first) return points[last].second
        var i = 0
        while (t > points[i + 1].first) i++
        fun slope(from: Int, to: Int) = (points[to].second - points[from].second) / (points[to].first - points[from].first)
        fun slopeAt(j: Int) = when {
            j <= 0 -> slope(0, 1)
            j >= last -> slope(last - 1, last)
            else -> slope(j - 1, j + 1)
        }
        val h = points[i + 1].first - points[i].first
        val s = (t - points[i].first) / h
        val s2 = s * s
        val s3 = s2 * s
        return (2 * s3 - 3 * s2 + 1) * points[i].second + (s3 - 2 * s2 + s) * h * slopeAt(i) +
            (-2 * s3 + 3 * s2) * points[i + 1].second + (s3 - s2) * h * slopeAt(i + 1)
    }

    /** The seeded chance of all art, from 0 to 1. */
    fun rnd(seed: Int): Double {
        var n = (seed xor 61 xor (seed ushr 16)) * 9
        n = n xor (n ushr 4)
        n *= 0x27d4eb2d
        n = n xor (n ushr 15)
        return n.toUInt().toDouble() / 4294967296.0
    }
}

private class FishDrawing(private val r: Recipe, private val length: Int, private val look: SpriteLook) {
    private class Spot(val t: Double, val v: Double, val r: Double)

    private val l = length.toDouble()
    private val col = if (look.shiny) (r.shiny ?: Colours.GenericShiny).over(r.c) else r.c
    private val tailLength = r.tail.len * if (look.shortTail) .8 else 1.0

    /** The row of the midline, and the column just before the snout. */
    private val cy: Int
    private val x1: Int
    private val width: Int
    private val height: Int
    private val canvas: SpriteCanvas

    init {
        var up = 0.0
        var down = 0.0
        var t = 0.0
        while (t <= 1) {
            up = maxOf(up, top(t) - mid(t))
            down = maxOf(down, bot(t) + mid(t))
            t += .02
        }
        val finUp = r.fins.filter { !it.d }.flatMap { it.h }.maxOrNull() ?: 0.0
        val finDown = r.fins.filter { it.d }.flatMap { it.h }.maxOrNull() ?: 0.0
        up = maxOf(up + maxOf(.02, finUp), r.tail.h + .06)
        down = maxOf(down + maxOf(.02, finDown), r.tail.h + .06, r.pec?.drop ?: 0.0)
        width = ceil(l * (1 + tailLength)).toInt() + 6
        cy = ceil(up * l).toInt() + 2
        height = cy + ceil(down * l).toInt() + 3
        x1 = width - 3
        canvas = SpriteCanvas(width, height)
    }

    fun draw(): Sprite {
        r.fins.forEach(::fin)
        tail()
        body()
        finlets()
        r.threads.forEach(::thread)
        if (length >= 30 && !r.nogill) gill()
        mouth()
        r.pec?.let(::pectoral)
        (r.eyes ?: listOf(r.eye)).forEach(::eye)
        return canvas.finish(col.outline, look, col.finOutline)
    }

    private fun top(t: Double) = FishRaster.curve(r.top, t)
    private fun bot(t: Double) = FishRaster.curve(r.bot, t)
    private fun mid(t: Double) = r.wave?.let {
        it.amplitude * StrictMath.sin(t * it.cycles * 6.283 + it.phase) * minOf(1.0, t * 2 + .35)
    } ?: 0.0

    /** Where column [x] is along the body, and the row of the midline at [t]. */
    private fun along(x: Int) = (x1 - x - .5) / l
    private fun midRow(t: Double) = cy + mid(t) * l

    private fun column(t: Double) = floor(x1 - t * l).toInt()
    private fun row(t: Double, v: Double) = floor(midRow(t) - top(t) * l + v * (top(t) + bot(t)) * l).toInt()

    /** One pixel along the border stays free. What falls on it or outside is left out, as in the mockup. */
    private fun put(x: Int, y: Int, part: Part, c: Tone) {
        if (x > 0 && y > 0 && x < width - 1 && y < height - 1) canvas.put(x, y, c, part)
    }

    private fun recolour(x: Int, y: Int, c: Tone) {
        if (canvas.partAt(x, y) == Part.BODY) canvas.put(x, y, c)
    }

    private fun fin(f: Fin) {
        val (fill, rayColour) = f.c ?: col.fin
        val step = f.ray?.takeIf { it > 0 } ?: if (length > 44) 3 else 2
        for (x in 1 until width - 1) {
            val t = along(x)
            val onBody = t.coerceIn(0.0, 1.0)
            val base = if (f.d) midRow(onBody) + bot(onBody) * l else midRow(onBody) - top(onBody) * l
            for (y in 1 until height - 1) {
                val k = (if (f.d) y + .5 - base else base - y - .5) / l
                if (k < -.04) continue
                val swept = t - f.sw * maxOf(0.0, k)
                val u = (swept - f.a) / (f.b - f.a)
                if (u < 0 || u > 1) continue
                val isRay = floor((swept - f.a) * l + .01).toInt() % step == 0
                var h = profile(f.h, u)
                if (f.sp != null && !isRay) h *= f.sp
                if (k <= h) put(x, y, Part.FIN, if (isRay) rayColour else if (f.edge != null && k > h - 1.6 / l) f.edge else fill)
            }
        }
    }

    private fun profile(h: List<Double>, u: Double): Double {
        if (h.size < 2) return h.firstOrNull() ?: 0.0
        val f = u * (h.size - 1)
        val i = minOf(h.size - 2, f.toInt())
        return h[i] + (h[i + 1] - h[i]) * (f - i)
    }

    private fun tail() {
        val g = r.tail
        val (fill, rayColour) = g.c ?: col.fin
        val root = maxOf(.6 / l, (top(1.0) + bot(1.0)) / 2)
        val yc = midRow(1.0) + (bot(1.0) - top(1.0)) / 2 * l
        for (x in 1 until width - 1) {
            val s = (along(x) - .96) / (tailLength + .04)
            if (s < 0 || s > 1) continue
            val outer: Double
            var notch = -1.0
            when (g.k) {
                TailKind.fork -> {
                    outer = root + (g.h - root) * StrictMath.pow(s, .85)
                    if (s > g.n) notch = g.h * .92 * (s - g.n) / (1 - g.n)
                }
                TailKind.lunate -> {
                    outer = root + (g.h - root) * StrictMath.pow(s, .75)
                    if (s > .3) notch = g.h * StrictMath.pow((s - .3) / .7, .62) * .97
                }
                TailKind.round -> {
                    val closing = maxOf(0.0, (s - .55) / .47)
                    outer = (root + (g.h - root) * StrictMath.sin(minOf(1.0, s * 1.5) * 1.571)) * sqrt(1 - closing * closing)
                }
                TailKind.trunc -> {
                    outer = root + (g.h - root) * s
                    if (s > .8) notch = g.h * .5 * (s - .8) / .2
                }
            }
            for (y in 1 until height - 1) {
                val d = abs(y + .5 - yc) / l
                if (d > outer || d < notch) continue
                val isRay = nearest((y + .5 - yc) / (1 + s * 1.4)) % 2 == 0 && s > .25
                put(x, y, Part.TAIL, if (g.edge != null && s > .8) g.edge else if (isRay) rayColour else fill)
            }
        }
    }

    /** Banded shading with a checker row where bands meet, then pattern, spots, marks and head over it. */
    private fun body() {
        val ramp = col.ramp
        val spots = r.spots?.let { s ->
            List(s.n) { i ->
                Spot(
                    .24 + FishRaster.rnd(s.seed + i * 31) * .68,
                    s.vMin + FishRaster.rnd(s.seed + i * 57 + 9) * (s.vMax - s.vMin),
                    s.r * (.7 + FishRaster.rnd(s.seed + i * 83) * .6),
                )
            }
        }.orEmpty()
        for (x in 1 until width - 1) {
            val t = along(x)
            if (t < 0 || t > 1) continue
            val y0 = nearest(midRow(t) - top(t) * l)
            val y1 = maxOf(y0 + 1, nearest(midRow(t) + bot(t) * l))
            val n = y1 - y0
            for (y in y0 until y1) {
                val v = if (n < 2) .5 else (y - y0 + .5) / n
                val checker = if (n > 7) (if ((x + y) and 1 != 0) .55 else -.55) / n else 0.0
                var band = 0
                while (band < 4 && v + checker > r.th[band]) band++
                var c = ramp[band]
                if (n > 6 && v > .2 && v < .2 + 1.7 / n && t > .16 && t < .66 && !(t > .45 && t < .5)) c = col.highlight
                if (patterned(x, y, y - y0, n, t, v)) c = col.pattern
                if (spots.any { within((t - it.t) * l, (v - it.v) * n, maxOf(.75, it.r * l)) }) c = col.pattern
                for (m in r.marks) {
                    val dx = (t - m.t) * l / m.w
                    val dy = (v - m.v) * n
                    val away = sqrt(dx * dx + dy * dy)
                    val radius = maxOf(.9, m.r * l)
                    if (away < radius) c = m.c else if (m.ring != null && away < radius + 1.1 && length > 30) c = m.ring
                }
                val head = r.head
                if (head != null && t < head.tEnd + .04 * StrictMath.sin(v * 3.1) && band < 3) {
                    c = if (band > 1) head.colour2 else head.colour
                }
                put(x, y, Part.BODY, c)
            }
        }
    }

    private fun within(dx: Double, dy: Double, radius: Double) = dx * dx + dy * dy < radius * radius

    /** Whether the pattern covers this pixel, the [down]th of the [n] in its column. */
    private fun patterned(x: Int, y: Int, down: Int, n: Int, t: Double, v: Double): Boolean = when (r.pat) {
        Pattern.waves -> v < .48 && StrictMath.sin((t * 13 + StrictMath.sin(v * 9 + t * 3) * .28) * 6.283) > .15 && t > .13
        Pattern.lines -> n > 5 && v > .14 && v < .74 && down % (if (n > 10) 3 else 2) == 1 && t > .2
        Pattern.band -> v > .4 && v < .4 + maxOf(.1, 1.4 / n) && t > .18
        Pattern.bars -> t > .24 && t < .94 && v < .82 && (t * 7.2) % 1 < .36
        Pattern.zebra -> t > .2 && t < .96 && (t * 5.5 + StrictMath.sin(v * 4) * .12) % 1 < .4
        Pattern.net -> n > 7 && v > .1 && v < .8 && t > .22 && ((x + y * 2) % 6 == 0 || (x - y * 2 + 600) % 6 == 0)
        Pattern.lateral -> t > .2 && abs(v - (.34 + .2 * minOf(1.0, maxOf(0.0, (t - .3) * 3)))) < .75 / n
        Pattern.swirl -> t < .42 && StrictMath.sin(t * 46 + v * 9) * StrictMath.cos(v * 13 - t * 20) > .25
        Pattern.none -> false
    }

    private fun finlets() {
        for (f in r.finlets) {
            val c = if (look.shiny) col.fin[1] else f.c
            for (i in 0 until f.n) {
                val t = f.a + (f.b - f.a) * i / maxOf(1, f.n - 1)
                val x = column(t)
                val above = nearest(midRow(t) - top(t) * l) - 1
                val below = nearest(midRow(t) + bot(t) * l)
                put(x, above, Part.FIN, c)
                put(x, below, Part.FIN, c)
                if (length > 50) {
                    put(x - 1, above, Part.FIN, c)
                    put(x - 1, below, Part.FIN, c)
                    put(x - 1, above - 1, Part.FIN, c)
                    put(x - 1, below + 1, Part.FIN, c)
                }
            }
        }
    }

    private fun thread(f: Thread) {
        val x = column(f.t)
        val y = row(f.t, f.v)
        val n = nearest(f.l * l)
        for (i in 0 until n) {
            val s = i.toDouble() / n
            put(nearest(x - f.dx * i), nearest(y + f.dy * i + f.bend * s * s * n), Part.THREAD, f.c)
        }
    }

    private fun gill() {
        var v = .2
        while (v < .82) {
            val t = r.gill + .06 * StrictMath.sin(v * 3.14) - .045
            recolour(column(t), row(t, v), col.gill)
            v += .02
        }
    }

    private fun mouth() {
        val m = r.mouth
        val from = column(m.t)
        val y = row(m.t, m.v)
        for (x in from until x1) recolour(x, nearest(y - m.up * (x - from)), col.mouth)
    }

    /** Drawn over the flank. */
    private fun pectoral(p: Pectoral) {
        val x = column(p.t)
        val y = row(p.t, p.v)
        val n = maxOf(3, nearest(p.l * l))
        val (fill, rayColour) = p.c ?: col.fin
        for (i in 0 until n) {
            val s = i / (n - 1.0)
            val w = maxOf(1, nearest(p.w * 1.45 * l * StrictMath.sin(minOf(1.0, .25 + s * 1.05) * 2.4)))
            val from = y + nearest(i * p.sl)
            for (q in 0 until w) {
                val c = when {
                    q == w - 1 || i == n - 1 -> p.edge ?: rayColour
                    p.dots != null && (i + q) % 4 == 0 -> p.dots
                    i % 3 == 2 && length > 40 -> rayColour
                    else -> fill
                }
                put(x - i, from + q, Part.FIN, c)
            }
        }
    }

    private fun eye(e: Eye) {
        val size = e.r * l
        val x = column(e.t)
        val y = row(e.t, e.v)
        fun dot(dx: Int, dy: Int, c: Tone) = put(x + dx, y + dy, Part.EYE, c)
        if (size < 30) {
            dot(0, 0, Tone.black)
            dot(-1, 0, e.c)
            if (size >= 22) {
                dot(-1, -1, e.c)
                dot(0, -1, e.c)
            }
        } else if (size < 56) {
            for (a in -1..1) for (b in -1..1) dot(a, b, if (a >= 0 && b >= 0) Tone.black else e.c)
            dot(1, -1, e.c)
            dot(0, 0, Tone.white)
            dot(1, 0, Tone.black)
        } else {
            val radius = if (size > 84) 3 else 2
            for (a in -radius until radius) for (b in -radius until radius) {
                val away = sqrt((a + .5) * (a + .5) + (b + .5) * (b + .5))
                if (away < radius + .1) dot(a, b, if (away < radius - .75) Tone.black else e.c)
            }
            dot(-1, -1, Tone.white)
        }
    }

    /** Halves go up, as in JavaScript; `kotlin.math.round` sends them to the even number. */
    private fun nearest(value: Double): Int = floor(value + .5).toInt()
}
