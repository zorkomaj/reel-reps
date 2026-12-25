package com.example.reel_reps.core.sprite

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Animals with a body unlike any other fish, drawn in units of about a hundredth of their longest
 * side, `x` to the right and `y` down. What the variants are:
 *
 * | Form | 0 | 1 | 2 |
 * |---|---|---|---|
 * | seahorse | smooth | thorny, with a long snout | big-bellied, tail hanging |
 * | pipefish | straight | winding | with a big round tail flag |
 * | seadragon | leafy | weedy: slim, few leaves | bare, with a curled tail |
 * | anglerfish | round, big mouth | long, the rod far ahead | spiny, with a chin barbel |
 * | frogfish | squat, warty | shaggy | with a high sail and skin flaps |
 * | molafish | ocean sunfish | pointed rear edge | long and slender |
 * | manta | gliding, from above | from below, white belly | devil ray: slim wings, long tail |
 * | stingray | diamond disc | round disc, thick tail | eagle ray: pointed wings, whip tail |
 * | sawfish | from the side | long narrow saw | from above, broad saw |
 * | salamander | slender walker | feathery gills, tail fin | heavy, broad flat head |
 * | tripodfish | standing | standing, front fins spread ahead | swimming, stilts trailing |
 * | blobfish | drooping, big nose | swimming, tadpole-shaped | slumped, folds of skin |
 * | mudskipper | propped on its arms | both sails raised, mouth open | leaping |
 */
object OddForms {
    val art: Map<SpriteForm, TemplateArt> = mapOf(
        SpriteForm.seahorse to OddForm(SEAHORSE) { seahorse() },
        SpriteForm.pipefish to OddForm(PIPEFISH) { pipefish() },
        SpriteForm.seadragon to OddForm(SEADRAGON) { seadragon() },
        SpriteForm.anglerfish to OddForm(ANGLERFISH) { anglerfish() },
        SpriteForm.frogfish to OddForm(FROGFISH) { frogfish() },
        SpriteForm.molafish to OddForm(MOLAFISH) { molafish() },
        SpriteForm.manta to OddForm(MANTA) { manta() },
        SpriteForm.stingray to OddForm(STINGRAY) { stingray() },
        SpriteForm.sawfish to OddForm(SAWFISH) { sawfish() },
        SpriteForm.salamander to OddForm(SALAMANDER) { salamander() },
        SpriteForm.tripodfish to OddForm(TRIPODFISH) { tripodfish() },
        SpriteForm.blobfish to OddForm(BLOBFISH) { blobfish() },
        SpriteForm.mudskipper to OddForm(MUDSKIPPER) { mudskipper() },
    )
}

// The colours each animal has when the roster names none.

private fun palette(b: List<Tone>, e: List<Tone>, f: List<Tone>, x: Tone, o: Tone) = Colours(b = b, e = e, f = f, x = x, o = o)

private val SEAHORSE = palette(listOf(Tone.rust, Tone.orange, Tone.amber), listOf(Tone.yellow, Tone.sand), listOf(Tone.amber, Tone.copper), Tone.brown, Tone.brown)
private val PIPEFISH = palette(listOf(Tone.pine, Tone.green, Tone.leaf), listOf(Tone.sand, Tone.tan), listOf(Tone.leaf, Tone.pine), Tone.pine, Tone.deep)
private val SEADRAGON = palette(listOf(Tone.copper, Tone.amber, Tone.yellow), listOf(Tone.sand, Tone.tan), listOf(Tone.leaf, Tone.green), Tone.brown, Tone.brown)
private val ANGLERFISH = palette(listOf(Tone.ink, Tone.brown, Tone.wood), listOf(Tone.clay, Tone.wood), listOf(Tone.wood, Tone.brown), Tone.aqua, Tone.black)
private val FROGFISH = palette(listOf(Tone.orange, Tone.amber, Tone.yellow), listOf(Tone.yellow, Tone.sand), listOf(Tone.amber, Tone.orange), Tone.rust, Tone.brown)
private val MOLAFISH = palette(listOf(Tone.slate, Tone.steel, Tone.mist), listOf(Tone.white, Tone.mist), listOf(Tone.steel, Tone.slate), Tone.steel, Tone.dusk)
private val MANTA = palette(listOf(Tone.night, Tone.dusk, Tone.slate), listOf(Tone.white, Tone.mist), listOf(Tone.dusk, Tone.night), Tone.slate, Tone.black)
private val STINGRAY = palette(listOf(Tone.brown, Tone.wood, Tone.clay), listOf(Tone.sand, Tone.white), listOf(Tone.wood, Tone.brown), Tone.brown, Tone.ink)
private val SAWFISH = palette(listOf(Tone.dusk, Tone.slate, Tone.steel), listOf(Tone.white, Tone.mist), listOf(Tone.slate, Tone.dusk), Tone.dusk, Tone.night)
private val SALAMANDER = palette(listOf(Tone.brown, Tone.rust, Tone.copper), listOf(Tone.amber, Tone.sand), listOf(Tone.pink, Tone.wine), Tone.ink, Tone.ink)
private val TRIPODFISH = palette(listOf(Tone.ink, Tone.brown, Tone.wood), listOf(Tone.tan, Tone.sand), listOf(Tone.mist, Tone.steel), Tone.ink, Tone.ink)
private val BLOBFISH = palette(listOf(Tone.clay, Tone.pink, Tone.peach), listOf(Tone.sand, Tone.peach), listOf(Tone.pink, Tone.clay), Tone.clay, Tone.brown)
private val MUDSKIPPER = palette(listOf(Tone.brown, Tone.wood, Tone.clay), listOf(Tone.sand, Tone.tan), listOf(Tone.tan, Tone.wood), Tone.aqua, Tone.ink)

// ---- upright and armoured ----

private fun OddBrush.seahorse() {
    val thick = p.deep
    val tail = if (short) 3 else 0
    val spine = when (p.variant) {
        1 -> pts3(47, 19, 6, 39, 26, 7, 36, 37, 9, 38, 49, 10.5, 41, 60, 8, 39, 70, 5.5, 37, 80, 4.3, 42, 90 - tail, 3.6, 52, 92 - tail, 3.1, 57, 85, 2.7, 51, 80, 2.2)
        2 -> pts3(46, 20, 7, 38, 28, 8, 37, 40, 13, 41, 52, 16, 39, 65, 10, 33, 75, 6, 28, 84, 4.6, 28, 93 - tail, 3.8, 36, 98 - tail, 3.2, 43, 93, 2.7, 39, 88, 2.2)
        else -> pts3(47, 19, 6.5, 39, 27, 7.5, 37, 39, 10.5, 40, 51, 12, 42, 62, 9, 39, 72, 6, 38, 82, 4.7, 44, 91 - tail, 3.8, 54, 91 - tail, 3.3, 57, 83, 2.8, 50, 80, 2.2)
    }.map { it.copy(r = it.r * thick) }
    // The fin on the back, the only one that drives it.
    val fan = if (short) 4 else 0
    fin(pts(33, 43, 35, 61), pts(20 + fan, 41, 17 + fan, 48, 18 + fan, 56, 25 + fan, 62))
    if (p.variant == 1) spikes(spine, 7.0, 4.5, 2, 9)
    tube(spine, ringed(4))
    // Head: a tube of a snout, a cheek and a crown.
    val snout = when (p.variant) { 1 -> 84; 2 -> 72; else -> 78 }
    val crown = when (p.variant) {
        1 -> pts(43, 11, 38, 3, 45, 5, 46, -3, 51, 4, 56, 0, 56, 10)
        2 -> pts(43, 12, 44, 5, 49, 7, 54, 10)
        else -> pts(43, 11, 41, 3, 46, 5, 49, 0, 52, 5, 56, 5, 56, 11)
    }
    shape(crown, flat(c.back[1], c.back[0]))
    tube(pts3(snout, 24, 3, snout - 4, 23, 2.3, 66, 20.5, 2.6, 60, 17, 5, 53, 15, 7.2, 47, 16, 6.5), ::skin)
    // The cheek stands out from the neck.
    eye(58.0, 14.5, 1.0)
    // The small fin behind the cheek.
    if (length >= 40) fin(pts(49, 16, 49, 22), pts(43, 14, 41, 18, 43, 22), rim = c.back[0])
}

private fun OddBrush.pipefish() {
    val thick = p.deep
    val sway = if (short) .6 else 1.0
    val flag = p.variant == 2
    val wind = if (p.variant == 1) 6.5 * sway else if (flag) 0.0 else 1.2 * sway
    fun mid(x: Double) = 20 + wind * sin((78 - x) / 76 * 6.6) * minOf(1.0, (84 - x) / 20)
    val body = (0..12).map { i ->
        val x = 80 - i * (if (flag) 5.4 else 6.1)
        val r = if (i < 1) 3.0 else if (i < 6) 3.7 - i * .06 else 3.3 - (i - 6) * .32
        OddPoint(x, mid(x), r * thick)
    }
    val end = body.last()
    val spread = if (flag) 9.0 else 4.0
    val back = if (flag) 15.0 else 7.0
    val k = if (short) .8 else 1.0
    fin(
        listOf(OddPoint(end.x + 1, end.y - 1), OddPoint(end.x + 1, end.y + 1)),
        listOf(
            OddPoint(end.x - back * .55 * k, end.y - spread), OddPoint(end.x - back * .9 * k, end.y - spread * .7), OddPoint(end.x - back * k, end.y),
            OddPoint(end.x - back * .9 * k, end.y + spread * .7), OddPoint(end.x - back * .55 * k, end.y + spread),
        ),
        edge = if (flag) c.pattern else null,
    )
    val dorsal = mid(50.0) - 3 * thick
    fin(listOf(OddPoint(57.0, dorsal + 1), OddPoint(43.0, dorsal + 1)), listOf(OddPoint(54.0, dorsal - 4), OddPoint(47.0, dorsal - 4.5), OddPoint(40.0, dorsal - 3)))
    tube(body, ringed(4))
    val y = mid(80.0)
    tube(listOf(OddPoint(100.0, y + .6, 2.0), OddPoint(96.0, y + .8, 1.4), OddPoint(90.0, y + .3, 1.6), OddPoint(86.0, y - .2, 3.0), OddPoint(81.0, y, 3.9 * maxOf(1.0, thick)), OddPoint(76.0, mid(76.0), 3.5 * thick)), ::skin)
    eye(85.5, y - 1.0, .72)
}

