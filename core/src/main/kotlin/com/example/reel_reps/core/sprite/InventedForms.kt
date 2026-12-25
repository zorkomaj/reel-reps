package com.example.reel_reps.core.sprite

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The animals of the hidden water. All of them are inventions of this app.
 *
 * Each is described once, in units of roughly its own length with `y` pointing down, and drawn at the
 * scale that makes its longest side the length asked for. Details too fine for a size are left out there.
 * The markings belong to the variant: [TemplatePaint.pat] and [TemplatePaint.spots] change nothing here.
 */
object InventedForms {
    val art: Map<SpriteForm, TemplateArt> = mapOf(
        SpriteForm.rainbownautilus to drawing { nautilus(it) },
        SpriteForm.lanternjelly to drawing { jelly(it) },
        SpriteForm.leafserpent to drawing { serpent(it) },
        SpriteForm.crystalcrab to drawing { crab(it) },
        SpriteForm.mooneel to drawing { eel(it) },
        SpriteForm.islandturtle to drawing { turtle(it) },
        SpriteForm.kelpstag to drawing { stag(it) },
        SpriteForm.glassmanta to drawing { manta(it) },
        SpriteForm.bellsquid to drawing { bellsquid(it) },
        SpriteForm.emberkoi to drawing { koi(it) },
    )

    private const val SHORT_TAIL = .8
    private const val FAR = 1e9

    /** The scale comes from the long-tailed frame, so that an animal does not grow when its tail is short. */
    private fun drawing(paint: Pen.(TemplatePaint) -> Unit) = TemplateArt { length, p ->
        var scale = length.toDouble()
        var pen = Pen(scale, 1.0).apply { paint(p) }
        var tries = 0
        // Rounding makes the size jump, so a pixel too short will do, or two where one is not to be had.
        while (pen.longest() !in length - (if (tries < 3) 1 else 2)..length && tries < 12) {
            scale *= if (tries < 4) length.toDouble() / pen.longest() else if (pen.longest() > length) .98 else 1.01
            pen = Pen(scale, 1.0).apply { paint(p) }
            tries++
        }
        if (p.shortTail) pen = Pen(scale, SHORT_TAIL).apply { paint(p) }
        pen.canvas
    }

    // ---- The nautilus: a true spiral, its chambers counted along the coil from the opening inwards.

    private fun Pen.nautilus(p: TemplatePaint) {
        val c = p.c
        val growth = 2.5
        val opening = 1.12
        val big = .42
        val middleX = .4
        val middleY = .4
        val middle = big * (1 + 1 / growth) / 2
        val mouthX = middleX + cos(opening) * middle
        val mouthY = middleY + sin(opening) * middle
        val outX = sin(opening)
        val outY = -cos(opening)

        // Arms, the lower ones first.
        val arms = if (detail < 1) 4 else 7
        for (i in arms - 1 downTo 0) {
            val u = i / (arms - 1.0)
            val reach = flick * when (p.variant) {
                1 -> .22 + .1 * u
                2 -> .34 + .16 * sin(u * 3 + 1)
                else -> .22 + .05 * sin(u * PI)
            }
            val x = mouthX + outX * .1 + cos(opening) * (u - .5) * .2
            val y = mouthY + outY * .1 + sin(opening) * (u - .5) * .2
            val turn = -.75 + u * 1.45
            val dx = cos(turn)
            val dy = sin(turn)
            val droop = if (p.variant == 1) .14 * (1.1 - u) else .05
            val curl = if (p.variant == 2) (if (i % 2 == 0) .08 else -.08) else .02
            tube(
                path(x to y, x + dx * reach * .5 to y + dy * reach * .5 - curl, x + dx * reach to y + dy * reach + droop + curl),
                { s -> .02 * (1.15 - s * .6) },
                Part.FIN,
            ) { s, q -> if (p.variant == 2 && s > .8 || q > .2 || i % 2 == 1 && detail > 1) c.fin[1] else c.fin[0] }
        }
        // Head and hood.
        oval(mouthX + outX * .06, mouthY + outY * .06, .135, .125) { u, v ->
            if (v + u * .25 < -.1) (if (p.variant == 2) (if (v < -.5) c.back[1] else c.back[2]) else if (v < -.62) lighter(c.pattern) else c.pattern) else if (v > .55) c.fin[1] else c.fin[0]
        }

        // Points along the keel of the largest kind.
        if (p.variant == 2) for (i in 1..9) {
            val turn = opening + i * .5
            val r = big * growth.pow(-(turn - opening) / (2 * PI))
            leaf(middleX + cos(turn) * r * .93, middleY + sin(turn) * r * .93, turn + .5, .1 - i * .005, .034, c.fin[0], c.fin[1])
        }

        val chambers = c.ramp + c.fin
        val step = 2 * PI / (if (detail < 1) 7 else 11)
        region(middleX - .5, middleY - .5, middleX + .5, middleY + .5) { x, y, ix, iy ->
            val dx = x - middleX
            val dy = y - middleY
            val r = max(hypot(dx, dy), 1e-6)
            val turn = (atan2(dy, dx) - opening + 4 * PI) % (2 * PI)
            val across = ln(big * growth.pow(-turn / (2 * PI)) / r) / ln(growth)
            if (across < 0) return@region null
            val whorl = floor(across).toInt()
            val v = across - whorl
            val along = turn + 2 * PI * whorl
            // Light falls from above on a rounded tube.
            val lit = -dy / r * (1 - 2 * v) + checker(ix, iy) * .12
            val thick = r * (growth - 1) * scale
            if (whorl >= 3 || r * scale < 1.2 || whorl > 0 && v * thick < 1.1) return@region c.outline
            when (p.variant) {
                1 -> {
                    val ring = (along + .5 * v) / (step * .92)
                    val stripe = ring - floor(ring) < .46 && v < .8 && along > .3
                    when {
                        stripe && floor(ring).toInt() % 2 == 0 -> if (lit > .5) c.back[1] else c.back[0]
                        stripe -> if (lit < -.3) darker(c.fin[1]) else c.fin[1]
                        lit > .5 -> c.highlight
                        lit < -.35 -> c.belly[1]
                        else -> c.belly[0]
                    }
                }
                2 -> {
                    val flow = sin(along * 1.7 + v * 5 + sin(along * 3.1) * .8)
                    val curtain = sin(along * 9 + v * 2)
                    when {
                        detail > 1 && hash(ix * 131 + iy * 17) > .965 -> c.highlight
                        flow > .72 -> if (lit > .2) c.belly[1] else c.belly[0]
                        flow > .42 -> if (curtain > 0) c.belly[0] else c.back[2]
                        flow > -.15 -> c.back[2]
                        flow > -.7 -> c.back[1]
                        else -> c.back[0]
                    }
                }
                else -> {
                    val place = (along + 2.2 * v * (1 - v)) / step
                    val chamber = floor(place).toInt()
                    val tone = chambers[chamber % chambers.size]
                    val wall = (place - chamber) * step * r * scale < 1.0 && thick > 5
                    if (wall || lit < -.5) darker(tone) else if (lit > .62) lighter(tone) else tone
                }
            }
        }
        // The lip of the shell.
        val inner = big / growth
        tube(
            path(
                middleX + cos(opening) * inner to middleY + sin(opening) * inner,
                mouthX - outX * .035 to mouthY - outY * .035,
                middleX + cos(opening) * big * .97 to middleY + sin(opening) * big * .97,
            ),
            { .014 },
        ) { _, _ -> if (p.variant == 0) c.highlight else c.fin[0] }
        eye(mouthX + outX * .1 + cos(opening) * .03, mouthY + outY * .1 + sin(opening) * .03, 34.0, c.belly[0])
    }

    // ---- The lantern jelly: a bell lit from its middle.

