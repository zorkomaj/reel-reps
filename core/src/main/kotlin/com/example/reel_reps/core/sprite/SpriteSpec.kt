package com.example.reel_reps.core.sprite

import kotlinx.serialization.Serializable

/** What an animal looks like, in the roster file. Every field left out comes from the [form]. */
@Serializable
data class SpriteSpec(
    val form: SpriteForm,
    /** Multiplies the depth of the body, 0.6 to 1.5. */
    val deep: Double = 1.0,
    /** Multiplies the height of the fins, 0.5 to 1.6. */
    val finScale: Double = 1.0,
    /** Templates only: 0 to 2, a different arrangement of arms, shell or horns. */
    val variant: Int = 0,
    /** Merged key by key over the form's, like [shiny]. */
    val c: Colours? = null,
    val shiny: Colours? = null,
    // Each of these replaces the form's as a whole.
    val pat: Pattern? = null,
    val spots: Spots? = null,
    val marks: List<Mark>? = null,
    val fins: List<Fin>? = null,
    val finlets: List<Finlets>? = null,
    val threads: List<Thread>? = null,
    val tail: Tail? = null,
    val pec: Pectoral? = null,
    val eye: Eye? = null,
    val mouth: Mouth? = null,
)

/**
 * Colours of UI spec 5.2 under its short names. All may be left out, because one set is laid [over]
 * another. The properties below the constructor are for drawing: they always have a colour.
 */
@Serializable
data class Colours(
    /** Three: back, upper flank, flank. */
    val b: List<Tone>? = null,
    /** Two: belly, belly shade. */
    val e: List<Tone>? = null,
    /** Two: fin, fin ray. */
    val f: List<Tone>? = null,
    /** Pattern and spots. */
    val x: Tone? = null,
    /** Outline on lit edges. */
    val o: Tone? = null,
    /** Highlight streak. */
    val h: Tone? = null,
    /** Mouth. */
    val m: Tone? = null,
    /** Gill cover. */
    val g: Tone? = null,
    /** Outline over fins. */
    val fo: Tone? = null,
) {
    init {
        require(b == null || b.size == 3) { "b needs 3 colours: $b" }
        require(e == null || e.size == 2) { "e needs 2 colours: $e" }
        require(f == null || f.size == 2) { "f needs 2 colours: $f" }
    }

    /** These colours where there are any, else those of [base]. */
    fun over(base: Colours) = Colours(
        b ?: base.b, e ?: base.e, f ?: base.f, x ?: base.x, o ?: base.o, h ?: base.h, m ?: base.m, g ?: base.g, fo ?: base.fo,
    )

    val back: List<Tone> get() = b ?: listOf(Tone.slate, Tone.steel, Tone.mist)
    val belly: List<Tone> get() = e ?: listOf(Tone.white, Tone.mist)
    val fin: List<Tone> get() = f ?: listOf(Tone.steel, Tone.slate)

    /** The five shades from back to belly. */
    val ramp: List<Tone> get() = back + belly
    val pattern: Tone get() = x ?: Tone.steel
    val outline: Tone get() = o ?: Tone.dusk
    val highlight: Tone get() = h ?: Tone.white
    val mouth: Tone get() = m ?: outline
    val gill: Tone get() = g ?: back.first()
    val finOutline: Tone get() = fo ?: outline

    companion object {
        /** UI spec 5.2: laid over the colours of a shiny animal that has none of its own. */
        val GenericShiny = Colours(
            b = listOf(Tone.orange, Tone.amber, Tone.yellow),
            e = listOf(Tone.white, Tone.sand),
            f = listOf(Tone.pink, Tone.red),
            x = Tone.red,
            o = Tone.brown,
        )
    }
}

@Suppress("EnumEntryName")
@Serializable
enum class Pattern { waves, lines, band, bars, zebra, net, lateral, swirl, none }

@Suppress("EnumEntryName")
@Serializable
enum class TailKind { fork, lunate, round, trunc }

/** [n] random spots of radius [r], between [vMin] and [vMax] across the body. */
@Serializable
data class Spots(val n: Int, val r: Double, val seed: Int, val vMin: Double = .12, val vMax: Double = .8)

/** A blotch, stretched [w] times lengthwise, with a [ring] around it on larger drawings. */
@Serializable
data class Mark(val t: Double, val v: Double, val r: Double, val w: Double = 1.0, val c: Tone, val ring: Tone? = null)

@Serializable
data class Fin(
    /** On the belly instead of the back. */
    val d: Boolean = false,
    val a: Double,
    val b: Double,
    /** The heights from [a] to [b], at least two, evenly spaced. */
    val h: List<Double>,
    /** How far the fin leans towards the tail per unit of height. */
    val sw: Double = .5,
    /** The height between the rays is multiplied by this. */
    val sp: Double? = null,
    /** Art pixels from ray to ray. Left out: 3 above a length of 44, else 2. */
    val ray: Int? = null,
    /** Two: fill, ray. */
    val c: List<Tone>? = null,
    val edge: Tone? = null,
)