private fun OddBrush.seadragon() {
    val thick = p.deep
    val lean = if (short) 2.0 else 0.0
    val spine = when (p.variant) {
        1 -> pts3(76, 22, 4, 68, 30, 4.6, 58, 36, 7.5, 47, 38, 7.5, 37, 36, 4.5, 26, 36, 3, 14, 40 - lean, 2.1, 2, 46 - lean, 1.4)
        2 -> pts3(74, 22, 4.5, 66, 31, 5.5, 55, 37, 9, 43, 38, 8, 33, 38, 5, 24, 43, 3.8, 19, 52, 3.2, 24, 61 - lean, 2.8, 33, 60 - lean, 2.4, 34, 53, 2)
        else -> pts3(74, 22, 4.5, 66, 31, 5, 55, 38, 8.5, 44, 38, 8, 35, 33, 5, 25, 35, 3.6, 15, 43 - lean, 2.8, 5, 47 - lean, 1.8)
    }.map { it.copy(r = it.r * thick) }
    when (p.variant) {
        0 -> {
            leaf(71, 16, 66, 3, 57 - lean, 0, 1.0)
            leaf(47, 31, 45, 18, 35 - lean, 11, 1.2)
            leaf(33, 30, 30, 18, 20 - lean, 14, 1.1)
            leaf(20, 38, 14, 28, 5 - lean, 27, .9)
            leaf(64, 38, 68, 50, 62 - lean, 60, 1.0)
            leaf(49, 45, 50, 59, 41 - lean, 68, 1.3)
            leaf(34, 38, 33, 50, 24 - lean, 57, 1.0)
            leaf(18, 43, 19, 54, 11 - lean, 61, .9)
        }
        1 -> {
            leaf(72, 17, 69, 9, 65 - lean, 5, .55)
            leaf(49, 31, 46, 22, 42 - lean, 17, .6)
            leaf(28, 34, 25, 26, 20 - lean, 23, .5)
            leaf(60, 42, 59, 51, 55 - lean, 57, .55)
            leaf(43, 43, 41, 53, 36 - lean, 58, .6)
            leaf(24, 38, 22, 47, 17 - lean, 52, .5)
        }
        else -> {
            fin(pts(40, 32, 30, 35), pts(37, 25, 31, 25, 25, 31))
            spikes(spine, 6.0, 3.0, 2, 7)
        }
    }
    tube(spine, ringed(4))
    val tip = if (p.variant == 1) 100 else 98
    shape(pts(72, 17, 71, 10, 75, 13, 79, 14), flat(c.back[1], c.back[0]))
    tube(pts3(tip, 21, 2.6, tip - 5, 20.5, 1.9, 87, 19, 2.2, 82, 17, 4.2, 76, 17, 5.4, 72, 20, 4.8), ::skin)
    if (p.variant == 0) leaf(76, 23, 80, 31, 78 - lean, 38, .7)
    eye(80.0, 15.5, .9)
}

/** A forked leaf of skin on a short stalk, from its root over a bend to its end. */
private fun OddBrush.leaf(x: Number, y: Number, bx: Number, by: Number, ex: Number, ey: Number, size: Double) {
    val root = OddPoint(x.toDouble(), y.toDouble())
    val bend = OddPoint(bx.toDouble(), by.toDouble())
    val end = OddPoint(ex.toDouble(), ey.toDouble())
    fun lobe(from: OddPoint, to: OddPoint, half: Double) {
        val belly = OddPoint(from.x + (to.x - from.x) * .45, from.y + (to.y - from.y) * .45, half * size)
        tube(listOf(from.copy(r = .8 * size), belly, to.copy(r = .3)), veined(), Part.FIN)
    }
    val fork = OddPoint((root.x + bend.x) / 2, (root.y + bend.y) / 2)
    tube(listOf(root.copy(r = .8), fork.copy(r = 1.1 * size), bend.copy(r = 1.2 * size)), flat(c.fin[1], c.fin[1]), Part.FIN)
    if (size > .8 && length >= 30) {
        val back = end.x - bend.x
        val on = bend.y - root.y
        lobe(fork, OddPoint(fork.x - back * .55, fork.y + on * .45), 2.0)
        lobe(bend, OddPoint(bend.x - back * .25, bend.y + on * .55), 2.4)
    }
    lobe(bend, end, if (length < 30) 2.4 else 3.0)
}
// ---- anglers ----

private fun OddBrush.anglerfish() {
    stretch = p.deep
    gleam = .38
    val k = if (short) .8 else 1.0
    val body: List<OddPoint>
    val gape: List<OddPoint>
    when (p.variant) {
        1 -> {
            tailFan(14.0, 42.0, 4.0, 14 * k, 11.0)
            fin(pts(38, 28, 20, 35), pts(33, 17, 24, 19, 14, 29))
            fin(pts(36, 58, 20, 49), pts(31, 67, 23, 65, 14, 55))
            body = pts(76, 27, 64, 22, 48, 24, 32, 29, 13, 38, 13, 46, 30, 56, 50, 63, 70, 62, 86, 54, 93, 42, 88, 41)
            gape = pts(77, 27, 92, 42, 84, 48, 72, 50, 60, 48, 68, 39)
        }
        2 -> {
            tailFan(16.0, 46.0, 5.0, 16 * k, 14.0)
            fin(pts(34, 25, 20, 36), pts(26, 14, 17, 19, 12, 30))
            fin(pts(34, 69, 21, 56), pts(28, 77, 19, 74, 13, 63))
            body = pts(80, 34, 72, 20, 56, 12, 40, 16, 26, 28, 14, 41, 14, 52, 26, 66, 42, 78, 62, 80, 80, 72, 90, 56, 90, 44)
            gape = pts(80, 34, 90, 45, 84, 51, 74, 55, 64, 56, 70, 46)
            studs(pts(62, 14, 50, 13, 38, 18, 28, 27, 31, 70, 43, 78, 56, 80, 68, 78), 8.0)
        }
        else -> {
            tailFan(14.0, 42.0, 5.0, 15 * k, 14.0)
            fin(pts(34, 20, 18, 34), pts(27, 9, 16, 12, 10, 26))
            fin(pts(32, 65, 19, 52), pts(26, 75, 17, 72, 11, 59))
            body = pts(77, 26, 67, 15, 52, 9, 36, 15, 22, 28, 12, 37, 12, 48, 24, 62, 40, 73, 60, 76, 79, 69, 92, 53, 95, 36, 90, 35)
            gape = pts(77, 26, 94, 36, 87, 46, 74, 53, 58, 53, 67, 42)
        }
    }
    shape(body, ::skin, smooth = true)
    // An open mouth, dark inside, with long teeth that lean inwards.
    shape(gape, { _, _, t, v, _ -> if (v > .55 && t > .3 && length >= 40) Tone.wine else Tone.black }, smooth = true)
    val corner = gape[4]
    val lower = listOf(gape[1], gape[2], gape[3], corner)
    val upper = listOf(gape[0], gape[5], corner)
    teeth(lower, -1, if (p.variant == 1) 8.0 else 6.5)
    teeth(upper, 1, if (p.variant == 1) 8.0 else 6.5)
    when (p.variant) {
        1 -> {
            stroke(pts(68, 23, 70, 10, 80, 1, 92, 2, 99, 9), c.back[2], width = 1.6)
            lure(99.0, 13.0, 3.6)
            eye(66.0, 31.0, .9)
        }
        2 -> {
            stroke(pts(70, 19, 74, 6, 84, 4), c.back[2], width = 2.4)
            lure(88.0, 6.0, 4.4)
            eye(68.0, 31.0, .9)
            // The barbel under the chin.
            stroke(pts(76, 74, 80, 84, 76, 92), c.fin[0], width = 1.4)
            stroke(pts(79, 82, 86, 88, 87, 94), c.fin[0], width = 1.2)
        }
        else -> {
            stroke(pts(64, 14, 66, 0, 76, -8, 86, -4), c.back[2], width = 1.8)
            lure(89.0, 0.0, 4.4)
            eye(65.0, 26.0, .95)
        }
    }
    val at = if (p.variant == 1) OddPoint(44.0, 47.0) else OddPoint(40.0, 46.0)
    fin(listOf(OddPoint(at.x, at.y - 4), OddPoint(at.x, at.y + 5)), listOf(OddPoint(at.x - 11, at.y - 7), OddPoint(at.x - 14, at.y), OddPoint(at.x - 11, at.y + 8)), rim = c.outline)
}

/** The glowing bait. */
private fun OddBrush.lure(x: Double, y: Double, r: Double) {
    val glow = if (c.pattern == Tone.white) Tone.yellow else c.pattern
    dot(x, y, r, glow)
    dot(x - r * .25, y - r * .25, r * .4, Tone.white)
}