    private fun Pen.jelly(p: TemplatePaint) {
        val c = p.c
        val globe = p.variant == 1
        val tower = p.variant == 2
        val wide = if (tower) .27 else if (globe) .37 else .38
        val tall = (if (tower) .42 else if (globe) .36 else .3) * p.deep
        val below = if (globe) .2 else if (tower) .1 else .05
        val x0 = .55
        val y0 = tall
        val count = if (detail < 1) 3 else if (globe) 8 else 6
        // Tentacles trail behind, towards the lower left.
        for (i in 0 until count) {
            val u = (i + .5) / count * 2 - 1
            val x = x0 + u * wide * .82
            val y = y0 + below * .5
            val long = (if (globe) .34 else .48) * (1 - .3 * abs(u + .2)) * flick
            val sway = if (i % 2 == 0) .035 else -.035
            val line = path(x to y, x - .05 + sway to y + long * .35, x - .12 - sway to y + long * .7, x - .22 + sway to y + long)
            tube(line, { .008 }, Part.THREAD, least = if (scale > 75) .8 else .5) { s, _ -> if ((s * 9).toInt() % 3 == 2) c.pattern else c.fin[0] }
            if (p.variant != 0 && detail > 0) line.last().let { ball(it.x, it.y, .022, c.fin[1], c.pattern) }
        }
        // Frilled arms under the middle.
        if (!globe) for (i in listOf(-1, 1, 0)) {
            val x = x0 + i * wide * .28
            val long = (.36 + .06 * i) * flick
            tube(
                path(x to y0, x - .03 to y0 + long * .4, x - .08 to y0 + long * .7, x - .15 to y0 + long),
                { s -> .042 * (1 - s * .75) + .012 * sin(s * 26 + i) },
                Part.FIN,
            ) { s, q -> if (sin(s * 26 + i) * .5 + q > .35) c.back[0] else if (q < -.3) c.belly[0] else c.fin[1] }
        }
        val lampY = y0 - tall * (if (globe) .28 else .34)
        region(x0 - wide - .05, -.1, x0 + wide + .05, y0 + below + .1) { x, y, ix, iy ->
            val u = (x - x0) / wide
            if (abs(u) >= 1) return@region null
            val round = sqrt(1 - u * u)
            val top = y0 - tall * (if (tower) (1 - abs(u).pow(2.6)).pow(.7) else round)
            val lobes = if (globe) 0.0 else .022 * abs(sin(u * PI * (if (detail < 1) 1.5 else 3.0)))
            val bottom = y0 + below * (if (globe) round else sqrt(round)) + lobes
            if (y < top || y > bottom) return@region null
            val v = (y - top) / max(bottom - top, 1e-6)
            val far = hypot(u, (y - lampY) / (tall * .95)) + checker(ix, iy) * .5 / (tall * scale)
            val edge = if (scale > 60) 2.6 else 1.3
            val hem = (bottom - y) * scale < edge
            val shine = u in -.62..-.28 && abs(hypot(u, (y - y0) / tall) - .8) * tall * scale < .9 && y < y0 - tall * .2
            when {
                shine && detail > 0 -> c.highlight
                hem && !globe -> if ((ix + 1) / 2 % 2 == 0) c.pattern else c.back[0]
                tower && abs(sin(asin(u) * 3)) * wide * scale < 1.3 && far > .34 && detail > 0 -> c.back[0]
                p.variant == 0 && detail > 0 && far > .42 && v < .8 && abs(sin(asin(u) * 4)) < .16 -> c.back[0]
                globe -> if (far > .98) c.back[2] else if (far > .8) c.back[1] else if (far > .36) c.back[0] else c.back[1]
                far < .24 -> c.highlight
                far < .44 -> c.belly[0]
                far < .6 -> if ((ix + iy) % 2 == 0) c.pattern else c.belly[0]
                far < .8 -> c.back[2]
                far < 1.0 -> c.back[1]
                else -> c.back[0]
            }
        }
        if (globe) {
            // Paths of the spheres, then the light in the middle, then the spheres themselves.
            fun x(a: Double, turn: Double) = x0 + cos(turn) * a
            fun y(b: Double, turn: Double) = lampY + sin(turn) * b + cos(turn) * .03
            if (detail > 0) for ((a, b) in listOf(.3 to .11, .2 to .2)) for (i in 0 until 140) {
                if (detail > 1 && i % 14 > 9) continue
                val turn = i / 140.0 * 2 * PI
                dot(x(a, turn), y(b, turn), c.belly[0])
            }
            ball(x0, lampY, .062, c.fin[1], c.pattern)
            sphere(x(.3, 2.75), y(.11, 2.75), .042, c.pattern)
            sphere(x(.3, .35), y(.11, .35), .032, c.highlight)
            if (detail > 0) {
                sphere(x(.2, 4.5), y(.2, 4.5), .042, c.belly[1])
                sphere(x(.2, 1.2), y(.2, 1.2), .032, c.fin[1])
                sphere(x(.3, 5.2), y(.11, 5.2), .042, c.fin[1])
            }
        }
        if (tower) {
            // The cap and ring of a lantern.
            oval(x0, 0.0, .1, .035) { _, v -> if (v < 0) c.fin[1] else c.back[0] }
            ball(x0, -.05, .025, c.pattern, c.fin[1])
        }
    }

    private fun Pen.sphere(x: Double, y: Double, r: Double, tone: Tone) = ball(x, y, r, tone, darker(tone))

    // ---- The leaf serpent.

    private fun Pen.serpent(p: TemplatePaint) {
        val c = p.c
        val thick = .054 * p.deep
        fun width(s: Double) = thick * min(1.0, .18 + s * 1.7)
        fun skin(s: Double, q: Double): Tone {
            val v = (q + 1) / 2
            val n = 2 * width(s) * scale
            val band = (s * 34) % 1
            if (n > 5 && band < .22 && v < .62) return c.back[0]
            if (n > 6 && v in .62.. .74) return if (band < .5) c.pattern else c.back[2]
            return shade(c, v, n, ix, iy)
        }
        fun leaves(line: List<At>, from: Double, to: Double, n: Int, long: Double, hang: Boolean) {
            for (i in 0 until n) {
                val s = from + (to - from) * i / max(1, n - 1)
                val at = line.at(s)
                val left = i % 2 == 0
                val side = if (left) -1 else 1
                // Leaves lie back along the body; hanging ones fall.
                val turn = if (hang) PI / 2 + .35 * side + .2 else atan2(at.dy, at.dx) + PI + side * .95
                val size = long * (.75 + .25 * sin(s * PI)) * (if (i % 3 == 0) 1.0 else flick)
                leaf(at.x, at.y, turn, size, size * .27, if (left) c.fin[0] else c.belly[0], if (left) c.back[1] else c.fin[1])
            }
        }
        val headX: Double
        val headY: Double
        when (p.variant) {
            1 -> {
                // Two coils lying over each other, the head raised out of them.
                val back = path(.02 to .62, .1 to .74, .26 to .78, .45 to .76, .62 to .68, .68 to .54, .58 to .42, .42 to .4)
                val front = path(.42 to .4, .24 to .42, .16 to .52, .26 to .62, .44 to .64, .6 to .56, .7 to .4, .7 to .24, .8 to .15)
                leaves(back, .1, .85, count(4, 7), .2, true)
                tube(back, { s -> width(s * .5) }, rim = c.outline) { s, q -> skin(s * .5, q) }
                leaves(front, .12, .62, count(3, 6), .24, true)
                tube(front, { s -> width(.5 + s * .5) }, rim = c.outline) { s, q -> skin(.5 + s * .5, q) }
                leaves(front, .74, .9, 3, .15, false)
                headX = .82
                headY = .15
            }
            2 -> {
                val body = path(.0 to .5, .12 to .38, .28 to .36, .42 to .5, .56 to .56, .7 to .42, .82 to .28, .94 to .3)
                leaves(body, .04, .88, count(6, 13), .2, false)
                tube(body, { s -> width(s) }, rim = c.outline) { s, q -> skin(s, q) }
                headX = .97
                headY = .3
            }
            else -> {
                val body = path(.12 to 1.0, .3 to .93, .42 to .78, .32 to .62, .2 to .48, .28 to .3, .46 to .2, .62 to .17)
                leaves(body, .06, .86, count(6, 12), .23, false)
                tube(body, { s -> width(s) }, rim = c.outline) { s, q -> skin(s, q) }
                headX = .66
                headY = .175
            }
        }
        // The head: a wedge with a leaf laid back over the neck.
        leaf(headX - .02, headY - thick * .7, PI + .5, .17, .04, c.belly[0], c.fin[1])
        leaf(headX - .02, headY + thick * .8, PI - .55, .11, .028, c.fin[0], c.back[1])
        region(headX - .08, headY - .1 * p.deep, headX + .14, headY + .1 * p.deep) { x, y, ix, iy ->
            val u = (x - headX + .07) / .2
            if (u !in 0.0..1.0) return@region null
            val half = thick * (1.25 - .75 * u * u)
            val v = (y - headY - u * .02 + half) / (2 * half)
            if (v !in 0.0..1.0) null else if (u > .55 && abs(v - .66) * half * 2 * scale < .5) c.outline else shade(c, v, 2 * half * scale, ix, iy)
        }
        eye(headX + .03, headY - thick * .15, 30.0, c.pattern)
    }

    // ---- The crystal crab, seen from the front.

    /** A crystal's foot, relative to the middle of the shell, its lean to the right and its length. */
    private class Facet(val x: Double, val y: Double, val lean: Double, val long: Double)