/** [n] single pixels along both edges from [a] to [b]. */
@Serializable
data class Finlets(val n: Int, val a: Double, val b: Double, val c: Tone)

/** A filament of length [l] that goes [dx] towards the tail and [dy] down for each pixel. */
@Serializable
data class Thread(
    val t: Double,
    val v: Double,
    val l: Double,
    val dx: Double,
    val dy: Double,
    val bend: Double = 0.0,
    val c: Tone,
)

@Serializable
data class Tail(
    val k: TailKind,
    val len: Double,
    /** Half its height. */
    val h: Double,
    /** `fork` only: where the notch begins. */
    val n: Double = .4,
    val c: List<Tone>? = null,
    val edge: Tone? = null,
)

@Serializable
data class Pectoral(
    val t: Double,
    val v: Double,
    val l: Double,
    val w: Double,
    val sl: Double = .35,
    val drop: Double = 0.0,
    val c: List<Tone>? = null,
    val edge: Tone? = null,
    val dots: Tone? = null,
)

@Serializable
data class Eye(val t: Double = .12, val v: Double = .36, val r: Double = 1.0, val c: Tone = Tone.white)

/** A line from there to the snout, rising by [up] per pixel. */
@Serializable
data class Mouth(val t: Double = .07, val v: Double = .62, val up: Double = 0.0)

/** Recolours the head up to [tEnd] on the upper three bands. */
@Serializable
data class Head(val tEnd: Double, val colour: Tone, val colour2: Tone)

/** Bends the midline: UI spec 5.2. */
@Serializable
data class Wave(val amplitude: Double, val cycles: Double, val phase: Double = 0.0)

/**
 * The generator's full recipe for a fish: the table in UI spec 5.2. All lengths are fractions of the
 * body's; `t` runs from the snout (0) to the root of the tail (1), `v` from the back (0) to the belly (1).
 */
@Serializable
data class Recipe(
    /** Height of the back above the midline as `t to h`, at least two points, `t` ascending from 0 to 1. */
    val top: List<Pair<Double, Double>>,
    /** Depth of the belly below the midline, in the same way. */
    val bot: List<Pair<Double, Double>>,
    val wave: Wave? = null,
    val fins: List<Fin>,
    val finlets: List<Finlets> = emptyList(),
    val threads: List<Thread> = emptyList(),
    val tail: Tail,
    val pec: Pectoral? = null,
    val pat: Pattern = Pattern.none,
    val spots: Spots? = null,
    val marks: List<Mark> = emptyList(),
    val head: Head? = null,
    val eye: Eye = Eye(),
    /** In place of [eye], for a flatfish. */
    val eyes: List<Eye>? = null,
    val mouth: Mouth = Mouth(),
    val gill: Double = .25,
    val nogill: Boolean = false,
    /** Where the five shading bands change. */
    val th: List<Double> = listOf(.16, .4, .66, .9),
    val c: Colours,
    val shiny: Colours? = null,
)

/** Every shape there is. One without art yet is drawn as a seabass. */
@Suppress("EnumEntryName")
@Serializable
enum class SpriteForm {
    // Fish from the mockup.
    seabass, seabream, mackerel, garfish, redmullet, mullet, flounder, horsemackerel, blackbream, johndory, conger,
    dentex, tuna, oarfish, gurnard, ballan, cuckoo, comber, ray,

    // Fish with new recipes.
    carp, minnow, trout, pike, catfish, sturgeon, perch, cichlid, discfish, gar, arapaima, snakehead, loach, goby, blenny,
    lionfish, scorpionfish, triggerfish, boxfish, puffer, butterflyfish, angelfish, parrotfish, grouper, barracuda,
    billfish, flyingfish, shark, hammerhead, lanternfish, hatchetfish, dragonfish, gulper, grenadier,

    // Templates: soft.
    octopus, squid, cuttlefish, nautilus, vampiresquid, jellyfish, boxjelly, combjelly, siphonophore, nudibranch,

    // Templates: shelled, and on the floor.
    crab, hermitcrab, lobster, crayfish, shrimp, isopod, horseshoecrab, seaspider, starfish, brittlestar, urchin,
    seacucumber, clam, snail,

    // Templates: odd bodies.
    seahorse, pipefish, seadragon, anglerfish, frogfish, molafish, manta, stingray, sawfish, salamander, tripodfish,
    blobfish, mudskipper,

    // Templates: invented.
    rainbownautilus, lanternjelly, leafserpent, crystalcrab, mooneel, islandturtle, kelpstag, glassmanta, bellsquid,
    emberkoi,
}