private fun OddBrush.frogfish() {
    stretch = p.deep
    gleam = .38
    val k = if (short) .85 else 1.0
    tailFan(18.0, 47.0, 7.0, 18 * k, 13.0)
    if (p.variant == 2) {
        fin(pts(64, 17, 24, 36), pts(56, -4, 46, -7, 34, -2, 22, 12, 14, 28))
    } else {
        fin(pts(52, 15, 20, 38), pts(46, 5, 36, 5, 24, 13, 13, 28))
    }
    fin(pts(38, 74, 22, 58), pts(26, 78, 18, 74, 14, 62))
    if (p.variant == 1) hairs(pts(76, 22, 60, 16, 42, 18, 24, 32, 22, 58, 38, 74, 60, 81, 78, 76, 89, 62), 19.0)
    if (p.variant == 2) for (q in pts(86, 66, 74, 80, 58, 84, 42, 78)) tube(listOf(q.copy(r = 2.4), OddPoint(q.x + 2, q.y + 5, 2.6), OddPoint(q.x + 1, q.y + 10, 1.0)), flat(c.fin[0], c.fin[1]), Part.FIN)
    // The foot under the throat.
    limb(pts3(66, 76, 5, 68, 83, 4.6, 73, 88, 4), toes = 3)
    // The two thick spines on the head and the rod before them.
    tube(pts3(64, 20, 7, 57, 11, 5.5, 48, 6, 3.4), flat(c.back[0], c.back[1]))
    tube(pts3(76, 22, 4.5, 73, 13, 3.4, 67, 7, 2.2), flat(c.back[0], c.back[1]))
    stroke(pts(81, 24, 84, 12, 92, 6), c.back[0], width = 1.3)
    tube(pts3(90, 7, 2, 94, 5, 3.2, 99, 7, 1.6), flat(c.belly[0], c.fin[0]), Part.FIN)
    shape(pts(88, 31, 81, 21, 68, 15, 52, 15, 36, 24, 20, 38, 17, 47, 20, 57, 32, 70, 48, 80, 66, 82, 80, 76, 90, 62, 93, 46), ::skin, smooth = true)
    if (length >= 20 && p.spots == null && p.pat == Pattern.none) blotches()
    // The mouth opens upwards, right at the front, over a thick lower lip.
    if (length >= 16) {
        shape(pts(86, 28, 91, 34, 94, 46, 92, 58, 86, 64, 80, 58, 81, 44), flat(c.back[2], c.back[1]), rim = c.mouth, smooth = true)
        stroke(pts(85, 29, 80, 43, 79, 58), c.mouth, width = if (p.variant == 2) 3.4 else 2.2)
    }
    if (p.variant == 1) hairs(pts(66, 26, 50, 24, 34, 36, 30, 52, 44, 64, 62, 70), 10.0)
    // The arm: a stump with a webbed hand on it.
    val hand = pts(29, 79, 31, 90, 39, 94, 48, 94, 54, 89)
    fin(pts(35, 74, 45, 76), hand, rim = c.outline)
    tube(pts3(46, 58, 8, 40, 67, 7.4, 40, 76, 5.6), flat(c.back[2], c.back[1]), rim = c.outline)
    eye(71.0, 28.0, .95)
}

/** The blotches of a frogfish that has no pattern of its own. */
private fun OddBrush.blotches() {
    for ((x, y, r) in pts3(58, 26, 4.5, 46, 36, 3, 32, 38, 4, 62, 42, 3.4, 26, 52, 2.6, 64, 60, 3.6, 56, 70, 2.4, 72, 70, 2.8, 52, 50, 2)) {
        dot(x, y, r, c.pattern)
        if (length >= 56 && r > 3) dot(x, y, r - 2.2, c.back[0])
    }
}
// ---- broad and flat ----

private fun OddBrush.molafish() {
    stretch = p.deep
    gleam = .38
    val wave = if (short) 5 else 0
    when (p.variant) {
        2 -> {
            fin(pts(34, 24, 17, 27), pts(23 + wave, 2, 17 + wave, 0, 14, 10, 12, 26))
            fin(pts(34, 60, 17, 57), pts(23 + wave, 82, 17 + wave, 84, 14, 74, 12, 58))
            fin(pts(16, 25, 16, 59), pts(8, 26, 5, 34, 5, 42, 5, 50, 8, 58))
            shape(pts(99, 42, 94, 34, 82, 27, 62, 22, 38, 22, 17, 25, 14, 42, 17, 59, 38, 62, 62, 62, 82, 57, 94, 50, 99, 46), ::skin, smooth = true)
            face(94.0, 45.0, 82.0, 37.0)
            pectoral(66.0, 45.0, 13.0)
        }
        else -> {
            fin(pts(45, 24, 22, 29), pts(36 + wave, -4, 30 + wave, -9, 25 + wave, -8, 22, 8, 17, 30))
            fin(pts(45, 76, 22, 71), pts(36 + wave, 104, 30 + wave, 109, 25 + wave, 108, 22, 92, 17, 70))
            if (p.variant == 1) {
                fin(pts(23, 27, 23, 73), pts(14, 30, 11, 40, 0 + wave, 47, -7 + wave, 50, 0 + wave, 53, 11, 60, 14, 70))
            } else {
                fin(pts(23, 27, 23, 73), pts(15, 28, 11, 33, 13, 37, 8, 41, 11, 46, 7, 50, 11, 54, 8, 59, 13, 63, 11, 67, 15, 72))
            }
            shape(pts(95, 47, 92, 38, 83, 28, 68, 21, 50, 19, 33, 23, 21, 30, 19, 50, 21, 70, 33, 77, 50, 81, 68, 79, 83, 72, 92, 62, 95, 53), ::skin, smooth = true)
            face(90.0, 51.0, 80.0, 41.0)
            pectoral(58.0, 50.0, 13.0)
        }
    }
}

/** A sunfish's small beak, ever open, and its eye. */
private fun OddBrush.face(mx: Double, my: Double, ex: Double, ey: Double) {
    if (length >= 16) stroke(listOf(OddPoint(mx + 5, my), OddPoint(mx - 1, my + .5)), c.mouth, width = 2.6)
    if (length >= 40) stroke(listOf(OddPoint(mx - 5, my - 5), OddPoint(mx - 7, my), OddPoint(mx - 5, my + 6)), c.back[1], width = 1.0)
    eye(ex, ey, .95)
}

private fun OddBrush.pectoral(x: Double, y: Double, l: Double) =
    fin(listOf(OddPoint(x, y - 4), OddPoint(x, y + 4)), listOf(OddPoint(x - l * .6, y - 8), OddPoint(x - l, y - 5), OddPoint(x - l * .9, y + 2), OddPoint(x - l * .4, y + 6)), rim = c.outline)

private fun OddBrush.manta() {
    stretch = p.deep
    val flap = if (short) 7 else 0
    val plain = shades(c.back[0], c.back[0], c.back[1], c.back[2])
    val top: OddShade = { x, y, t, v, n -> marked(plain(x, y, t, v, n), x, y, t, v, n) }
    when (p.variant) {
        1 -> {
            // From below, turning: white, with dark margins, a wide mouth and the gill slits.
            stroke(pts(22, 45, 10, 47, -2, 44), c.back[0], width = 1.6)
            horn(pts3(80, 38, 4, 87, 36, 3.4, 92, 38, 2.2))
            horn(pts3(80, 52, 4, 87, 54, 3.4, 92, 52, 2.2))
            shape(pts(84, 45, 82, 38, 72, 32, 64, 18, 56, 4 + flap, 44, -8 + flap, 46, 8 + flap, 44, 24, 36, 36, 23, 45, 36, 54, 44, 66, 46, 82 - flap, 44, 98 - flap, 56, 86 - flap, 64, 72, 72, 58, 82, 52), flat(c.back[1], c.back[1]), smooth = true)
            shape(pts(80, 45, 78, 40, 69, 35, 61, 22, 53, 9 + flap, 51, 22, 48, 32, 40, 40, 32, 45, 40, 50, 48, 58, 51, 68, 53, 81 - flap, 61, 68, 69, 55, 78, 50), { x, y, t, v, n ->
                marked(if (abs(v - .5) * 2 + dither(x, y, n) > .75 || t > .85) c.belly[1] else c.belly[0], x, y, t, v, n)
            }, smooth = true)
            if (length >= 16) stroke(pts(79, 40, 80, 45, 79, 50), c.outline, width = 1.6)
            if (length >= 30) for (i in 0 until (if (length < 56) 3 else 5)) {
                val x = 69.0 - i * (if (length < 56) 6 else 4)
                stroke(listOf(OddPoint(x, 38.0 + i * .5), OddPoint(x - 1.5, 42.0)), c.back[2])
                stroke(listOf(OddPoint(x, 52.0 - i * .5), OddPoint(x - 1.5, 48.0)), c.back[2])
            }
        }        2 -> {
            stroke(pts(26, 45, 12, 43, -8, 47), c.back[0], width = 1.6)
            horn(pts3(76, 39, 3.6, 87, 37, 3, 94, 39, 1.6))
            horn(pts3(76, 51, 3.6, 87, 53, 3, 94, 51, 1.6))
            shape(pts(80, 45, 77, 38, 66, 31, 56, 18, 42, 4 + flap, 28, -6 + flap, 35, 10 + flap, 38, 24, 34, 36, 26, 45, 34, 54, 38, 66, 35, 80 - flap, 28, 96 - flap, 42, 86 - flap, 56, 72, 66, 59, 77, 52), top, smooth = true)
            shape(pts(74, 45, 68, 39, 52, 38, 34, 43, 34, 47, 52, 52, 68, 51), shades(c.back[2], c.back[1], c.back[1], c.back[0]), smooth = true)
            tube(pts3(38, 41, 1.2, 32, 38, 2.4, 28, 42, 1), flat(c.fin[0], c.fin[1]), Part.FIN)
            eye(75.0, 38.0, .6)
            eye(75.0, 52.0, .6)
        }
        else -> {
            stroke(pts(22, 45, 10, 43, 0, 45), c.back[0], width = 1.6)
            horn(pts3(79, 39, 4, 87, 36, 3.4, 93, 37, 2))
            // The far wing is lifted and looks shorter.
            shape(pts(80, 42, 68, 32, 60, 18, 50, 5 + flap, 41, -3 + flap, 43, 12 + flap, 42, 26, 36, 36, 24, 45), top, smooth = true)
            shape(pts(84, 45, 78, 37, 62, 34, 40, 39, 22, 44, 24, 48, 40, 56, 62, 58, 80, 55), top, smooth = true)
            shape(pts(80, 52, 68, 62, 56, 76, 38, 88 - flap, 24, 94 - flap, 34, 80 - flap, 38, 68, 33, 57, 26, 48, 44, 46, 66, 46), top, smooth = true)
            // Pale shoulders.
            val pale = shades(c.belly[0], c.belly[0], c.belly[0], c.belly[1])
            shape(pts(70, 38, 64, 28, 60, 26, 59, 34, 62, 39), pale)
            shape(pts(70, 51, 64, 61, 58, 65, 57, 56, 61, 50), pale)
            if (length >= 40) for (i in 0..2) stroke(pts(54 - i * 5, 42, 53 - i * 5, 49), c.back[2])
            horn(pts3(80, 52, 4.4, 88, 54, 3.8, 95, 53, 2))
            eye(76.0, 54.0, .6)
        }
    }
}