    private fun Pen.crab(p: TemplatePaint) {
        val c = p.c
        val y0 = .62
        val high = .15 * p.deep.coerceAtMost(1.2)
        for (side in listOf(-1, 1)) for (i in 2 downTo 0) {
            val x = .5 + side * (.2 - i * .03)
            val out = side * (.17 + .06 * (2 - i)) * (if (i == 1) flick * .25 + .75 else 1.0)
            tube(
                path(x to y0 + .04, x + out * .8 to y0 - .02 + i * .05, x + out * 1.15 to y0 + .13 + i * .03, x + out * 1.05 to y0 + .23 + i * .015),
                { s -> .026 * (1.1 - s * .8) },
                Part.FIN,
            ) { s, q -> if (s in .32.. .4 || q > .3) c.fin[1] else c.fin[0] }
        }
        fun crystals(half: Double, vararg facets: Facet) = facets.forEach { crystal(.5 + it.x, y0 + it.y, it.lean, it.long, half, c) }
        // Points behind the shell.
        when (p.variant) {
            1 -> crystals(.047, Facet(-.17, .0, -.5, .24), Facet(.17, .0, .5, .24), Facet(-.09, -.05, -.24, .34), Facet(.09, -.05, .24, .34), Facet(.0, -.06, .0, .44))
            2 -> crystals(.047, Facet(-.02, -.05, .12, .26), Facet(-.1, -.04, -.12, .4), Facet(-.19, .0, -.5, .28))
            else -> crystals(.036, Facet(-.13, -.04, -.3, .16), Facet(.12, -.04, .32, .18), Facet(-.01, -.06, .04, .2))
        }
        // Claws, held up.
        for (side in listOf(-1, 1)) {
            val large = if (p.variant == 2 && side > 0) 1.45 else 1.0
            val x = .5 + side * .33
            val y = y0 - .13
            tube(path(.5 + side * .2 to y0 + .05, x + side * .05 to y0 + .03, x + side * .03 to y), { .03 }) { _, q -> if (q * side < 0) c.back[2] else c.back[1] }
            claw(x + side * .02, y - .03 * large, side, .085 * large, c)
        }
        oval(.5, y0, .25, high) { u, v ->
            val n = 2 * high * scale
            val w = (v + 1) / 2
            when {
                detail > 1 && v in -.5.. .3 && hash((u * 9 + 20).toInt() * 7 + (v * 5 + 9).toInt()) > .8 -> lighter(c.back[1])
                n > 7 && w > .74 && w < .74 + 1.2 / n -> c.back[0]
                else -> shade(c, w, n, ix, iy)
            }
        }
        // Points on the shell itself.
        if (detail > 0) when (p.variant) {
            1 -> crystals(.032, Facet(-.05, -.05, -.12, .17), Facet(.06, -.05, .14, .15))
            2 -> crystals(.034, Facet(-.15, -.01, -.3, .15), Facet(-.05, -.03, .0, .17))
            else -> crystals(.026, Facet(-.16, -.03, -.35, .1), Facet(.15, -.03, .3, .11), Facet(-.06, -.05, -.08, .13), Facet(.05, -.04, .12, .1))
        }
        for (side in listOf(-1, 1)) eye(.5 + side * .07, y0 + high * .22, 32.0, c.belly[0], side)
        if (detail > 1) for (i in -1..1) dot(.5 + i * .025, y0 + high * .72, c.outline)
    }

    /** A pincer that points up, its gap on the inner side. */
    private fun Pen.claw(x: Double, y: Double, side: Int, r: Double, c: Colours) {
        oval(x, y, r, r * 1.25) { u, v ->
            val inward = -u * side
            if (v < -.05 && abs(inward - .25) < .1 - v * .22) null
            else if (v > .55) c.back[0] else if (inward > .45) c.back[1] else if (v < -.35) c.belly[0] else c.back[2]
        }
    }

    /** A six-sided point, lit on the left, that leans [lean] to the right. */
    private fun Pen.crystal(x: Double, y: Double, lean: Double, long: Double, half: Double, c: Colours) {
        val dx = sin(lean)
        val dy = -cos(lean)
        val w = max(half, .9 / scale)
        region(x - long, y - long - w, x + long, y + long) { px, py, _, _ ->
            val a = ((px - x) * dx + (py - y) * dy) / long
            val b = ((px - x) * -dy + (py - y) * dx) / w
            if (a < 0 || a > 1 || abs(b) > 1 - max(0.0, (a - .68) / .32)) return@region null
            when {
                a > .68 && b < .1 -> c.pattern
                w * scale > 3 && abs(b + .28) * w * scale < .5 -> c.highlight
                b < -.28 -> c.belly[0]
                b < .42 -> c.fin[0]
                a > .68 -> c.back[2]
                else -> c.back[1]
            }
        }
    }

    // ---- The moon eel.

    private fun Pen.eel(p: TemplatePaint) {
        val c = p.c
        val thick = if (p.variant == 0) .06 * p.deep else .066 * p.deep.coerceAtMost(1.15)
        val body = when (p.variant) {
            1 -> path(.06 to .2, .02 to .36, .12 to .52, .3 to .5, .44 to .32, .6 to .2, .78 to .24, .92 to .36)
            2 -> path(.0 to .3, .1 to .18, .22 to .2, .34 to .36, .48 to .42, .6 to .28, .74 to .16, .92 to .24)
            else -> path(.0 to .42, .14 to .46, .3 to .36, .46 to .24, .62 to .26, .76 to .36, .92 to .34)
        }
        fun width(s: Double) = thick * min(1.0, .2 + s * 2.4) * (if (s > .93) 1 - (s - .93) * 5 else 1.0)
        // One fin runs along the back, round the tail and along the belly.
        val ribbon = (if (p.variant == 2) .045 else .034) * (.6 + flick * .4)
        tube(body, { s -> if (s > .86) 0.0 else width(s) + ribbon * min(1.0, (.86 - s) * 6) }, Part.FIN, least = 0.0) { s, q ->
            if ((s * scale / 2.6).toInt() % 2 == 0 && abs(q) > .6) c.back[1] else c.fin[0]
        }
        tube(body, { s -> width(s) }, rim = if (detail > 0) c.back[0] else null) { s, q ->
            val n = 2 * width(s) * scale
            val v = (q + 1) / 2
            if (n > 5 && v > .17 && v < .17 + 1.4 / n && s in .3.. .9 && (s * 11) % 1 < .8) c.highlight else shade(c, v, n, ix, iy)
        }
        when (p.variant) {
            0 -> body.at(.52).let { moon(it.x, it.y, thick * .95, .7, c.fin[1], c.back[0]) }
            1 -> body.at(.6).let { ring(it.x, it.y, thick * .84, c.fin[1], c.back[0]) }
            else -> {
                // New to full and back again, along the whole body.
                val phases = listOf(.25, .5, .9, 3.0, -.9, -.5, -.25)
                for (i in phases.indices step (3 - detail)) body.at(.2 + i * .1).let {
                    moon(it.x, it.y, min(width(.2 + i * .1), thick) * .78, phases[i], if (i == 3) c.pattern else c.fin[1], c.back[0])
                }
            }
        }
        val head = body.last()
        eye(head.x - .035, head.y - thick * .25, 34.0, c.pattern)
        if (detail > 0) for (i in 0 until (.055 * scale).roundToInt()) onBody(head.x + thick * .6 - i / scale, head.y + thick * .32, c.outline)
        if (detail > 1) body.at(.86).let { gill -> for (i in -2..2) onBody(gill.x - abs(i) / scale * .5, gill.y + i * thick * .22, c.back[0]) }
    }

    /** A moon with a shadow [phase] radii to the side: the larger, the fuller; negative lights the other side. */
    private fun Pen.moon(x: Double, y: Double, r: Double, phase: Double, light: Tone, dark: Tone) {
        val size = max(r, 1.3 / scale)
        region(x - size, y - size, x + size, y + size) { px, py, _, _ ->
            if (hypot(px - x, py - y) > size) return@region null
            val shadow = hypot(px - x + phase * size, py - y + min(abs(phase), 1.0) * .25 * size) < size * .95
            if (!shadow || size * scale <= 1.5) light else if (size * scale > 3) dark else null
        }
    }

    private fun Pen.ring(x: Double, y: Double, r: Double, light: Tone, dark: Tone) {
        val size = max(r, 1.5 / scale)
        region(x - size, y - size, x + size, y + size) { px, py, _, _ ->
            val inside = (size - hypot(px - x, py - y)) * scale
            val line = if (size * scale > 5) 1.7 else 1.0
            if (inside < 0) null else if (inside < line) light else dark
        }
    }

    // ---- The island turtle: a garden with a very old animal under it.