private fun OddBrush.horn(spine: List<OddPoint>) = tube(spine, flat(c.back[1], c.back[0]), rim = c.outline)

private fun OddBrush.stingray() {
    stretch = p.deep
    val flap = if (short) 4 else 0
    // From above: dark along the middle, a pale rim where the underside shows.
    val top: OddShade = { x, y, t, v, n ->
        val w = hypot(abs(v - .46) * 2, (t - .55) * 1.4) + dither(x, y, n)
        val base = when {
            v > 1 - 1.6 / maxOf(n, 3) && n > 6 -> c.belly[0]
            w < .38 -> c.back[0]
            w < .74 -> c.back[1]
            else -> c.back[2]
        }
        marked(base, x, y, t, v, n)
    }
    when (p.variant) {
        1 -> {
            tube(pts3(42, 34, 4.5, 28, 34, 3.4, 14, 32 + flap / 2, 2.2, 0, 27 + flap, 1.2), ::skin, Part.TAIL)
            fin(pts(42, 24, 38, 32), pts(34, 18, 28, 21, 30, 28))
            fin(pts(42, 46, 38, 38), pts(34, 52, 28, 49, 30, 42))
            shape(pts(99, 35, 95, 22, 84, 11 + flap / 2, 68, 7 + flap, 52, 12 + flap / 2, 41, 24, 38, 35, 41, 47, 52, 58, 68, 63 - flap, 84, 59 - flap / 2, 95, 48), top, smooth = true)
            brows(82.0, 26.0, 43.0)
        }
        2 -> {
            stroke(pts(38, 40, 24, 37, 10, 40 - flap, -8, 34 + flap), c.back[0], width = 1.3)
            fin(pts(44, 33, 38, 39), pts(36, 28, 31, 31, 33, 38))
            fin(pts(44, 47, 38, 41), pts(36, 52, 31, 49, 33, 42))
            shape(pts(86, 34, 78, 28, 70, 18, 58, 5 + flap, 44, -5 + flap, 48, 12 + flap, 48, 24, 40, 35, 38, 40, 40, 45, 48, 57, 48, 70 - flap, 43, 87 - flap, 58, 77 - flap, 70, 63, 78, 52, 86, 46), top, smooth = true)
            tube(pts3(100, 41, 2.2, 95, 40.5, 4, 88, 40, 6.5, 80, 40, 7, 70, 40, 5, 58, 40, 2), top())
            eye(88.0, 36.0, .75)
            if (length >= 30) eye(88.0, 45.0, .6)
        }
        else -> {
            tube(pts3(44, 34, 3.4, 30, 34, 2.2, 14, 31 + flap / 2, 1.5, 0, 24 + flap, .8), flat(c.back[1], c.back[0]), Part.TAIL)
            stroke(pts(30, 32, 20, 28), c.belly[1])
            fin(pts(46, 25, 42, 32), pts(38, 19, 32, 22, 35, 29))
            fin(pts(46, 43, 42, 36), pts(38, 49, 32, 46, 35, 39))
            shape(pts(100, 34, 90, 27, 78, 15, 66, 4 + flap, 58, 3 + flap, 50, 14 + flap / 2, 43, 26, 42, 34, 43, 43, 50, 56, 58, 68 - flap, 66, 67 - flap, 78, 55, 90, 42), top, smooth = true)
            brows(84.0, 27.5, 40.0)
        }
    }
}

/** Two raised eyes on the back of a ray, and the ridge between them. */
private fun OddBrush.brows(x: Double, far: Double, near: Double) {
    val mid = (far + near) / 2
    if (length >= 40) stroke(listOf(OddPoint(x - 6, mid), OddPoint(x - 34, mid)), c.back[2], width = 1.2)
    dot(x - 1.5, far, 2.8, c.back[2])
    dot(x - 1.5, near, 2.8, c.back[2])
    eye(x, far, .7)
    eye(x, near, .7)
}

private fun OddBrush.sawfish() {
    stretch = p.deep
    val k = if (short) .8 else 1.0
    if (p.variant == 2) {
        // From above.
        fin(pts(10, 27, 10, 33), listOf(OddPoint(10 - 7 * k, 22.0), OddPoint(10 - 11 * k, 20.0), OddPoint(10 - 7 * k, 30.0), OddPoint(10 - 9 * k, 37.0)))
        shape(pts(66, 26, 56, 14, 47, 7, 44, 10, 44, 26), top(), Part.FIN)
        shape(pts(66, 34, 56, 46, 47, 53, 44, 50, 44, 34), top(), Part.FIN)
        shape(pts(37, 26, 30, 18, 25, 17, 25, 27), top(), Part.FIN)
        shape(pts(37, 34, 30, 42, 25, 43, 25, 33), top(), Part.FIN)
        saw(68.0, 100.0, 30.0, 30.0, 3.6, 5.5, 9)
        shape(pts(73, 30, 70, 25, 62, 22, 50, 23, 34, 25, 20, 28, 8, 29, 8, 31, 20, 33, 34, 35, 50, 37, 62, 38, 70, 35), top(), smooth = true)
        shape(pts(40, 30, 32, 27, 30, 30, 32, 33), flat(c.fin[1], c.fin[1]), Part.FIN)
        shape(pts(22, 30, 16, 28, 14, 30, 16, 32), flat(c.fin[1], c.fin[1]), Part.FIN)
        eye(66.0, 26.0, .6)
        eye(66.0, 34.0, .6)
        return
    }
    val long = p.variant == 1
    // Tail, back fins, the far side fin.
    fin(pts(12, 27, 12, 32), listOf(OddPoint(12 - 7 * k, 17.0), OddPoint(12 - 13 * k, 10.0), OddPoint(12 - 9 * k, 24.0), OddPoint(12 - 8 * k, 31.0), OddPoint(12 - 8 * k, 38.0), OddPoint(12 - 2 * k, 35.0)))
    fin(pts(44, 23, 34, 25), pts(37, 13, 33, 12, 33, 24))
    fin(pts(25, 26, 17, 28), pts(20, 18, 16, 17, 16, 27))
    fin(pts(36, 35, 28, 34), pts(27, 42, 22, 42, 25, 34))
    val start = if (long) 55.0 else 66.0
    saw(start, 100.0, 31.0, if (long) 25.0 else 28.0, if (long) 1.9 else 2.9, if (long) 3.8 else 4.6, if (long) 14 else 8)
    val s = start - 66
    shape(
        listOf(OddPoint(74 + s, 31.0), OddPoint(68 + s, 26.0), OddPoint(58 + s, 21.5), OddPoint(46.0, 20.5), OddPoint(30.0, 24.0), OddPoint(11.0, 27.5), OddPoint(11.0, 32.0), OddPoint(30.0, 35.5), OddPoint(46.0, 38.0), OddPoint(60 + s, 37.5), OddPoint(70 + s, 35.0)),
        ::skin, smooth = true,
    )
    fin(listOf(OddPoint(60 + s, 35.0), OddPoint(46 + s, 35.0)), listOf(OddPoint(51 + s, 43.0), OddPoint(43 + s, 47.0), OddPoint(40 + s, 46.0), OddPoint(44 + s, 37.0)), rim = c.outline)
    if (length >= 40) for (i in 0..2) stroke(listOf(OddPoint(57 + s - i * 3, 28.0), OddPoint(56 + s - i * 3, 32.0)), c.gill)
    if (length >= 30) stroke(listOf(OddPoint(69 + s, 34.0), OddPoint(63 + s, 34.5)), c.mouth)
    eye(66 + s, 27.5, .75)
}

/** Seen from above: dark in the middle, lighter towards the sides. */
private fun OddBrush.top(): OddShade = { x, y, t, v, n ->
    val w = abs(v - .5) * 2 + dither(x, y, n)
    marked(if (w < .3) c.back[0] else if (w < .72) c.back[1] else c.back[2], x, y, t, v, n)
}

/** The snout with teeth along both edges, from [x0] to [x1]. */
private fun OddBrush.saw(x0: Double, x1: Double, y0: Double, y1: Double, half: Double, reach: Double, teeth: Int) {
    val count = minOf(teeth, floor((x1 - x0 - 9) * scale / 4).toInt() + 1)
    for (i in 0 until count) {
        val x = x0 + 8 + (x1 - x0 - 9) * i / maxOf(1, count - 1)
        val y = y0 + (y1 - y0) * (x - x0) / (x1 - x0)
        stroke(listOf(OddPoint(x, y - reach), OddPoint(x, y + reach)), c.belly[0], part = Part.FIN)
    }
    tube(listOf(OddPoint(x1, y1, half * .7), OddPoint((x0 + x1) / 2, (y0 + y1) / 2, half), OddPoint(x0, y0, half * 1.4)), flat(c.back[2], c.back[1]))
}

// ---- those that walk ----

private fun OddBrush.salamander() {
    val thick = p.deep
    val swing = if (short) 5 else 0
    val spine = when (p.variant) {
        1 -> pts3(97, 24, 3.5, 91, 21, 7, 83, 20, 7.6, 75, 22, 6, 64, 23, 7, 50, 24, 7, 38, 24, 5.6, 26, 23, 4, 14, 20 + swing / 2, 2.6, 0, 15 + swing, 1)
        2 -> pts3(99, 28, 3.5, 92, 25, 6.4, 82, 23, 7.2, 73, 24, 6.4, 60, 23, 8, 46, 24, 8, 34, 25, 6.2, 22, 24, 4.8, 10, 22 + swing / 2, 3.2, 0, 21 + swing, 1.4)
        else -> pts3(98, 22, 3, 92, 19, 5.2, 85, 18, 5.4, 78, 20, 4.2, 66, 22, 5.6, 52, 23, 5.8, 41, 24, 4.9, 30, 27, 3.7, 19, 26, 2.8, 9, 18 + swing / 2, 2, 2, 9 + swing, 1.1)
    }
    val mid = spine[4].y
    val body = spine.mapIndexed { i, q -> q.copy(r = q.r * (if (i < 3) (1 + thick) / 2 else thick)) }
    val drop = 5.8 * (thick - 1).coerceAtLeast(-.3)
    val far = flat(c.back[0], c.back[0])
    val leg = if (p.variant == 2) 3.2 else 2.5
    limb(listOf(OddPoint(66.0, mid + 3, leg), OddPoint(62.0, mid + 10 + drop, leg * .9), OddPoint(67.0, mid + 15 + drop, leg * .8)), 2, far)
    limb(listOf(OddPoint(40.0, mid + 3, leg), OddPoint(45.0, mid + 10 + drop, leg * .9), OddPoint(50.0, mid + 15 + drop, leg * .8)), 2, far)
    if (p.variant != 0) {
        // The skin along the tail.
        val h = if (p.variant == 1) 6.0 else 4.0
        val up = body.drop(6).map { OddPoint(it.x, it.y - it.r - h * (if (it.x > 30) .3 else if (it.x < 5) .1 else 1.0)) }
        val down = body.drop(7).map { OddPoint(it.x, it.y + it.r + h * .6 * (if (it.x > 25) .3 else if (it.x < 5) .1 else 1.0)) }
        shape(up + down.reversed() + body.drop(6).take(1), flat(c.fin[0], c.fin[0]), Part.TAIL)
    }
    if (p.variant == 1) gill(pts(80, 15, 78, 5, 74, -1))
    tube(body, ::skin)
    limb(listOf(OddPoint(72.0, mid + 3 + drop / 2, leg * 1.2), OddPoint(77.0, mid + 10 + drop, leg), OddPoint(82.0, mid + 15 + drop, leg * .9)), 3)
    limb(listOf(OddPoint(42.0, mid + 2 + drop / 2, leg * 1.4), OddPoint(35.0, mid + 9 + drop, leg * 1.1), OddPoint(39.0, mid + 15 + drop, leg * .9)), 3)
    if (p.variant == 1) {
        gill(pts(78, 17, 71, 7, 65, 4))
        gill(pts(77, 20, 68, 15, 60, 14))
        gill(pts(77, 24, 69, 24, 62, 26))
    }
    val head = body[1]
    if (length >= 26) stroke(listOf(OddPoint(99.0, head.y + head.r * .5), OddPoint(91.0, head.y + head.r * .62), OddPoint(86.0, head.y + head.r * .4)), c.mouth)
    if (p.variant == 2 && length >= 40) {
        // The fold of skin along the flank.
        stroke(listOf(OddPoint(68.0, mid + 3), OddPoint(62.0, mid + 4.5), OddPoint(55.0, mid + 3), OddPoint(48.0, mid + 4.5)), c.back[0])
        eye(91.0, head.y - head.r * .45, .55)
    } else {
        eye(91.0, head.y - head.r * .35, if (p.variant == 1) .7 else .8)
    }
}

/** One feathery gill: a stem with fringes on both sides. */
private fun OddBrush.gill(stem: List<OddPoint>) {
    tube(stem.mapIndexed { i, q -> q.copy(r = 2.3 - i * .6) }, { x, y, _, _, _ -> if ((x + y) % 3 == 0) c.fin[1] else c.fin[0] }, Part.FIN, rim = c.outline)
}

private fun OddBrush.mudskipper() {
    stretch = p.deep
    val k = if (short) .85 else 1.0
    if (p.variant == 2) {
        // In the air, tail still bent from the push.
        val spine = pts3(94, 14, 5, 88, 12, 8.5, 79, 15, 9, 66, 21, 8.6, 52, 30, 7.4, 40, 41, 5.8, 32, 53, 4.4, 30, 63, 3.6)
        fin(pts(29, 60, 33, 64), listOf(OddPoint(22.0, 63.0), OddPoint(16.0, 70 * k), OddPoint(18.0, 78 * k), OddPoint(26.0, 82 * k), OddPoint(33.0, 75 * k)))
        fin(pts(70, 13, 58, 18), pts(63, -6, 56, -7, 48, 4, 50, 20), edge = c.pattern)
        fin(pts(51, 24, 36, 39), pts(39, 11, 30, 18, 26, 32, 31, 44), edge = c.pattern)
        fin(pts(54, 37, 43, 47), pts(54, 46, 48, 53, 42, 54))
        tube(spine, ::skin)
        armFin(pts3(72, 24, 4.4, 74, 32, 3.8), OddPoint(82.0, 43.0))
        goggles(86.0, 4.0)
        if (length >= 26) stroke(pts(99, 17, 92, 19, 86, 19), c.mouth)
        return
    }
    val open = p.variant == 1
    tailFan(12.0, 42.0, 3.0, 13 * k, 7.0)
    if (open) {
        fin(pts(68, 17, 52, 23), pts(67, -8, 60, -12, 50, -6, 42, 4, 46, 23), edge = c.pattern)
        fin(pts(47, 26, 18, 38), pts(42, 7, 32, 9, 20, 18, 11, 31), edge = c.pattern)
    } else {
        fin(pts(65, 17, 52, 23), pts(57, 0, 50, 2, 45, 11, 47, 24), edge = c.pattern)
        fin(pts(44, 27, 18, 38), pts(37, 17, 27, 20, 14, 31), edge = c.pattern)
    }
    fin(pts(42, 46, 22, 46), pts(36, 50, 25, 51, 18, 48))
    shape(pts(96, 24, 93, 15, 86, 9, 76, 9, 64, 15, 48, 23, 30, 32, 11, 39, 11, 45, 28, 48, 48, 48, 64, 44, 80, 38, 91, 33), ::skin, smooth = true)
    if (open) {
        shape(pts(96, 20, 93, 30, 82, 27), flat(Tone.black, Tone.wine))
    } else if (length >= 26) {
        stroke(pts(97, 25, 88, 27, 82, 25), c.mouth)
    }
    if (length >= 40) stroke(pts(76, 18, 73, 25, 74, 32), c.gill)
    armFin(pts3(66, 35, 5, 64, 43, 4.2), OddPoint(74.0, 52.0))
    goggles(85.0, 6.0)
}

/** The arm of a mudskipper: a muscle with a fan for a hand. */
private fun OddBrush.armFin(arm: List<OddPoint>, hand: OddPoint) {
    val wrist = arm.last()
    fin(
        listOf(OddPoint(wrist.x - 3, wrist.y), OddPoint(wrist.x + 3, wrist.y - 2)),
        listOf(OddPoint(wrist.x - 5, hand.y - 1), OddPoint(wrist.x, hand.y + 1), OddPoint(hand.x - 3, hand.y + 1), OddPoint(hand.x + 2, hand.y - 2)), rim = c.outline,
    )
    tube(arm, flat(c.back[1], c.back[0]), rim = c.outline)
}

/** Eyes that stand up from the top of the head. */
private fun OddBrush.goggles(x: Double, y: Double) {
    dot(x - 5, y + 1.5, 4.0, c.back[1])
    dot(x, y + 1, 5.2, c.back[2])
    eye(x + .5, y, 1.0)
}