    private fun Pen.turtle(p: TemplatePaint) {
        val c = p.c
        val y0 = .56
        val x0 = .44
        val wide = .34
        val high = .2 * p.deep.coerceAtMost(1.2)
        fun top(x: Double) = y0 - high * sqrt(max(0.0, 1 - ((x - x0) / wide).pow(2)))

        // Limbs of the far side and the tail.
        flipper(.62, y0 + .05, .78, y0 + .2 * (flick * .4 + .6), .045, c, far = true)
        flipper(.17, y0 + .03, .02, y0 + .12, .04, c, far = true)
        tube(path(.14 to y0 + .02, .06 to y0 + .03, .0 to y0 + .05), { s -> .025 * (1 - s * .7) }) { _, _ -> c.back[1] }

        garden(p, x0, wide, ::top)

        // Neck and head.
        tube(path(.7 to y0 + .02, .8 to y0 - .02, .88 to y0 - .05), { .055 }) { s, q ->
            if (detail > 0 && q < .2 && (s * 5) % 1 < .25) c.back[0] else if (q > .35) c.belly[1] else c.fin[0]
        }
        oval(.92, y0 - .06, .085, .066) { u, v ->
            when {
                detail > 0 && u > .25 && abs(v - .38 + u * .12) * .066 * scale < .55 -> c.outline
                v > .45 -> c.belly[1]
                v < -.45 -> darker(c.fin[0])
                detail > 1 && u < -.1 && hash(((u + 2) * 7).toInt() * 5 + ((v + 2) * 5).toInt()) > .6 -> darker(c.fin[0])
                else -> c.fin[0]
            }
        }
        eye(.94, y0 - .078, 28.0, c.belly[0])

        // Belly plate, then the dome.
        region(x0 - wide, y0 - .02, x0 + wide, y0 + .1) { x, y, _, _ ->
            val u = (x - x0) / (wide * .93)
            val depth = .075 * (1 - u * u).coerceAtLeast(0.0).pow(.6)
            if (abs(u) > 1 || y > y0 + depth) null else if (y > y0 + depth * .6) c.belly[1] else c.belly[0]
        }
        region(x0 - wide, y0 - high, x0 + wide, y0 + .04) { x, y, ix, iy ->
            val u = (x - x0) / wide
            val up = top(x)
            if (abs(u) >= 1 || y < up) return@region null
            if (y > y0 - .008) return@region if (((x + 1) * 17).toInt() % 2 == 0) c.back[2] else c.back[1]
            // Plates in two rows, their seams leaning with the dome.
            val v = (y - up) / (y0 + .035 - up)
            val place = asin(u) * 1.7 + (if (v < .5) 0.0 else .5) + 20
            val seam = abs(place - place.roundToInt()) * wide / 1.7 * scale
            when {
                detail > 0 && (seam < .6 || abs(v - .5) * high * scale < .5) -> c.back[0]
                scale > 60 && seam < 1.7 -> c.back[1]
                else -> listOf(c.back[1], c.back[1], c.back[2], c.back[1], c.back[0])[band(v, high * scale, ix, iy)]
            }
        }
        // Moss, or crust, runs over the top of the dome.
        region(x0 - wide * .86, y0 - high, x0 + wide * .86, y0) { x, y, ix, _ ->
            val depth = (.028 + .03 * hash(ix / 2 + 5) + .012 * sin(x * 40)) * (1 - ((x - x0) / wide / .86).pow(2)).coerceAtLeast(0.0)
            val v = y - top(x)
            if (v < 0 || v > depth) null else if (v * scale < 1.2) c.highlight else c.fin[1]
        }
        flipper(.24, y0 + .06, .1, y0 + .2, .05, c, far = false)
        flipper(.6, y0 + .05, .4, y0 + .3 * (flick * .5 + .5), .07, c, far = false)
    }

    private fun Pen.flipper(x0: Double, y0: Double, x1: Double, y1: Double, half: Double, c: Colours, far: Boolean) {
        val bend = if (x1 < x0) .05 else -.02
        val base = if (far) darker(c.fin[0]) else c.fin[0]
        tube(
            path(x0 to y0, (x0 + x1) / 2 + bend to (y0 + y1) / 2 + .02, x1 to y1),
            { s -> half * (.75 + .5 * sin(s * PI * .9)) * (if (s > .8) 1 - (s - .8) * 3 else 1.0) },
            rim = if (far) null else c.outline,
        ) { s, q ->
            when {
                far -> base
                q > .5 -> darker(base)
                detail > 0 && half * scale > 3 && (s * 6) % 1 < .3 && q in -.5.. .3 -> darker(base)
                q < -.6 -> c.belly[0]
                else -> base
            }
        }
    }

    private fun Pen.garden(p: TemplatePaint, x0: Double, wide: Double, top: (Double) -> Double) {
        val c = p.c
        fun weed(x: Double, long: Double, lean: Double, tone: Tone) {
            val y = top(x) + .02
            tube(
                path(x to y, x + lean * .6 to y - long * .4, x - lean * .3 to y - long * .7, x + lean to y - long * (flick * .3 + .7)),
                { s -> .013 * (1.2 - s) },
                Part.FIN,
            ) { s, _ -> if ((s * 7).toInt() % 2 == 0) tone else darker(tone) }
        }
        when (p.variant) {
            0 -> {
                // Balanced stones among eelgrass.
                val n = count(5, 10)
                for (i in 0 until n) {
                    val x = x0 + wide * (-.78 + 1.5 * i / (n - 1))
                    weed(x, .07 + .07 * hash(i + 3), if (i % 2 == 0) .03 else -.03, if (i % 3 == 0) c.back[2] else c.fin[1])
                }
                if (detail < 1) cairn(x0 + .02, top(x0) + .02, c.pattern, .11, .07) else cairn(x0 + .02, top(x0) + .02, c.pattern, .1, .074, .05, .03)
                cairn(x0 - .2, top(x0 - .2) + .03, c.pattern, .062, .04)
                if (detail > 0) littleFish(x0 + .23, top(x0) - .11, c.fin[0], c)
                if (detail > 1) littleFish(x0 - .15, top(x0) - .13, c.highlight, c)
            }
            1 -> {
                // Sponge chimneys in a meadow.
                val n = count(3, 7)
                for (i in 0 until n) weed(x0 + wide * (-.8 + 1.6 * i / (n - 1)), .13, .035, if (i % 2 == 0) c.fin[1] else c.back[2])
                for ((dx, long) in listOf(-.17 to .17, -.09 to .25, .0 to .14, .16 to .2)) {
                    val x = x0 + dx
                    val y = top(x) + .02
                    tube(path(x to y, x - .006 to y - long / 2, x to y - long), { s -> max(.03, 1.0 / scale) * (.85 + .3 * s) }) { s, q ->
                        if (s > .9) c.outline else if (q < -.3) lighter(lighter(c.pattern)) else if (q > .4) c.pattern else lighter(c.pattern)
                    }
                }
                if (detail > 0) littleFish(x0 + .08, top(x0) - .17, c.fin[1], c)
            }
            else -> {
                // Coral towers with lights in them.
                for ((i, tower) in listOf(-.23 to .15, .2 to .2, -.12 to .27, .09 to .24, -.01 to .36).withIndex()) {
                    val (dx, long) = tower
                    val x = x0 + dx
                    val y = top(x) + .02
                    val tone = if (i % 2 == 0) c.pattern else c.fin[1]
                    val half = max(.032, .9 / scale)
                    val swell = if (detail > 0) .009 else 0.0
                    tube(path(x to y, x + dx * .1 to y - long * .5, x + dx * .2 to y - long), { s -> half * (1.15 - s * .85) + swell * sin(s * long * 90) }, rim = c.outline) { s, q ->
                        val storey = (s * long * 90 / (2 * PI)) % 1
                        if (detail > 0 && storey in .2.. .5 && abs(q) < .35 && s < .85) c.highlight else if (q < -.35) lighter(tone) else if (q > .3) darker(tone) else tone
                    }
                    if (detail > 0 && i > 1) for (side in listOf(-1, 1)) {
                        val branch = y - long * (.35 + .1 * side)
                        tube(path(x + side * half * .6 to branch, x + side * .05 to branch - .02, x + side * .055 to branch - .07), { .012 }) { _, _ -> tone }
                        dot(x + side * .055, branch - .08, c.highlight)
                    }
                }
            }
        }
    }

    /** Stones on top of each other, the half widths from the lowest up. */
    private fun Pen.cairn(x: Double, y: Double, tone: Tone, vararg stones: Double) {
        val stone = lighter(tone)
        var base = y
        for ((i, half) in stones.withIndex()) {
            val r = max(half * .55, .9 / scale)
            oval(x, base - r * .8, half + 1 / scale, r + 1 / scale) { _, _ -> darker(tone) }
            oval(x + (if (i % 2 == 0) .0 else .012), base - r * .8, half, r) { u, v -> if (v < -.2 && u < .4) lighter(stone) else if (v > .4 || u > .75) tone else stone }
            base -= r * 1.75
        }
    }

    private fun Pen.littleFish(x: Double, y: Double, tone: Tone, c: Colours) {
        val s = max(.032, 1.6 / scale)
        leaf(x - s * .5, y, PI, s * 1.2, s * .55, tone, tone, widest = .95)
        oval(x, y, s, s * .55) { _, v -> if (v > .2) c.belly[0] else tone }
        if (scale > 50) dot(x + s * .5, y - s * .1, c.outline)
    }

    // ---- The kelp stag.