private fun OddBrush.tripodfish() {
    stretch = p.deep
    val k = if (short) .85 else 1.0
    val stilt = c.fin[0]
    val wide = 1.2
    if (p.variant == 2) {
        stroke(pts(62, 34, 40, 42, 14, 44 - (if (short) 3 else 0), -6, 41), stilt, wide, Part.FIN)
        stroke(pts(60, 34, 40, 47, 16, 52 - (if (short) 3 else 0), -2, 51), c.fin[1], wide, Part.FIN)
        stroke(pts(12, 30, 4, 34, -10, 35), stilt, wide, Part.FIN)
    } else {
        stroke(pts(64, 32, 68, 50, 75, 72), c.fin[1], wide, Part.FIN)
        stroke(pts(62, 33, 60, 52, 62, 74), stilt, wide, Part.FIN)
        stroke(listOf(OddPoint(12.0, 30.0), OddPoint(8 * k, 48.0), OddPoint(3 * k, 74.0)), stilt, wide, Part.FIN)
    }
    fin(pts(13, 25, 13, 30), listOf(OddPoint(13 - 8 * k, 16.0), OddPoint(13 - 13 * k, 15.0), OddPoint(13 - 8 * k, 27.0), OddPoint(13 - 12 * k, 38.0), OddPoint(13 - 7 * k, 36.0)))
    fin(pts(54, 21, 43, 22), pts(48, 9, 42, 8, 38, 13, 41, 22))
    fin(pts(38, 33, 28, 31), pts(33, 41, 28, 41, 25, 32))
    // The feelers: long rays of the side fins, held up into the current.
    if (p.variant == 0) for (q in feelers(pts(40, -2, 28, 3, 22, 12))) stroke(listOf(OddPoint(66.0, 25.0), OddPoint((66 + q.x) / 2, q.y + 5), q), stilt, wide, Part.FIN)
    shape(pts(99, 29, 95, 25, 86, 21, 72, 19, 56, 20, 36, 22, 12, 25, 12, 30, 36, 33, 56, 35, 74, 35, 88, 34, 97, 32), ::skin, smooth = true)
    if (length >= 26) stroke(pts(100, 30, 90, 31, 84, 30), c.mouth)
    if (length >= 40) stroke(pts(78, 23, 76, 27, 77, 32), c.gill)
    if (p.variant == 1) for (q in feelers(pts(98, 3, 87, -4, 74, -8, 61, -7, 48, -3))) stroke(listOf(OddPoint(70.0, 26.0), OddPoint((70 + q.x) / 2 - 1, 11.0), q), stilt, wide, Part.FIN)
    if (p.variant == 2) for (q in feelers(pts(36, 2, 28, 10))) stroke(listOf(OddPoint(68.0, 26.0), OddPoint(54.0, q.y + 5), q), stilt, wide, Part.FIN)
    eye(90.0, 26.0, .6)
}

/** Every second one on a small drawing, where they would run into each other. */
private fun OddBrush.feelers(all: List<OddPoint>): List<OddPoint> = if (length >= 56) all else all.filterIndexed { i, _ -> i % 2 == 0 }

private fun OddBrush.blobfish() {
    stretch = p.deep
    gleam = .38
    val k = if (short) .85 else 1.0
    when (p.variant) {
        1 -> {
            tailFan(16.0, 33.0, 3.0, 15 * k, 10.0)
            fin(pts(60, 14, 18, 30), pts(54, 5, 42, 8, 28, 15, 14, 25))
            fin(pts(48, 50, 18, 36), pts(40, 54, 28, 49, 14, 41))
            shape(pts(98, 34, 95, 21, 86, 11, 73, 8, 58, 13, 40, 22, 15, 31, 15, 36, 38, 45, 56, 54, 74, 57, 89, 53, 96, 45), ::skin, smooth = true)
            fin(pts(62, 32, 60, 47), pts(50, 27, 41, 32, 39, 42, 45, 52, 54, 55), rim = c.outline)
            if (length >= 16) stroke(pts(98, 40, 88, 38, 80, 43), c.mouth, width = 1.8)
            tube(pts3(93, 27, 3, 97, 31, 4, 97, 34, 2.6), ::skin, rim = c.back[0])
            eye(83.0, 24.0, .85)
        }
        2 -> {
            tailFan(12.0, 46.0, 4.0, 12 * k, 8.0)
            fin(pts(46, 32, 18, 48), pts(36, 19, 22, 25, 9, 38))
            shape(pts(92, 26, 84, 13, 70, 8, 56, 13, 42, 26, 26, 37, 11, 43, 10, 51, 26, 57, 50, 60, 74, 61, 92, 59, 99, 50, 97, 38), ::skin, smooth = true)
            fin(pts(48, 42, 44, 54), pts(36, 38, 28, 45, 28, 55, 38, 60), rim = c.outline)
            if (length >= 16) stroke(pts(98, 51, 90, 44, 78, 44, 66, 51), c.mouth, width = 2.0)
            if (length >= 40) {
                stroke(pts(93, 55, 82, 51, 70, 55), c.back[0])
                stroke(pts(62, 33, 58, 41, 60, 49), c.back[0])
            }
            nose(91.0, 29.0, 7.5)
            eye(74.0, 25.0, .8)
        }
        else -> {
            tailFan(12.0, 52.0, 4.0, 12 * k, 9.0)
            fin(pts(44, 28, 18, 52), pts(32, 17, 18, 27, 8, 40))
            shape(pts(90, 22, 82, 9, 67, 3, 51, 8, 40, 22, 28, 37, 11, 48, 10, 56, 24, 64, 44, 72, 64, 76, 82, 74, 93, 65, 96, 50, 94, 36), ::skin, smooth = true)
            fin(pts(44, 46, 40, 60), pts(32, 40, 22, 47, 22, 59, 32, 66), rim = c.outline)
            // A wide mouth, turned down at both ends.
            if (length >= 16) stroke(pts(97, 60, 88, 52, 75, 51, 62, 60), c.mouth, width = 2.4)
            if (length >= 40) stroke(pts(91, 65, 80, 60, 69, 65), c.back[0])
            nose(88.0, 30.0, 9.0)
            eye(67.0, 27.0, .85)
        }
    }
}

/** The big soft nose that hangs over the mouth. */
private fun OddBrush.nose(x: Double, y: Double, r: Double) =
    tube(listOf(OddPoint(x - r * .3, y - r * .7, r * .55), OddPoint(x + r * .15, y + r * .3, r * .8), OddPoint(x + r * .5, y + r * 1.2, r * .95), OddPoint(x + r * .5, y + r * 1.5, r * .8)), { x1, y1, t, _, n ->
        if (t + dither(x1, y1, n) < .6) c.back[2] else c.belly[0]
    }, rim = c.back[0])

// ---- parts that several animals share ----

/** A round tail at [x], [y] that reaches [len] back. */
private fun OddBrush.tailFan(x: Double, y: Double, root: Double, len: Double, half: Double) = fin(
    listOf(OddPoint(x + 2, y - root), OddPoint(x + 2, y + root)),
    listOf(OddPoint(x - len * .55, y - half), OddPoint(x - len * .88, y - half * .65), OddPoint(x - len, y), OddPoint(x - len * .88, y + half * .65), OddPoint(x - len * .55, y + half)),
    part = Part.TAIL,
)

/** A leg along [spine], with [toes] at its end. */
private fun OddBrush.limb(spine: List<OddPoint>, toes: Int, shade: OddShade = flat(c.back[2], c.back[1])) {
    val end = spine.last()
    val tone = shade(0, 0, 1.0, .9, 4)
    if (length >= 30) for (i in 0 until toes) {
        val u = if (toes < 2) 0.0 else i / (toes - 1.0)
        stroke(listOf(end, OddPoint(end.x + 2 + 4.5 * u, end.y + 3.5 - 3 * u)), tone, width = 1.2)
    }
    tube(spine, shade, rim = c.outline)
}

/** Long teeth along [jaw], pointing up (-1) or down (1). */
private fun OddBrush.teeth(jaw: List<OddPoint>, way: Int, size: Double) {
    if (length < 20) return
    val edge = smoothLine(jaw)
    val step = maxOf(3.0, length / 16.0)
    var next = step * .4
    var walked = 0.0
    var i = 0
    for ((a, b) in edge.zipWithNext()) {
        walked += hypot(b.x - a.x, b.y - a.y) * scale
        if (walked < next) continue
        next += step
        val high = size * (if (i++ % 2 == 0) 1.0 else .6)
        val foot = maxOf(1.0, size * .3)
        if (length >= 56) shape(listOf(OddPoint(b.x - foot, b.y), OddPoint(b.x + foot, b.y), OddPoint(b.x - foot * .4, b.y + way * high)), flat(Tone.white, Tone.white))
        stroke(listOf(b, OddPoint(b.x - .5, b.y + way * high * .7)), Tone.white)
    }
}

/** Thorns along the back and belly of a tube, [gap] units apart, between two points of the [spine]. */
private fun OddBrush.spikes(spine: List<OddPoint>, gap: Double, size: Double, from: Int, until: Int) {
    val line = smoothLine(spine)
    var walked = 0.0
    for (i in 1 until line.size - 1) {
        val a = line[i - 1]
        val b = line[i + 1]
        val q = line[i]
        walked += hypot(q.x - a.x, q.y - a.y)
        if (walked < gap) continue
        walked = 0.0
        val at = i * (spine.size - 1.0) / line.size
        if (at < from - 1.5 || at > until) continue
        val len = hypot(b.x - a.x, b.y - a.y)
        val nx = -(b.y - a.y) / len
        val ny = (b.x - a.x) / len
        val out = q.r + size * (if (at > 5) .7 else 1.0)
        stroke(listOf(q, OddPoint(q.x + nx * out, q.y + ny * out)), c.back[1], width = 1.4)
        stroke(listOf(q, OddPoint(q.x - nx * out * .95, q.y - ny * out * .95)), c.belly[1], width = 1.4)
    }
}

/** Bony thorns on the outline of a body. */
private fun OddBrush.studs(at: List<OddPoint>, size: Double) {
    val mid = OddPoint(52.0, 46.0)
    for (q in at) {
        val d = hypot(q.x - mid.x, q.y - mid.y)
        stroke(listOf(q, OddPoint(q.x + (q.x - mid.x) / d * size, q.y + (q.y - mid.y) / d * size)), c.back[2], width = 1.4)
    }
}

/** Filaments of skin that stand out from a body around its middle. */
private fun OddBrush.hairs(at: List<OddPoint>, size: Double) {
    val mid = OddPoint(54.0, 48.0)
    val line = smoothLine(at).filterIndexed { i, _ -> i % maxOf(2, (260 / length)) == 0 }
    line.forEachIndexed { i, q ->
        val d = hypot(q.x - mid.x, q.y - mid.y)
        val l = size * (if (i % 2 == 0) 1.0 else .65)
        val end = OddPoint(q.x + (q.x - mid.x) / d * l - 3, q.y + (q.y - mid.y) / d * l)
        stroke(listOf(q, OddPoint((q.x + end.x) / 2 + 1.5, (q.y + end.y) / 2), end), if (i % 2 == 0) c.fin[0] else c.fin[1], part = Part.FIN)
    }
}