    private fun Pen.stag(p: TemplatePaint) {
        val c = p.c
        val stout = p.deep.coerceIn(.8, 1.2)
        // It has no hind legs: the trunk runs out into a long tail with fronds at its end.
        val trunk = path(.02 to .7, .1 to .83, .24 to .84, .36 to .7, .46 to .58, .6 to .54)
        for ((turn, long) in listOf(3.5 to .22, 4.9 to .22, 4.2 to .27)) leaf(.05, .74, turn, long * flick, .045, if (turn == 4.2) c.fin[1] else c.pattern, c.back[1])
        for (i in 0 until count(3, 6)) trunk.at(.24 + i * .52 / (count(3, 6) - 1)).let {
            leaf(it.x, it.y, atan2(it.dy, it.dx) - 2.35, .13 - i * .006, .028, if (i % 2 == 0) c.fin[1] else c.pattern, c.back[1])
        }
        leaf(.4, .7, 1.9, .2 * (flick * .5 + .5), .045, c.pattern, c.back[1])
        fun leg(vararg points: Pair<Double, Double>, far: Boolean) {
            tube(path(*points), { s -> (if (s < .3) .046 - s * .07 else .021) * stout }, least = .55) { s, q ->
                if (s > .92) c.outline else if (far) c.back[0] else if (s > .62) (if (q > .2) c.back[1] else c.fin[0]) else if (q < -.3) c.back[2] else c.back[1]
            }
            val (x, y) = points.last()
            if (detail > 0 && !far) leaf(x - .005, y - .06, PI * .8, .07, .018, c.pattern, c.pattern)
        }
        leg(.62 to .6, .72 to .7, .8 to .74, .77 to .88, far = true)
        leg(.56 to .62, .57 to .76, .59 to .86, .57 to .98, far = false)
        antler(p, .705, .235, far = true)
        // Trunk, neck and mane.
        tube(trunk, { s -> (.022 + .078 * s) * stout }, rim = c.outline) { s, q ->
            val v = (q + 1) / 2
            val fleck = detail > 1 && v in .18.. .5 && hash((s * 11).toInt() * 3 + (v * 6).toInt() * 7) > .62
            if (fleck) c.highlight else shade(c, v * .95, 2 * scale * (.022 + .078 * s), ix, iy)
        }
        tube(path(.57 to .55, .64 to .45, .68 to .35, .71 to .28), { s -> (.092 - .046 * s) * stout }) { _, q ->
            if (q > .45) c.belly[0] else shade(c, (q + 1) * .31, .1 * scale, ix, iy)
        }
        val fronds = count(3, 5)
        for (i in 0 until fronds) {
            val u = i / (fronds - 1.0)
            leaf(.655 - u * .1, .3 + u * .2, PI * .78, .12 * (flick * .5 + .5), .026, if (i % 2 == 0) c.pattern else c.fin[1], c.back[1])
        }
        leaf(.7, .26, PI * 1.08, .1, .026, c.fin[0], c.back[1])
        // Head, its muzzle pale.
        tube(path(.69 to .265, .76 to .285, .85 to .335), { s -> .052 - .026 * s }) { s, q ->
            if (s > .93) c.outline else if (q > .3 || s > .72) c.belly[0] else if (q < -.4) c.back[1] else c.back[2]
        }
        antler(p, .72, .235, far = false)
        eye(.755, .275, 27.0, c.fin[1])
    }

    private fun Pen.antler(p: TemplatePaint, x: Double, y: Double, far: Boolean) {
        val c = p.c
        val stem = if (far) c.back[1] else c.fin[0]
        val blade = if (far) c.back[1] else c.fin[1]
        val rib = if (far) c.back[0] else c.pattern
        val off = if (far) .07 else .0
        fun lamp(x: Double, y: Double, r: Double) = ball(x, y, r, if (far) c.pattern else c.fin[1], if (far) darker(c.pattern) else c.pattern)
        when (p.variant) {
            1 -> {
                // A tall lyre, a lamp at the end of every twig.
                val beam = path(x to y, x - .1 + off to y - .1, x - .11 + off * 1.6 to y - .24, x - .02 + off * 1.6 to y - .37)
                for ((i, s) in listOf(.35, .6, .82).withIndex()) {
                    val at = beam.at(s)
                    val side = if (i % 2 == 0) -1 else 1
                    tube(path(at.x to at.y, at.x + side * .07 to at.y, at.x + side * .11 to at.y - .06), { .011 }) { _, _ -> stem }
                    if (detail > 0 || i == 1) lamp(at.x + side * .11, at.y - .06, .026)
                }
                tube(beam, { s -> .02 - .008 * s }) { _, q -> if (q > .2) rib else stem }
                if (detail > 0) for (s in listOf(.25, .5, .72)) beam.at(s).let { leaf(it.x, it.y, -PI * .9, .09, .02, rib, stem) }
                beam.last().let { lamp(it.x, it.y, .032) }
            }
            2 -> {
                // Two ribbons that stream back over the shoulders, with floats along them.
                for ((i, long) in listOf(.5 * flick, .36 * flick).withIndex()) {
                    val beam = path(x to y, x - .06 to y - .1 - off + i * .04, x - long * .55 to y - .17 - off + i * .09, x - long to y - .1 - off + i * .11)
                    tube(beam, { s -> .012 + .03 * sin(s * PI) * abs(sin(s * 11)).coerceAtLeast(.35) }) { _, q -> if (abs(q) < .3) rib else blade }
                    if (detail > 0 && !far) for (s in listOf(.3, .58, .85)) beam.at(s).let { ball(it.x, it.y - .03, .02, c.fin[0], c.back[2]) }
                }
            }
            else -> {
                // Broad blades that branch like a hand.
                val beam = path(x to y, x - .05 + off to y - .09, x - .07 + off * 1.7 to y - .2)
                for ((s, turn) in listOf(.35 to -2.7, .5 to -.45, .75 to -2.35, .85 to -.75)) beam.at(s).let { leaf(it.x, it.y, turn, .17, .032, blade, rib) }
                beam.last().let { leaf(it.x, it.y + .02, -1.65, .17, .034, blade, rib) }
                tube(beam, { s -> .02 - .006 * s }) { _, q -> if (q > .2) darker(stem) else stem }
            }
        }
    }

    // ---- The glass manta, banking so that both wings show.

    private fun Pen.manta(p: TemplatePaint) {
        val c = p.c
        val span = p.deep.coerceIn(.8, 1.2)
        val y0 = .42
        val nose = .8
        val root = .34
        val drop = (if (p.variant == 2) .4 else .34) * span * (if (flick < 1) .94 else 1.0)
        val rise = (if (p.variant == 2) .32 else .27) * span
        for (lean in if (p.variant == 2) listOf(-.05, .07) else listOf(.03)) {
            tube(path(root + .05 to y0, root - .14 to y0 + lean * .3, root - .4 * flick to y0 + lean), { s -> .014 * (1.2 - s) }, Part.TAIL) { s, _ ->
                if (p.variant == 1 && (s * 9).toInt() % 2 == 0) c.back[1] else c.back[0]
            }
        }
        fun wing(size: Double, down: Int, tipX: Double) = region(0.0, y0 - .5, 1.0, y0 + .6) { x, y, ix, iy ->
            val k = (y - y0) * down / size
            if (k !in -.05..1.0) return@region null
            val w = max(k, 0.0)
            // The leading edge bulges, the trailing edge is hollow.
            val lead = nose - .06 + (tipX - nose + .06) * w.pow(1.7)
            val scallop = if (p.variant == 2) .022 * abs(sin(w * PI * 4)) else 0.0
            val trail = root + (tipX - root) * w.pow(.62) + .1 * sin(w * PI) * (if (p.variant == 0) .7 else 1.0) - scallop
            if (x > lead || x < trail) return@region null
            val chord = max(lead - trail, 1e-6)
            val u = (lead - x) / chord
            val front = (lead - x) * scale * .8
            val clear = w * .95 + u * .2 + checker(ix, iy) * .07
            when (p.variant) {
                1 -> {
                    // Panes between pale frames.
                    val bars = abs(sin(w * PI * 3)) / PI / 3 * size * scale
                    val rows = abs(u - .5) * chord * scale
                    val frame = front < 1.2 || (x - trail) * scale < 1.1 || detail > 0 && w > .1 && (bars < .62 || rows < .62 && w < .72)
                    val pane = (w * 3).toInt() + (if (u > .5) 1 else 0)
                    if (frame) c.fin[0] else if (detail > 1 && (ix + iy) % 9 < 2 && u > .1) c.pattern else if (pane % 2 == 0) c.back[2] else c.belly[0]
                }
                2 -> {
                    val star = if (detail > 0 && w > .08) hash(ix * 37 + iy * 101) else 0.0
                    when {
                        front < 1.0 -> if (down < 0) c.back[1] else c.fin[0]
                        star > .955 -> c.highlight
                        star > .925 -> c.pattern
                        (x - trail) * scale < 1.3 -> c.fin[1]
                        else -> c.ramp[if (clear < .34) 0 else if (clear < .66) 1 else if (clear < .92) 2 else 3]
                    }
                }
                else -> {
                    val vein = detail > 0 && w > .15 && abs(sin(u * PI * 3 + .4)) * chord / PI / 3 * scale < .45
                    val glint = detail > 0 && w in .3.. .72 && abs(u - .3 - w * .1) * chord * scale < .8
                    when {
                        front < 1.0 -> if (down < 0) c.back[1] else c.fin[0]
                        glint -> c.highlight
                        vein && clear < .75 -> c.back[if (clear < .5) 0 else 1]
                        clear < .3 -> c.back[1]
                        clear < .55 -> c.back[2]
                        clear < .8 -> if (checker(ix, iy) > 0 && detail > 0) c.back[2] else c.belly[0]
                        else -> c.belly[1]
                    }
                }
            }
        }
        wing(rise, -1, .4)
        wing(drop, 1, .3)
        // Two lobes that scoop at the mouth.
        val lobe = if (p.variant == 2) .16 else .11
        leaf(nose - .03, y0 - .03, -.3, lobe, .02, c.back[0], c.back[0])
        leaf(nose - .04, y0 + .04, .1, lobe * 1.15, .022, c.back[1], c.back[0])
        // The trunk lies over the wings.
        region(root - .05, y0 - .12, nose + .03, y0 + .13) { x, y, ix, iy ->
            val u = (x - root + .03) / (nose - root + .04)
            if (u !in 0.0..1.0) return@region null
            val half = .092 * sin(PI * (.06 + .8 * u)).pow(.8)
            val v = (y - y0 + half) / (2 * half)
            if (v !in 0.0..1.0) return@region null
            val n = 2 * half * scale
            when {
                n > 5 && v > .2 && v < .2 + 1.5 / n && u in .25.. .85 && (u * 9) % 1 < .8 -> c.highlight
                detail > 1 && p.variant == 0 && u in .3.. .66 && hypot((u * 12) % 1 - .5, (v - .5) * 1.6) < .24 -> c.belly[1]
                else -> shade(c, v * .72, n, ix, iy)
            }
        }
        eye(nose - .045, y0 + .02, 28.0, c.belly[0])
        if (detail > 1) for (i in 0..2) {
            val x = nose - .17 - i * .035
            tube(path(x to y0 + .03, x - .01 to y0 + .065), { .004 }) { _, _ -> c.back[0] }
        }
    }

    // ---- The bell squid, laid along an axis from the crown of its bell to its arms.

    private fun Pen.bellsquid(p: TemplatePaint) {
        val c = p.c
        val wideBell = p.variant == 1
        val tower = p.variant == 2
        val tilt = if (tower) .46 else if (wideBell) .5 else .42
        val long = if (tower) .58 else if (wideBell) .42 else .4
        val half = if (tower) .19 * sqrt(p.deep) else (if (wideBell) .27 else .2) * p.deep.coerceAtMost(1.2)
        val ax = cos(tilt)
        val ay = sin(tilt)
        fun on(a: Double, b: Double) = .1 + a * ax - b * ay to .2 + a * ay + b * ax
        fun profile(a: Double): Double = when (p.variant) {
            1 -> (1 - (1 - min(1.0, a / .4)).pow(2.2)).pow(.6) * .56 + .44 * a.pow(3.2)
            2 -> sin(min(1.0, a / .8) * PI / 2).pow(.85) * .85 + .15 * a.pow(6)
            else -> (1 - (1 - min(1.0, a / .55)).pow(2.4)).pow(.55) * (.9 + .1 * a)
        }
        // Ears of the crown.
        for (side in listOf(-1, 1)) {
            val size = (if (tower) .2 else if (wideBell) .17 else .15) * (flick * .4 + .6)
            val (x, y) = on(long * (if (tower) .2 else .12), side * half * .3)
            leaf(x, y, tilt + side * (if (tower) 2.0 else 2.2), size + half * .4, size * .42, c.fin[0], c.fin[1])
        }
        // Arms, and two clappers that reach further.
        val arms = if (detail < 1) 3 else 5
        for (i in 0 until arms) {
            val b = (i / (arms - 1.0) * 2 - 1) * .075
            val reach = (if (p.variant == 0) .2 else .24) * flick * (1 - abs(b) * 1.5)
            val foot = long + .06
            tube(
                path(on(foot, b), on(foot + reach * .55, b * 1.9), on(foot + reach, b * 1.6 - .02)),
                { s -> .021 * (1.15 - s * .75) },
                Part.FIN,
            ) { s, q -> if (detail > 0 && s > .3 && (s * 8).toInt() % 2 == 0 && q > 0) c.highlight else c.belly[i % 2] }
        }
        for (side in listOf(-1, 1)) {
            val reach = (if (tower) .36 else if (wideBell) .33 else .3) * flick
            val line = path(on(long, side * .05), on(long + reach * .5, side * .15), on(long + reach, side * .1))
            tube(line, { .009 }, Part.THREAD) { _, _ -> c.fin[1] }
            line.last().let { ball(it.x, it.y, .034, c.pattern, darker(c.pattern)) }
        }
        // The head under the rim.
        on(long + .035, .0).let { (x, y) -> oval(x, y, .1, .1) { _, v -> if (v < -.3) c.back[1] else if (v > .4) c.belly[1] else c.belly[0] } }
        // The bell.
        region(-.3, -.3, 1.1, 1.1) { px, py, ix, iy ->
            val a = ((px - .1) * ax + (py - .2) * ay) / long
            val b = (py - .2) * ax - (px - .1) * ay
            if (a !in 0.0..1.0) return@region null
            val r = max(half * profile(a), 1e-6)
            val q = b / r
            if (abs(q) > 1) return@region null
            val v = (q + 1) / 2
            val n = 2 * r * scale
            val toRim = (1 - a) * long * scale
            val rim = max(1.2, .03 * scale)
            when {
                toRim < rim -> if (wideBell) c.fin[0] else c.pattern
                detail > 0 && toRim < rim + 1 -> c.back[0]
                tower && detail > 0 -> {
                    // Tall windows between ribs, each row of panes in its own order.
                    val place = (asin(q) / PI + .5) * 4
                    val rib = abs(place - place.roundToInt()) * r * PI / 4 * scale * cos(asin(q)).coerceAtLeast(.3)
                    val rows = if (scale > 60) 4 else 3
                    val row = a * rows + .16 * cos((place - floor(place) - .5) * PI)
                    val lead = (row - floor(row)) * long / rows * scale
                    val glass = listOf(c.belly[0], c.fin[1], c.fin[0], c.back[2], c.pattern, c.belly[1])
                    val tone = glass[(floor(place).toInt() * 2 + floor(row).toInt() * 3) % glass.size]
                    if (rib < .55 || lead < 1.0) c.back[0] else if (a < .16) c.back[1] else if (q < -.55) darker(tone) else tone
                }
                n > 6 && v > .2 && v < .2 + 1.8 / n && a in .22.. .8 && !(a > .56 && a < .63) -> c.highlight
                p.variant == 0 && detail > 0 && a in .3.. .72 && dimple(a * long, b) -> c.back[0]
                wideBell && detail > 0 && a in .78.. .84 -> c.fin[1]
                wideBell && detail > 0 && a in .16.. .74 && v < .75 && dimple(a * long, b) && hash((a * long / .06).toInt() * 13 + (b / .06 + 50).toInt() * 5) > .45 -> c.pattern
                else -> shade(c, v, n, ix, iy)
            }
        }
        on(long + .075, -.025).let { (x, y) -> eye(x, y, 36.0, if (p.variant == 0) c.fin[0] else c.pattern) }
    }

    /** The dents of a thimble, or the lights on a bell, in staggered rows. */
    private fun Pen.dimple(a: Double, b: Double): Boolean {
        val pitch = max(.06, 3.6 / scale)
        val row = floor(a / pitch)
        val u = a / pitch - row
        val w = b / pitch + (row % 2) * .5 + 50
        return hypot(u - .5, w - floor(w) - .5) * pitch * scale < max(.75, .013 * scale)
    }

    // ---- The ember koi.