// ---- the brush ----

/** A point, and the half width of a tube there. */
private data class OddPoint(val x: Double, val y: Double, val r: Double = 0.0)

private fun pts(vararg n: Number): List<OddPoint> = List(n.size / 2) { OddPoint(n[it * 2].toDouble(), n[it * 2 + 1].toDouble()) }

private fun pts3(vararg n: Number): List<OddPoint> = List(n.size / 3) { OddPoint(n[it * 3].toDouble(), n[it * 3 + 1].toDouble(), n[it * 3 + 2].toDouble()) }

/** The colour at pixel x, y: t from head (0) to tail (1), v from back (0) to belly (1), n the depth there in pixels. */
private typealias OddShade = (x: Int, y: Int, t: Double, v: Double, n: Int) -> Tone

private class OddForm(private val natural: Colours, private val draw: OddBrush.() -> Unit) : TemplateArt {
    override fun paint(length: Int, p: TemplatePaint): SpriteCanvas {
        val variant = p.variant.coerceIn(0, 2)
        val colours = p.c.over(natural)
        fun drawn(scale: Double, short: Boolean = false, spots: Spots? = null) =
            OddBrush(scale, length, TemplatePaint(colours, p.pat, spots, variant, p.deep, short)).apply(draw)
        // The animal decides how far it reaches; the scale follows, so that its longest side is the length.
        // The second swimming frame keeps the scale of the first.
        var scale = length / 100.0
        scale *= length.toDouble() / drawn(scale).longest()
        while (drawn(scale).longest() > length) scale *= .985
        return drawn(scale, p.shortTail, p.spots).trimmed()
    }
}
private class OddBrush(val scale: Double, val length: Int, val p: TemplatePaint) {
    val c: Colours = p.c
    val short: Boolean = p.shortTail

    /** Multiplies every height. */
    var stretch: Double = 1.0

    /** Where the highlight streak begins; further back on an animal whose eye would be in it. */
    var gleam: Double = .16

    private val sheet = SpriteCanvas(ceil(150 * scale).toInt() + 12, ceil(260 * scale).toInt() + 12)
    private var left = Int.MAX_VALUE
    private var right = Int.MIN_VALUE
    private var upper = Int.MAX_VALUE
    private var lower = Int.MIN_VALUE

    private val blots: List<DoubleArray> = p.spots?.let { s ->
        List(s.n) { i ->
            doubleArrayOf(.12 + chance(s.seed + i * 31) * .8, s.vMin + chance(s.seed + i * 57 + 9) * (s.vMax - s.vMin), s.r * (.7 + chance(s.seed + i * 83) * .6))
        }
    }.orEmpty()

    /** The spots on the shape that is being painted, in pixels. */
    private var placed: List<OddPoint> = emptyList()

    /**
     * Puts the spots where [t] and [v] of a painted pixel come closest to theirs. They stay round, small on
     * a thin body, and apart from each other. [n] is 0 where nothing is painted.
     */
    private inline fun place(cells: Int, t: (Int) -> Double, v: (Int) -> Double, n: (Int) -> Int, long: Double, at: (Int) -> OddPoint) {
        val found = mutableListOf<OddPoint>()
        for ((bt, bv, br) in blots) {
            var best = -1
            var least = Double.MAX_VALUE
            for (k in 0 until cells) {
                val depth = n(k)
                if (depth == 0) continue
                val dt = (t(k) - bt) * long
                val dv = (v(k) - bv) * depth
                if (dt * dt + dv * dv < least) {
                    least = dt * dt + dv * dv
                    best = k
                }
            }
            if (best < 0) continue
            val spot = at(best).copy(r = maxOf(.75, minOf(br * length, n(best) * .14, length * .05)))
            if (found.none { hypot(it.x - spot.x, it.y - spot.y) < it.r + spot.r + 1 }) found += spot
        }
        placed = found
    }
    private fun px(x: Double) = (x + 25) * scale + 6
    private fun py(y: Double) = (y * stretch + 60) * scale + 6

    private fun put(x: Int, y: Int, tone: Tone, part: Part) {
        sheet.put(x, y, tone, part)
        left = minOf(left, x)
        right = maxOf(right, x)
        upper = minOf(upper, y)
        lower = maxOf(lower, y)
    }

    fun longest(): Int = maxOf(right - left, lower - upper) + 1

    fun trimmed(): SpriteCanvas {
        check(sheet.lost == 0) { "${sheet.lost} pixels beside the sheet" }
        val out = SpriteCanvas(right - left + 1, lower - upper + 1)
        for (y in upper..lower) for (x in left..right) sheet.toneAt(x, y)?.let { out.put(x - left, y - upper, it, sheet.partAt(x, y)!!) }
        return out
    }

    // -- shades --

    /** Half a pixel up or down in turn, so that two bands meet in a checker row: UI spec 5.2, step 5. */
    fun dither(x: Int, y: Int, n: Int): Double = if (n > 7) (if ((x + y) and 1 == 1) .55 else -.55) / n else 0.0

    /** The mockup's fish skin: five bands, a highlight streak, then the pattern and the spots. */
    fun skin(x: Int, y: Int, t: Double, v: Double, n: Int): Tone {
        val at = v + dither(x, y, n)
        var i = 0
        while (i < 4 && at > BANDS[i]) i++
        val streak = n > 6 && v > .2 && v < .2 + 1.7 / n && t > gleam && t < .66 && !(t > .5 && t < .55)
        return marked(if (streak) c.highlight else c.ramp[i], x, y, t, v, n)
    }

    /** [base], or the pattern's colour where the pattern or a spot is. */
    fun marked(base: Tone, x: Int, y: Int, t: Double, v: Double, n: Int): Tone {
        val hit = when (p.pat) {
            Pattern.waves -> v < .48 && t > .13 && sin((t * 13 + sin(v * 9 + t * 3) * .28) * TURN) > .15
            Pattern.lines -> n > 5 && v > .14 && v < .74 && t > .2 && (v * n).toInt() % (if (n > 10) 3 else 2) == 1
            Pattern.band -> v > .4 && v < .4 + maxOf(.1, 1.4 / n) && t > .18
            Pattern.bars -> t > .24 && t < .94 && v < .82 && (t * 7.2) % 1 < .36
            Pattern.zebra -> t > .2 && t < .96 && (t * 5.5 + sin(v * 4) * .12) % 1 < .4
            Pattern.net -> n > 7 && v > .1 && v < .8 && t > .22 && ((x + y * 2) % 6 == 0 || (x - y * 2 + 6000) % 6 == 0)
            Pattern.lateral -> t > .2 && abs(v - (.34 + .2 * ((t - .3) * 3).coerceIn(0.0, 1.0))) < .75 / n
            Pattern.swirl -> t < .42 && sin(t * 46 + v * 9) * sin(v * 13 - t * 20 + TURN / 4) > .25
            Pattern.none -> false
        }
        if (hit) return c.pattern
        return if (placed.any { hypot(x - it.x, y - it.y) < it.r }) c.pattern else base
    }

    fun flat(light: Tone, dark: Tone): OddShade = { _, _, _, v, n -> if (n > 2 && v > .6) dark else light }

    fun shades(a: Tone, b: Tone, c: Tone, d: Tone): OddShade = { x, y, _, v, n ->
        val at = v + dither(x, y, n)
        if (at < .2) a else if (at < .5) b else if (at < .8) c else d
    }

    /** Skin with a dark line across it on every [every]th pixel of the way: bony rings. */
    fun ringed(every: Int): OddShade = { x, y, t, v, n ->
        val tone = skin(x, y, t, v, n)
        val along = (t * tubeLength).toInt()
        if (length >= 30 && n > 3 && v > .12 && along % every == 0) c.ramp[(c.ramp.indexOf(tone) - 1).coerceAtLeast(0)] else tone
    }

    /** A leaf: a dark vein along the middle. */
    fun veined(): OddShade = { _, _, t, v, n -> if (n > 3 && abs(v - .5) < .8 / n && t < .8) c.fin[1] else c.fin[0] }

    /** The length in pixels of the tube that is being painted. */
    private var tubeLength = 1.0

    // -- shapes --

    /** A closed outline, filled. [rim] is a line around it, only where it lies over something else. */
    fun shape(outline: List<OddPoint>, shade: OddShade, part: Part = Part.BODY, rim: Tone? = null, smooth: Boolean = false) {
        val edge = if (smooth) smoothLoop(outline) else outline
        val xs = DoubleArray(edge.size) { px(edge[it].x) }
        val ys = DoubleArray(edge.size) { py(edge[it].y) }
        val x0 = floor(xs.min()).toInt()
        val x1 = ceil(xs.max()).toInt()
        val y0 = floor(ys.min()).toInt()
        val y1 = ceil(ys.max()).toInt()
        val w = x1 - x0 + 1
        val h = y1 - y0 + 1
        val on = BooleanArray(w * h)
        for (row in 0 until h) for (column in 0 until w) on[row * w + column] = inside(xs, ys, x0 + column + .5, y0 + row + .5)
        rim?.let { surround(on, x0, y0, w, h, it) }
        val firsts = IntArray(w) { column -> (0 until h).firstOrNull { on[it * w + column] } ?: 0 }
        val depths = IntArray(w) { column -> ((0 until h).lastOrNull { on[it * w + column] } ?: -1) - firsts[column] + 1 }
        place(
            on.size, { 1 - (it % w + .5) / w }, { (it / w - firsts[it % w] + .5) / depths[it % w] },
            { if (on[it]) depths[it % w] else 0 }, w.toDouble(),
        ) { OddPoint((x0 + it % w).toDouble(), (y0 + it / w).toDouble()) }
        for (column in 0 until w) {
            val n = depths[column]
            if (n < 1) continue
            val first = firsts[column]
            val last = first + n - 1
            for (row in first..last) {
                if (on[row * w + column]) {
                    val t = 1 - (column + .5) / w
                    put(x0 + column, y0 + row, shade(x0 + column, y0 + row, t, (row - first + .5) / n, n), part)
                }
            }
        }
    }

    private fun inside(xs: DoubleArray, ys: DoubleArray, x: Double, y: Double): Boolean {
        var odd = false
        var j = xs.size - 1
        for (i in xs.indices) {
            if ((ys[i] > y) != (ys[j] > y) && x < (xs[j] - xs[i]) * (y - ys[i]) / (ys[j] - ys[i]) + xs[i]) odd = !odd
            j = i
        }
        return odd
    }

    private fun surround(on: BooleanArray, x0: Int, y0: Int, w: Int, h: Int, rim: Tone) {
        fun at(x: Int, y: Int) = x in 0 until w && y in 0 until h && on[y * w + x]
        for (y in -1..h) for (x in -1..w) {
            if (at(x, y) || !(at(x + 1, y) || at(x - 1, y) || at(x, y + 1) || at(x, y - 1))) continue
            if (sheet.toneAt(x0 + x, y0 + y) != null) put(x0 + x, y0 + y, rim, sheet.partAt(x0 + x, y0 + y)!!)
        }
    }

    /** A round body along [spine], from head to tail; its back is on the left hand of that way. Never thinner than a pixel. */
    fun tube(spine: List<OddPoint>, shade: OddShade, part: Part = Part.BODY, rim: Tone? = null) {
        val line = smoothLine(spine).map { OddPoint(px(it.x), py(it.y), maxOf(it.r * scale, .55)) }
        val x0 = floor(line.minOf { it.x - it.r }).toInt() - 1
        val y0 = floor(line.minOf { it.y - it.r }).toInt() - 1
        val w = ceil(line.maxOf { it.x + it.r }).toInt() + 2 - x0
        val h = ceil(line.maxOf { it.y + it.r }).toInt() + 2 - y0
        val near = DoubleArray(w * h) { Double.MAX_VALUE }
        val ts = DoubleArray(w * h)
        val vs = DoubleArray(w * h)
        val ns = IntArray(w * h)
        val total = line.zipWithNext { a, b -> hypot(b.x - a.x, b.y - a.y) }.sum()
        var walked = 0.0
        for ((a, b) in line.zipWithNext()) {
            val long = hypot(b.x - a.x, b.y - a.y)
            if (long == 0.0) continue
            val ux = (b.x - a.x) / long
            val uy = (b.y - a.y) / long
            val steps = ceil(long * 2).toInt()
            for (i in 0..steps) {
                val u = i.toDouble() / steps
                val cx = a.x + (b.x - a.x) * u
                val cy = a.y + (b.y - a.y) * u
                val r = a.r + (b.r - a.r) * u
                for (y in floor(cy - r).toInt()..ceil(cy + r).toInt()) for (x in floor(cx - r).toInt()..ceil(cx + r).toInt()) {
                    val dx = x + .5 - cx
                    val dy = y + .5 - cy
                    val d = hypot(dx, dy)
                    val k = (y - y0) * w + x - x0
                    if (d > r || d / r >= near[k]) continue
                    near[k] = d / r
                    ts[k] = (walked + long * u) / total
                    vs[k] = ((1 - (dx * -uy + dy * ux) / r) / 2).coerceIn(0.0, 1.0)
                    ns[k] = maxOf(1, floor(r * 2 + .5).toInt())
                }
            }
            walked += long
        }
        val on = BooleanArray(w * h) { ns[it] > 0 }
        rim?.let { surround(on, x0, y0, w, h, it) }
        tubeLength = total
        place(on.size, { ts[it] }, { vs[it] }, { ns[it] }, total) { OddPoint((x0 + it % w).toDouble(), (y0 + it / w).toDouble()) }
        for (k in on.indices) if (on[k]) put(x0 + k % w, y0 + k / w, shade(x0 + k % w, y0 + k / w, ts[k], vs[k], ns[k]), part)
    }

    /** A line of one colour, [width] units wide but at least a pixel. */
    fun stroke(points: List<OddPoint>, tone: Tone, width: Double = 0.0, part: Part = Part.BODY) {
        if (width * scale > 1.3) {
            tube(points.map { it.copy(r = width / 2) }, { _, _, _, _, _ -> tone }, part)
            return
        }
        for ((a, b) in smoothLine(points).zipWithNext()) {
            val steps = maxOf(1, ceil(maxOf(abs(px(b.x) - px(a.x)), abs(py(b.y) - py(a.y)))).toInt())
            for (i in 0..steps) {
                val u = i.toDouble() / steps
                put(floor(px(a.x + (b.x - a.x) * u)).toInt(), floor(py(a.y + (b.y - a.y) * u)).toInt(), tone, part)
            }
        }
    }

    fun dot(x: Double, y: Double, r: Double, tone: Tone) {
        val cx = px(x)
        val cy = py(y)
        val radius = maxOf(r * scale, .75)
        for (b in floor(cy - radius).toInt()..ceil(cy + radius).toInt()) for (a in floor(cx - radius).toInt()..ceil(cx + radius).toInt()) {
            if (hypot(a + .5 - cx, b + .5 - cy) <= radius) put(a, b, tone, Part.BODY)
        }
    }

    /** A fin between its [root] and its outer edge [tips], with rays from the one to the other. */
    fun fin(root: List<OddPoint>, tips: List<OddPoint>, edge: Tone? = null, rim: Tone? = null, part: Part = Part.FIN) {
        shape(listOf(root.first()) + tips + root.last(), { _, _, _, _, _ -> c.fin[0] }, part, rim)
        val outer = tips.zipWithNext { a, b -> hypot(b.x - a.x, b.y - a.y) }
        val total = outer.sum()
        val count = maxOf(2, (total * scale / (if (length > 44) 3.2 else 2.4)).toInt())
        for (i in 0..count) {
            var rest = total * i / count
            var j = 0
            while (j < outer.size - 1 && rest > outer[j]) rest -= outer[j++]
            val u = if (outer[j] == 0.0) 0.0 else (rest / outer[j]).coerceIn(0.0, 1.0)
            val end = OddPoint(tips[j].x + (tips[j + 1].x - tips[j].x) * u, tips[j].y + (tips[j + 1].y - tips[j].y) * u)
            val f = i.toDouble() / count
            val start = OddPoint(root[0].x + (root[1].x - root[0].x) * f, root[0].y + (root[1].y - root[0].y) * f)
            stroke(listOf(start, end), c.fin[1], part = part)
        }
        if (edge != null) for ((a, b) in tips.zipWithNext()) stroke(listOf(a, b), edge, part = part)
    }

    /** The mockup's eye, sized as in UI spec 5.2, step 10. */
    fun eye(x: Double, y: Double, r: Double) {
        val big = r * length
        val ex = floor(px(x)).toInt()
        val ey = floor(py(y)).toInt()
        fun dab(a: Int, b: Int, tone: Tone) = put(ex + a, ey + b, tone, Part.EYE)
        when {
            big < 30 -> {
                dab(0, 0, Tone.black)
                dab(-1, 0, Tone.white)
                if (big >= 22) {
                    dab(-1, -1, Tone.white)
                    dab(0, -1, Tone.white)
                }
            }
            big < 56 -> {
                for (a in -1..1) for (b in -1..1) dab(a, b, if (a >= 0 && b >= 0) Tone.black else Tone.white)
                dab(0, 0, Tone.white)
            }
            else -> {
                val radius = if (big > 84) 3 else 2
                for (a in -radius until radius) for (b in -radius until radius) {
                    val q = hypot(a + .5, b + .5)
                    if (q < radius + .1) dab(a, b, if (q < radius - .75) Tone.black else Tone.white)
                }
                dab(-1, -1, Tone.white)
            }
        }
    }

    private companion object {
        val BANDS = doubleArrayOf(.16, .4, .66, .9)
        const val TURN = 6.283
    }
}

private fun chance(seed: Int): Double {
    var n = (seed xor 61 xor (seed ushr 16)) * 9
    n = n xor (n ushr 4)
    n *= 0x27d4eb2d
    n = n xor (n ushr 15)
    return (n.toLong() and 0xFFFFFFFFL) / 4294967296.0
}

private fun between(a: OddPoint, b: OddPoint, c: OddPoint, d: OddPoint, u: Double): OddPoint {
    fun mix(a: Double, b: Double, c: Double, d: Double) =
        b + u * ((c - a) / 2 + u * (a - 2.5 * b + 2 * c - d / 2 + u * (1.5 * (b - c) + (d - a) / 2)))
    return OddPoint(mix(a.x, b.x, c.x, d.x), mix(a.y, b.y, c.y, d.y), maxOf(0.0, mix(a.r, b.r, c.r, d.r)))
}

/** A curve through [points]. */
private fun smoothLine(points: List<OddPoint>): List<OddPoint> {
    if (points.size < 3) return points
    return (0 until points.size - 1).flatMap { i ->
        List(8) { between(points[maxOf(0, i - 1)], points[i], points[i + 1], points[minOf(points.size - 1, i + 2)], it / 8.0) }
    } + points.last()
}

/** A closed curve through [points]. */
private fun smoothLoop(points: List<OddPoint>): List<OddPoint> = points.indices.flatMap { i ->
    val n = points.size
    List(6) { between(points[(i + n - 1) % n], points[i], points[(i + 1) % n], points[(i + 2) % n], it / 6.0) }
}