    private fun Pen.koi(p: TemplatePaint) {
        val c = p.c
        val y0 = .4
        val snout = .93
        val root = .34
        val deep = p.deep.coerceIn(.8, 1.25)
        fun back(x: Double): Double {
            val t = ((snout - x) / (snout - root)).coerceIn(0.0, 1.0)
            return y0 - deep * (if (t < .32) .02 + .115 * sin(t / .32 * PI / 2).pow(.7) else .135 - .1 * ((t - .32) / .68).pow(1.25))
        }
        fun belly(x: Double): Double {
            val t = ((snout - x) / (snout - root)).coerceIn(0.0, 1.0)
            return y0 + deep * (if (t < .38) .025 + .095 * sin(t / .38 * PI / 2).pow(.8) else .12 - .085 * ((t - .38) / .62).pow(1.2))
        }
        fun fin(x: Double, y: Double, turn: Double, long: Double, half: Double) = leaf(x, y, turn, long, half, c.fin[0], c.fin[1], rays = p.variant == 1)

        when (p.variant) {
            1 -> {
                // Veils.
                for ((turn, long) in listOf(3.55 to .32, 2.72 to .36, 3.3 to .3, 2.98 to .34)) fin(root + .04, y0, turn, long * flick, .062)
                fin(.7, back(.7) + .02, PI * 1.2, .27, .07)
                fin(.58, back(.58) + .02, PI * 1.17, .2, .05)
                fin(.6, belly(.6) - .02, PI * .8, .2, .045)
                fin(.45, belly(.45) - .02, PI * .84, .17, .04)
            }
            2 -> {
                // Folded paper fans.
                fan(root + .05, y0, 2.45, 3.83, .34 * flick, 9, c)
                fan(.62, back(.62) + .05, 3.55, 5.05, .24, 8, c)
                fan(.52, belly(.52) - .03, 1.7, 2.8, .17, 5, c)
            }
            else -> {
                // Short fins that end in flames.
                for ((turn, long) in listOf(3.7 to .25, 2.58 to .25, 3.38 to .2, 2.9 to .2, 3.14 to .15)) fin(root + .05, y0, turn, long * flick, .045)
                for (i in 0..4) (.74 - i * .065).let { fin(it, back(it) + .02, PI * 1.3, .15 - i * .014, .032) }
                for ((x, long) in listOf(.6 to .14, .55 to .12, .44 to .12)) fin(x, belly(x) - .02, PI * .74, long, .03)
            }
        }
        region(root - .02, y0 - .2, snout + .01, y0 + .2) { x, y, ix, iy ->
            val t = (snout - x) / (snout - root)
            val top = back(x)
            val low = belly(x)
            if (t !in 0.0..1.0 || y < top || y > low) return@region null
            val v = (y - top) / (low - top)
            val n = (low - top) * scale
            val streak = n > 6 && v > .2 && v < .2 + 1.6 / n && t in .16.. .66 && !(t > .45 && t < .5)
            when (p.variant) {
                1 -> {
                    // Warm patches with uneven edges on a white fish.
                    val rough = .12 * sin(x * 47 + v * 9) + .1 * cos(v * 17 - x * 23)
                    val patch = max(max(1 - hypot((t - .13) / .1, (v - .12) / .42), 1 - hypot((t - .47) / .135, (v - .16) / .42)), 1 - hypot((t - .84) / .1, (v - .3) / .45)) + rough
                    when {
                        patch > 0 -> if (streak) c.highlight else c.back[min(band(v * 1.25, n, ix, iy), 2)]
                        patch > -1.6 / n -> c.pattern
                        v > .82 || n > 9 && t > .3 && scales(x, y) -> darker(c.belly[1])
                        else -> c.belly[0]
                    }
                }
                2 -> {
                    val wave = detail > 0 && t > .24 && v < .55 && sin((t * 7 + sin(v * 7) * .22) * 2 * PI) > .45
                    if (wave) c.pattern else if (streak) c.highlight else shade(c, v, n, ix, iy)
                }
                else -> {
                    // Fire shows between the scales, brightest along the back.
                    val open = t > .24 && t < .97 && v < .74
                    when {
                        open && detail > 0 && scales(x, y) -> if (v < .3 + .1 * sin(t * 9)) c.highlight else if (v < .52) c.fin[1] else c.pattern
                        open && detail == 0 && v < .5 && (ix + iy) % 3 == 0 -> c.fin[1]
                        else -> shade(c, v, n, ix, iy)
                    }
                }
            }
        }
        // Gill, mouth, whiskers, breast fin.
        if (detail > 0) {
            for (i in -8..8) onBody(snout - .145 - .03 * (1 - i * i / 64.0), y0 + i / 8.0 * .085 * deep, if (p.variant == 0) c.fin[1] else darker(c.back[1]))
            for (i in 0..(.05 * scale).toInt()) onBody(snout - i / scale, y0 + .03, c.outline)
        }
        for (i in 0 until detail) {
            val x = snout - .02 - i * .035
            tube(path(x to y0 + .035, x + .02 to y0 + .075, x - .01 to y0 + .12), { .005 }, Part.THREAD) { _, _ -> if (p.variant == 0) c.fin[1] else c.pattern }
        }
        val stroke = flick * .3 + .7
        when (p.variant) {
            1 -> fin(.74, y0 + .06, PI * .76, .2 * stroke, .045)
            2 -> fan(.735, y0 + .06, 1.45, 2.75, .19 * stroke, 5, c)
            else -> {
                fin(.74, y0 + .055, PI * .68, .13 * stroke, .032)
                fin(.74, y0 + .055, PI * .8, .15 * stroke, .032)
            }
        }
        eye(snout - .075, y0 - .03, 34.0, if (p.variant == 0) c.highlight else c.belly[0])
        // Sparks that drift off the fans.
        if (p.variant == 2 && detail > 0) for ((x, y) in listOf(.42 to .12, .3 to .1, .16 to .13, .33 to .7, .22 to .68, .55 to .7)) {
            dot(x, y, if (x > .3) c.back[1] else c.fin[1], Part.THREAD)
        }
    }

    /** Whether the point is on the hind edge of one of the overlapping scales. */
    private fun Pen.scales(x: Double, y: Double): Boolean {
        val w = max(.052, 4.2 / scale)
        val h = w * .8
        val row = floor(y / h + 40)
        val u = x / w + (row % 2) * .5 + 40
        val f = u - floor(u) - .5
        val v = y / h + 40 - row - .5
        return f < .25 && abs(hypot(f - .2, v * .9) - .55) * w * scale < .52
    }

    /** A pleated fan between two angles; every pleat ends in a point. */
    private fun Pen.fan(x: Double, y: Double, from: Double, to: Double, long: Double, folds: Int, c: Colours) {
        region(x - long, y - long, x + long, y + long, Part.FIN) { px, py, _, _ ->
            val r = hypot(px - x, py - y)
            val turn = (atan2(py - y, px - x) + 4 * PI) % (2 * PI)
            if (turn < from || turn > to) return@region null
            val place = (turn - from) / (to - from) * folds
            val f = place - floor(place)
            val edge = long * (1 - .26 * abs(f - .5))
            if (r > edge) return@region null
            val rib = min(f, 1 - f) * (to - from) / folds * r * scale
            when {
                (edge - r) * scale < max(1.0, .018 * scale) || detail > 0 && rib < .55 -> c.fin[1]
                detail > 1 && abs(r - long * .62) * scale < .7 -> c.back[1]
                f < .5 -> c.fin[0]
                else -> c.back[2]
            }
        }
    }

    // ---- Shading.

    /** The next darker colour of the palette in the same hue. */
    private fun darker(tone: Tone): Tone = when (tone) {
        Tone.white -> Tone.mist
        Tone.mist -> Tone.steel
        Tone.steel -> Tone.slate
        Tone.slate -> Tone.dusk
        Tone.dusk -> Tone.night
        Tone.night, Tone.black, Tone.deep, Tone.ink -> Tone.black
        Tone.sand -> Tone.peach
        Tone.peach -> Tone.tan
        Tone.tan -> Tone.clay
        Tone.clay -> Tone.wood
        Tone.wood, Tone.wine -> Tone.brown
        Tone.brown -> Tone.ink
        Tone.yellow -> Tone.amber
        Tone.amber -> Tone.orange
        Tone.orange, Tone.copper -> Tone.rust
        Tone.rust, Tone.red -> Tone.wine
        Tone.leaf -> Tone.green
        Tone.green -> Tone.pine
        Tone.pine -> Tone.deep
        Tone.aqua -> Tone.sea
        Tone.sea -> Tone.navy
        Tone.navy, Tone.plum -> Tone.night
        Tone.pink -> Tone.violet
        Tone.violet -> Tone.plum
    }

    private fun lighter(tone: Tone): Tone = when (tone) {
        Tone.black -> Tone.night
        Tone.night -> Tone.dusk
        Tone.dusk -> Tone.slate
        Tone.slate -> Tone.steel
        Tone.steel -> Tone.mist
        Tone.mist, Tone.white, Tone.sand, Tone.yellow, Tone.aqua -> Tone.white
        Tone.peach -> Tone.sand
        Tone.tan, Tone.pink -> Tone.peach
        Tone.clay -> Tone.tan
        Tone.wood -> Tone.clay
        Tone.brown -> Tone.wood
        Tone.ink -> Tone.brown
        Tone.amber, Tone.leaf -> Tone.yellow
        Tone.orange, Tone.copper -> Tone.amber
        Tone.rust -> Tone.copper
        Tone.red, Tone.violet -> Tone.pink
        Tone.wine -> Tone.red
        Tone.green -> Tone.leaf
        Tone.pine -> Tone.green
        Tone.deep -> Tone.pine
        Tone.sea -> Tone.aqua
        Tone.navy -> Tone.sea
        Tone.plum -> Tone.violet
    }

    private fun checker(x: Int, y: Int) = if ((x + y) and 1 == 1) 1.0 else -1.0

    /** The band of [v], 0 at the back to 1 at the belly, on a body [n] pixels deep, as on every fish. */
    private fun band(v: Double, n: Double, x: Int, y: Int): Int {
        val w = v + (if (n > 7) checker(x, y) * .55 / n else 0.0)
        return if (w <= .16) 0 else if (w <= .4) 1 else if (w <= .66) 2 else if (w <= .9) 3 else 4
    }

    private fun shade(c: Colours, v: Double, n: Double, x: Int, y: Int) = c.ramp[band(v, n, x, y)]

    /** A number from 0 to 1 that is always the same for [seed]. */
    private fun hash(seed: Int): Double {
        var n = (seed xor 61 xor (seed ushr 16)) * 9
        n = n xor (n ushr 4)
        n *= 0x27d4eb2d
        n = n xor (n ushr 15)
        return (n.toLong() and 0xffffffffL) / 4294967296.0
    }

    // ---- Drawing.

    /** A point of a path and the direction the path takes there. */
    private class At(val x: Double, val y: Double, val dx: Double, val dy: Double)

    /** The point a share [s] of the way along. */
    private fun List<At>.at(s: Double) = this[(s * (size - 1)).roundToInt()]

    /** Draws in units of [scale] pixels. [flick] is the length of everything that swims, 1 or less. */
    private class Pen(val scale: Double, val flick: Double) {
        private val offset = ceil(scale * .25).toInt() + 4
        private val side = ceil(scale * 1.1).toInt() + 2 * offset
        val canvas = SpriteCanvas(side, side)

        // Room for [tube]: how far a pixel is from the edge of the body, and where along and across it.
        private val near = DoubleArray(side * side) { FAR }
        private val along = DoubleArray(side * side)
        private val across = DoubleArray(side * side)

        /** 0 for the creel's little drawings, 1 for a journal tile, 2 from the fish page on. */
        val detail = if (scale < 26) 0 else if (scale < 56) 1 else 2

        /** The pixel being painted by [oval] or [tube], for dithering. */
        var ix = 0
        var iy = 0

        fun count(few: Int, many: Int) = if (detail == 0) few else many

        private fun pixel(u: Double) = floor(u * scale).toInt() + offset
        private fun unit(i: Int) = (i - offset + .5) / scale

        /** Asks [tone] for every pixel of a rectangle, by its place in units and in pixels; null leaves it alone. */
        inline fun region(x0: Double, y0: Double, x1: Double, y1: Double, part: Part = Part.BODY, tone: (Double, Double, Int, Int) -> Tone?) {
            for (y in pixel(y0)..pixel(y1)) for (x in pixel(x0)..pixel(x1)) tone(unit(x), unit(y), x, y)?.let { canvas.put(x, y, it, part) }
        }

        /** An ellipse, never thinner than a pixel; [tone] gets the place in it, -1 to 1 both ways. */
        inline fun oval(x: Double, y: Double, rx: Double, ry: Double, tone: (Double, Double) -> Tone?) {
            val a = max(rx, .6 / scale)
            val b = max(ry, .6 / scale)
            region(x - a, y - b, x + a, y + b) { px, py, i, j ->
                val u = (px - x) / a
                val v = (py - y) / b
                ix = i
                iy = j
                if (u * u + v * v <= 1) tone(u, v) else null
            }
        }

        /** A small lit sphere on whole pixels, so that it stays round. */
        fun ball(x: Double, y: Double, r: Double, light: Tone, dark: Tone) {
            val size = (r * scale).roundToInt()
            val cx = pixel(x)
            val cy = pixel(y)
            if (size < 1) return canvas.put(cx, cy, light)
            canvas.disc(cx, cy, size, light)
            for (j in -size..size) for (i in -size..size) {
                if (i + j > size * .6 && hypot(i.toDouble(), j.toDouble()) <= size + .35) canvas.put(cx + i, cy + j, dark)
            }
            if (size > 1) canvas.put(cx - size / 2, cy - size / 2, Tone.white)
        }

        fun dot(x: Double, y: Double, tone: Tone, part: Part = Part.BODY) = canvas.put(pixel(x), pixel(y), tone, part)

        /** Recolours a pixel of the animal and leaves the water alone. */
        fun onBody(x: Double, y: Double, tone: Tone) {
            if (canvas.partAt(pixel(x), pixel(y)) == Part.BODY) dot(x, y, tone)
        }

        /** The eye of UI spec 5.2, step 10, for a head [large] as the fish's 34. [side] is where it looks. */
        fun eye(x: Double, y: Double, large: Double, iris: Tone, side: Int = 1) {
            val cx = pixel(x)
            val cy = pixel(y)
            val size = scale * large / 34
            fun put(i: Int, j: Int, tone: Tone) = canvas.put(cx + i * side, cy + j, tone, Part.EYE)
            when {
                size < 30 -> {
                    put(-1, 0, iris)
                    put(0, 0, Tone.black)
                    if (size >= 22) for (i in -1..0) put(i, -1, iris)
                }
                size < 60 -> {
                    for (j in -1..1) for (i in -1..1) put(i, j, if (i >= 0 && j >= 0) Tone.black else iris)
                }
                else -> {
                    val r = if (size > 92) 3 else 2
                    for (j in -r until r) for (i in -r until r) {
                        val far = hypot(i + .5, j + .5)
                        if (far < r + .1) put(i, j, if (far < r - .75) Tone.black else iris)
                    }
                    put(-1, -1, Tone.white)
                }
            }
        }

        /** A leaf, fin or frond with a midrib; [widest] is where along it. */
        fun leaf(x: Double, y: Double, turn: Double, long: Double, half: Double, fill: Tone, rib: Tone, widest: Double = .45, rays: Boolean = false) {
            val dx = cos(turn)
            val dy = sin(turn)
            val bend = ln(.5) / ln(widest)
            val endX = x + dx * long
            val endY = y + dy * long
            region(min(x, endX) - half, min(y, endY) - half, max(x, endX) + half, max(y, endY) + half, Part.FIN) { px, py, _, _ ->
                val a = ((px - x) * dx + (py - y) * dy) / long
                if (a < 0 || a > 1) return@region null
                val b = abs((px - x) * -dy + (py - y) * dx)
                val w = max(half * sin(PI * a.pow(bend)), .5 / scale)
                val ray = min(b, if (rays && half * scale > 2.5) abs(b - w * .55) else b) * scale
                if (b > w) null else if (half * scale > 1.3 && ray < .55 && a < .85) rib else fill
            }
        }

        /** A smooth line through [points]. */
        fun path(vararg points: Pair<Double, Double>): List<At> {
            val last = points.size - 1
            val steps = max(8, (scale / 4).toInt())
            val line = (0..last * steps).map { i ->
                val k = min(i / steps, last - 1)
                val s = i / steps.toDouble() - k
                val before = points[max(0, k - 1)]
                val from = points[k]
                val to = points[k + 1]
                val after = points[min(last, k + 2)]
                fun smooth(a: Double, b: Double, c: Double, d: Double) =
                    .5 * (2 * b + (c - a) * s + (2 * a - 5 * b + 4 * c - d) * s * s + (3 * b - a - 3 * c + d) * s * s * s)
                smooth(before.first, from.first, to.first, after.first) to smooth(before.second, from.second, to.second, after.second)
            }
            return line.indices.map { i ->
                val from = line[max(0, i - 1)]
                val to = line[min(line.size - 1, i + 1)]
                At(line[i].first, line[i].second, to.first - from.first, to.second - from.second)
            }
        }

        /**
         * A body along [points], [half] wide on each side and at least [least] pixels. [tone] gets the
         * place along it, 0 to 1, and across it, -1 on the left of the way the path goes (the back of an
         * animal that faces right) to 1. A [rim] is drawn where it lies over something else.
         */
        inline fun tube(
            points: List<At>,
            half: (Double) -> Double,
            part: Part = Part.BODY,
            rim: Tone? = null,
            least: Double = .5,
            tone: (Double, Double) -> Tone,
        ) {
            var top = side
            var bottom = -1
            for ((i, at) in points.withIndex()) {
                val s = i / (points.size - 1.0)
                val w = max(half(s) * scale, least)
                if (w <= 0) continue
                val x = at.x * scale + offset
                val y = at.y * scale + offset
                val size = max(hypot(at.dx, at.dy), 1e-9)
                val ax = at.dx / size
                val ay = at.dy / size
                val halfway = size * scale / 4
                val reach = w + halfway + 1
                val y0 = max(floor(y - reach).toInt(), 0)
                val y1 = min(ceil(y + reach).toInt(), side - 1)
                top = min(top, y0)
                bottom = max(bottom, y1)
                for (py in y0..y1) for (px in max(floor(x - reach).toInt(), 0)..min(ceil(x + reach).toInt(), side - 1)) {
                    val dx = px + .5 - x
                    val dy = py + .5 - y
                    val beside = ax * dy - ay * dx
                    val far = hypot(max(abs(ax * dx + ay * dy) - halfway, 0.0), beside) - w
                    val k = py * side + px
                    if (far >= near[k]) continue
                    near[k] = far
                    along[k] = s
                    across[k] = beside / w
                }
            }
            for (k in top * side until (bottom + 1) * side) if (near[k] < FAR) {
                val far = near[k]
                near[k] = FAR
                ix = k % side
                iy = k / side
                if (far <= 1e-6) canvas.put(ix, iy, tone(along[k], across[k].coerceIn(-1.0, 1.0)), part)
                else if (far <= 1 && rim != null && canvas.partAt(ix, iy) != null) canvas.put(ix, iy, rim, part)
            }
        }

        fun longest(): Int {
            var left = side
            var right = -1
            var top = side
            var bottom = -1
            for (y in 0 until side) for (x in 0 until side) if (canvas.partAt(x, y) != null) {
                left = min(left, x)
                right = max(right, x)
                top = min(top, y)
                bottom = max(bottom, y)
            }
            return max(right - left, bottom - top) + 1
        }
    }
}
