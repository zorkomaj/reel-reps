package com.example.reel_reps.core.sprite

import com.example.reel_reps.core.sprite.Tone.amber
import com.example.reel_reps.core.sprite.Tone.aqua
import com.example.reel_reps.core.sprite.Tone.black
import com.example.reel_reps.core.sprite.Tone.brown
import com.example.reel_reps.core.sprite.Tone.clay
import com.example.reel_reps.core.sprite.Tone.copper
import com.example.reel_reps.core.sprite.Tone.deep
import com.example.reel_reps.core.sprite.Tone.dusk
import com.example.reel_reps.core.sprite.Tone.green
import com.example.reel_reps.core.sprite.Tone.ink
import com.example.reel_reps.core.sprite.Tone.leaf
import com.example.reel_reps.core.sprite.Tone.mist
import com.example.reel_reps.core.sprite.Tone.navy
import com.example.reel_reps.core.sprite.Tone.night
import com.example.reel_reps.core.sprite.Tone.orange
import com.example.reel_reps.core.sprite.Tone.peach
import com.example.reel_reps.core.sprite.Tone.pine
import com.example.reel_reps.core.sprite.Tone.pink
import com.example.reel_reps.core.sprite.Tone.red
import com.example.reel_reps.core.sprite.Tone.rust
import com.example.reel_reps.core.sprite.Tone.sand
import com.example.reel_reps.core.sprite.Tone.sea
import com.example.reel_reps.core.sprite.Tone.slate
import com.example.reel_reps.core.sprite.Tone.steel
import com.example.reel_reps.core.sprite.Tone.tan
import com.example.reel_reps.core.sprite.Tone.white
import com.example.reel_reps.core.sprite.Tone.wine
import com.example.reel_reps.core.sprite.Tone.wood
import com.example.reel_reps.core.sprite.Tone.yellow

/**
 * The recipes of the fish that the mockup does not have.
 *
 * Fins, tails and pectorals name no colours of their own, and there are next to no marks: many
 * species share a form, and each brings its colours in [Colours].
 */
object MoreFishForms {
    val recipes: Map<SpriteForm, Recipe> = mapOf(
        SpriteForm.carp to carp(),
        SpriteForm.minnow to minnow(),
        SpriteForm.trout to trout(),
        SpriteForm.pike to pike(),
        SpriteForm.catfish to catfish(),
        SpriteForm.sturgeon to sturgeon(),
        SpriteForm.perch to perch(),
        SpriteForm.cichlid to cichlid(),
        SpriteForm.discfish to discfish(),
        SpriteForm.gar to gar(),
        SpriteForm.arapaima to arapaima(),
        SpriteForm.snakehead to snakehead(),
        SpriteForm.loach to loach(),
        SpriteForm.goby to goby(),
        SpriteForm.blenny to blenny(),
        SpriteForm.lionfish to lionfish(),
        SpriteForm.scorpionfish to scorpionfish(),
        SpriteForm.triggerfish to triggerfish(),
        SpriteForm.boxfish to boxfish(),
        SpriteForm.puffer to puffer(),
        SpriteForm.butterflyfish to butterflyfish(),
        SpriteForm.angelfish to angelfish(),
        SpriteForm.parrotfish to parrotfish(),
        SpriteForm.grouper to grouper(),
        SpriteForm.barracuda to barracuda(),
        SpriteForm.billfish to billfish(),
        SpriteForm.flyingfish to flyingfish(),
        SpriteForm.shark to shark(),
        SpriteForm.hammerhead to hammerhead(),
        SpriteForm.lanternfish to lanternfish(),
        SpriteForm.hatchetfish to hatchetfish(),
        SpriteForm.dragonfish to dragonfish(),
        SpriteForm.gulper to gulper(),
        SpriteForm.grenadier to grenadier(),
    )

    // One function each, as in MockupForms.

    /** Long fin on a high back, barbels at the mouth. */
    private fun carp() = Recipe(
        top = listOf(.0 to .005, .06 to .055, .16 to .11, .32 to .165, .5 to .15, .72 to .095, .9 to .052, 1.0 to .05),
        bot = listOf(.0 to .035, .08 to .075, .22 to .115, .42 to .135, .65 to .11, .88 to .052, 1.0 to .05),
        fins = listOf(
            Fin(a = .34, b = .76, h = listOf(.04, .13, .095, .08, .075, .07, .03), sp = .8),
            Fin(d = true, a = .7, b = .81, h = listOf(.1, .08, .02)),
            Fin(d = true, a = .4, b = .49, h = listOf(.09, .07, .01), sw = .9),
        ),
        threads = listOf(
            Thread(t = .04, v = .95, l = .07, dx = .35, dy = .9, c = brown),
            Thread(t = .075, v = .97, l = .05, dx = .5, dy = .8, c = brown),
        ),
        tail = Tail(k = TailKind.fork, len = .21, h = .165, n = .42),
        pec = Pectoral(t = .27, v = .68, l = .13, w = .045),
        pat = Pattern.net,
        eye = Eye(t = .12, v = .36, c = yellow),
        mouth = Mouth(t = .045, v = .72),
        c = Colours(b = listOf(brown, wood, tan), e = listOf(sand, tan), f = listOf(copper, brown), x = brown, o = ink),
    )

    /** Small and plain: a large eye, one short fin in the middle of the back, a sharp fork. */
    private fun minnow() = Recipe(
        top = listOf(.0 to .015, .07 to .055, .2 to .085, .42 to .095, .7 to .06, .9 to .035, 1.0 to .032),
        bot = listOf(.0 to .025, .08 to .06, .24 to .09, .45 to .1, .7 to .065, .9 to .035, 1.0 to .032),
        fins = listOf(
            Fin(a = .46, b = .59, h = listOf(.13, .1, .04, .01), sw = .7),
            Fin(d = true, a = .62, b = .75, h = listOf(.1, .06, .02)),
            Fin(d = true, a = .44, b = .5, h = listOf(.07, .05, .01), sw = .9),
        ),
        tail = Tail(k = TailKind.fork, len = .23, h = .15, n = .35),
        pec = Pectoral(t = .27, v = .6, l = .11, w = .03),
        eye = Eye(t = .105, v = .42, r = 1.2, c = yellow),
        mouth = Mouth(t = .04, v = .5),
        gill = .23,
        c = Colours(b = listOf(pine, steel, mist), e = listOf(white, mist), f = listOf(tan, clay), x = slate, o = dusk),
    )

    /** The small second fin before the tail makes the salmon family. */
    private fun trout() = Recipe(
        top = listOf(.0 to .015, .07 to .055, .2 to .1, .4 to .12, .65 to .095, .88 to .05, 1.0 to .05),
        bot = listOf(.0 to .025, .08 to .06, .24 to .105, .45 to .115, .66 to .095, .88 to .05, 1.0 to .05),
        fins = listOf(
            Fin(a = .41, b = .57, h = listOf(.1, .1, .07, .03), sp = .85),
            Fin(a = .78, b = .83, h = listOf(.055, .06, .04), sw = 1.0),
            Fin(d = true, a = .69, b = .8, h = listOf(.1, .075, .02)),
            Fin(d = true, a = .47, b = .55, h = listOf(.08, .06, .01), sw = .9),
        ),
        tail = Tail(k = TailKind.trunc, len = .18, h = .145),
        pec = Pectoral(t = .25, v = .72, l = .13, w = .04),
        eye = Eye(t = .115, v = .36, c = yellow),
        mouth = Mouth(t = .125, v = .62),
        gill = .23,
        c = Colours(b = listOf(brown, wood, tan), e = listOf(sand, peach), f = listOf(wood, brown), x = ink, o = ink),
    )

    /** A long flat snout, and all the fins at the back, ready to dart. */
    private fun pike() = Recipe(
        top = listOf(.0 to .02, .07 to .026, .14 to .036, .22 to .07, .36 to .088, .62 to .088, .82 to .058, 1.0 to .04),
        bot = listOf(.0 to .032, .07 to .042, .16 to .056, .28 to .078, .48 to .088, .68 to .08, .85 to .05, 1.0 to .04),
        fins = listOf(
            Fin(a = .7, b = .86, h = listOf(.07, .12, .1, .05), sp = .85),
            Fin(d = true, a = .71, b = .86, h = listOf(.06, .11, .09, .04), sp = .85),
            Fin(d = true, a = .48, b = .55, h = listOf(.07, .06, .01), sw = .9),
        ),
        tail = Tail(k = TailKind.fork, len = .17, h = .14, n = .5),
        pec = Pectoral(t = .27, v = .76, l = .09, w = .035),
        spots = Spots(26, .014, 12, .2, .8),
        eye = Eye(t = .165, v = .24, r = .9, c = yellow),
        mouth = Mouth(t = .13, v = .56),
        gill = .27,
        c = Colours(b = listOf(deep, pine, green), e = listOf(sand, yellow), f = listOf(copper, brown), x = yellow, o = deep),
    )

    /** Broad flat head with long whiskers, a small fin on the back and a long one below. */
    private fun catfish() = Recipe(
        top = listOf(.0 to .02, .05 to .05, .14 to .075, .28 to .105, .45 to .095, .7 to .068, .9 to .045, 1.0 to .042),
        bot = listOf(.0 to .045, .05 to .08, .16 to .105, .34 to .12, .5 to .095, .72 to .065, .9 to .045, 1.0 to .042),
        fins = listOf(
            Fin(a = .29, b = .38, h = listOf(.14, .1, .03), sw = .7),
            Fin(a = .75, b = .81, h = listOf(.045, .05, .03), sw = 1.0),
            Fin(d = true, a = .54, b = .88, h = listOf(.05, .085, .08, .06, .02)),
            Fin(d = true, a = .43, b = .5, h = listOf(.06, .05, .01), sw = .9),
        ),
        threads = listOf(
            Thread(t = .03, v = .98, l = .17, dx = .55, dy = .7, c = ink),
            Thread(t = .015, v = .98, l = .1, dx = .1, dy = 1.0, c = ink),
        ),
        tail = Tail(k = TailKind.fork, len = .19, h = .135, n = .6),
        pec = Pectoral(t = .23, v = .8, l = .13, w = .045),
        eye = Eye(t = .12, v = .3, r = .7, c = yellow),
        mouth = Mouth(t = .08, v = .6),
        gill = .22,
        c = Colours(b = listOf(ink, brown, wood), e = listOf(sand, peach), f = listOf(brown, ink), x = ink, o = ink),
    )

    /** A pointed snout with whiskers under it, plates along the back, and the tail's upper lobe longer. */
    private fun sturgeon() = Recipe(
        top = listOf(.0 to .004, .08 to .022, .16 to .058, .28 to .085, .5 to .08, .75 to .05, .92 to .028, 1.0 to .026),
        bot = listOf(.0 to .012, .08 to .03, .18 to .052, .32 to .07, .55 to .068, .78 to .042, .92 to .026, 1.0 to .02),
        fins = listOf(
            Fin(a = .22, b = .74, h = listOf(.035, .035, .03), sw = .4, sp = .1, ray = 4),
            Fin(a = .76, b = .87, h = listOf(.1, .07, .03), sw = .8),
            Fin(a = .97, b = 1.1, h = listOf(.13, .17, .12), sw = 1.0),
            Fin(d = true, a = .78, b = .86, h = listOf(.075, .05, .01), sw = .8),
            Fin(d = true, a = .6, b = .67, h = listOf(.06, .04, .01), sw = .9),
        ),
        threads = listOf(
            Thread(t = .085, v = .98, l = .06, dx = .1, dy = 1.0, c = brown),
            Thread(t = .115, v = .98, l = .06, dx = .1, dy = 1.0, c = brown),
        ),
        tail = Tail(k = TailKind.fork, len = .24, h = .1, n = .3),
        pec = Pectoral(t = .24, v = .84, l = .14, w = .04, drop = .13),
        pat = Pattern.lateral,
        eye = Eye(t = .15, v = .36, r = .7, c = yellow),
        mouth = Mouth(t = .13, v = .85),
        gill = .23,
        c = Colours(b = listOf(dusk, slate, steel), e = listOf(white, mist), f = listOf(slate, dusk), x = white, o = night),
    )

    /** Two fins on a humped back, the first one all spines. */
    private fun perch() = Recipe(
        top = listOf(.0 to .005, .07 to .05, .18 to .115, .32 to .16, .5 to .14, .74 to .08, .9 to .045, 1.0 to .042),
        bot = listOf(.0 to .03, .08 to .07, .24 to .115, .44 to .13, .66 to .105, .88 to .045, 1.0 to .042),
        fins = listOf(
            Fin(a = .27, b = .54, h = listOf(.07, .15, .15, .12, .07, .02), sp = .7),
            Fin(a = .58, b = .77, h = listOf(.11, .09, .06, .02)),
            Fin(d = true, a = .64, b = .77, h = listOf(.11, .09, .03)),
            Fin(d = true, a = .32, b = .42, h = listOf(.11, .08, .01), sw = .9),
        ),
        tail = Tail(k = TailKind.fork, len = .2, h = .15, n = .6),
        pec = Pectoral(t = .28, v = .62, l = .13, w = .045),
        eye = Eye(t = .125, v = .38, r = 1.1, c = yellow),
        mouth = Mouth(t = .08, v = .62),
        c = Colours(b = listOf(pine, green, leaf), e = listOf(sand, mist), f = listOf(red, rust), x = deep, o = deep),
    )

    /** A steep forehead, and long fins that end in points over the tail. */
    private fun cichlid() = Recipe(
        top = listOf(.0 to .0, .05 to .06, .14 to .15, .28 to .205, .48 to .19, .72 to .125, .9 to .068, 1.0 to .062),
        bot = listOf(.0 to .045, .08 to .09, .24 to .145, .45 to .165, .68 to .125, .88 to .068, 1.0 to .062),
        fins = listOf(
            Fin(a = .22, b = .88, h = listOf(.03, .08, .08, .08, .1, .19, .06), sw = .75, sp = .8),
            Fin(d = true, a = .58, b = .86, h = listOf(.05, .08, .17, .04), sw = .8),
            Fin(d = true, a = .3, b = .39, h = listOf(.14, .1, .01), sw = 1.0),
        ),
        tail = Tail(k = TailKind.trunc, len = .22, h = .14),
        pec = Pectoral(t = .29, v = .56, l = .15, w = .05),
        eye = Eye(t = .145, v = .38, r = 1.15, c = yellow),
        mouth = Mouth(t = .05, v = .68),
        c = Colours(b = listOf(navy, sea, aqua), e = listOf(yellow, amber), f = listOf(sea, navy), x = navy, o = night),
    )

    /** As high as it is long. */
    private fun discfish() = Recipe(
        top = listOf(.0 to .01, .05 to .1, .16 to .215, .34 to .29, .54 to .28, .76 to .18, .92 to .065, 1.0 to .05),
        bot = listOf(.0 to .03, .06 to .115, .18 to .215, .36 to .285, .56 to .275, .77 to .175, .92 to .06, 1.0 to .05),
        fins = listOf(
            Fin(a = .36, b = .93, h = listOf(.03, .12, .08, .06, .06, .02), sw = .6),
            Fin(d = true, a = .42, b = .93, h = listOf(.03, .12, .08, .06, .06, .02), sw = .6),
            Fin(d = true, a = .3, b = .36, h = listOf(.06, .04, .01), sw = .9),
        ),
        tail = Tail(k = TailKind.fork, len = .22, h = .17, n = .55),
        pec = Pectoral(t = .3, v = .55, l = .16, w = .05),
        eye = Eye(t = .14, v = .4, r = 1.2, c = yellow),
        mouth = Mouth(t = .05, v = .62),
        gill = .25,
        c = Colours(b = listOf(steel, mist, white), e = listOf(white, mist), f = listOf(yellow, amber), x = slate, o = dusk),
    )

    /** Armour with a long toothed beak; the fins sit right before the tail. */
    private fun gar() = Recipe(
        top = listOf(.0 to .02, .04 to .02, .17 to .022, .23 to .042, .34 to .06, .65 to .06, .86 to .04, 1.0 to .034),
        bot = listOf(.0 to .022, .04 to .022, .17 to .026, .23 to .042, .34 to .06, .65 to .06, .86 to .04, 1.0 to .034),
        fins = listOf(
            Fin(a = .8, b = .91, h = listOf(.06, .1, .06), sw = .7),
            Fin(d = true, a = .78, b = .89, h = listOf(.06, .1, .06), sw = .7),
            Fin(d = true, a = .53, b = .59, h = listOf(.06, .05, .01), sw = .9),
        ),
        tail = Tail(k = TailKind.round, len = .16, h = .1),
        pec = Pectoral(t = .3, v = .7, l = .08, w = .03),
        pat = Pattern.net,
        eye = Eye(t = .215, v = .4, r = .75, c = yellow),
        mouth = Mouth(t = .2, v = .55),
        gill = .29,
        c = Colours(b = listOf(brown, pine, green), e = listOf(sand, mist), f = listOf(clay, brown), x = deep, o = ink),
    )

    /** A river giant: small flat head, deep behind, long fins that run into a small round tail. */
    private fun arapaima() = Recipe(
        top = listOf(.0 to .022, .07 to .035, .18 to .065, .34 to .095, .58 to .105, .8 to .078, .94 to .045, 1.0 to .036),
        bot = listOf(.0 to .012, .06 to .05, .18 to .09, .36 to .11, .58 to .11, .8 to .075, .94 to .042, 1.0 to .036),
        fins = listOf(
            Fin(a = .64, b = .97, h = listOf(.02, .07, .09, .1, .06), sw = .5),
            Fin(d = true, a = .62, b = .97, h = listOf(.02, .07, .09, .1, .06), sw = .5),
            Fin(d = true, a = .47, b = .53, h = listOf(.07, .05, .01), sw = .9),
        ),
        tail = Tail(k = TailKind.round, len = .12, h = .08),
        pec = Pectoral(t = .22, v = .8, l = .14, w = .035),
        pat = Pattern.net,
        eye = Eye(t = .095, v = .32, r = .8, c = yellow),
        mouth = Mouth(t = .085, v = .6, up = .55),
        gill = .22,
        c = Colours(b = listOf(deep, pine, slate), e = listOf(steel, mist), f = listOf(red, wine), x = red, o = ink),
    )

    /** A thick cylinder with one low fin along nearly all of the back. */
    private fun snakehead() = Recipe(
        top = listOf(.0 to .018, .05 to .04, .14 to .062, .28 to .08, .55 to .08, .82 to .058, 1.0 to .045),
        bot = listOf(.0 to .03, .05 to .055, .16 to .078, .32 to .085, .55 to .08, .82 to .055, 1.0 to .045),
        fins = listOf(
            Fin(a = .27, b = .93, h = listOf(.04, .075, .07, .07, .08, .09, .04), sw = .5),
            Fin(d = true, a = .48, b = .92, h = listOf(.04, .065, .065, .075, .04), sw = .5),
            Fin(d = true, a = .3, b = .36, h = listOf(.06, .05, .01), sw = .9),
        ),
        tail = Tail(k = TailKind.round, len = .17, h = .1),
        pec = Pectoral(t = .235, v = .62, l = .12, w = .055),
        eye = Eye(t = .085, v = .3, r = .85, c = amber),
        mouth = Mouth(t = .12, v = .62),
        gill = .22,
        c = Colours(b = listOf(ink, brown, wood), e = listOf(sand, tan), f = listOf(brown, ink), x = ink, o = ink),
    )

    /** A slim little bottom fish, its mouth low and full of whiskers. */
    private fun loach() = Recipe(
        top = listOf(.0 to .005, .05 to .04, .14 to .062, .32 to .07, .6 to .062, .85 to .05, 1.0 to .046),
        bot = listOf(.0 to .045, .06 to .055, .16 to .058, .34 to .064, .6 to .058, .85 to .046, 1.0 to .044),
        fins = listOf(
            Fin(a = .46, b = .58, h = listOf(.09, .09, .05, .02)),
            Fin(d = true, a = .72, b = .81, h = listOf(.07, .055, .01)),
            Fin(d = true, a = .48, b = .55, h = listOf(.055, .045, .01), sw = .9),
        ),
        threads = listOf(
            Thread(t = .012, v = .95, l = .07, dx = .1, dy = 1.0, c = brown),
            Thread(t = .045, v = .98, l = .07, dx = .25, dy = 1.0, c = brown),
            Thread(t = .08, v = .98, l = .06, dx = .45, dy = .9, c = brown),
        ),
        tail = Tail(k = TailKind.trunc, len = .15, h = .08),
        pec = Pectoral(t = .2, v = .85, l = .1, w = .04, drop = .1),
        spots = Spots(20, .02, 3, .1, .6),
        eye = Eye(t = .11, v = .26, r = .8, c = yellow),
        mouth = Mouth(t = .05, v = .84),
        gill = .19,
        c = Colours(b = listOf(brown, wood, tan), e = listOf(sand, peach), f = listOf(tan, brown), x = brown, o = ink),
    )

    /** Eyes on top of a thick head, two fins on the back, propped up on its front fins. */
    private fun goby() = Recipe(
        top = listOf(.0 to .01, .05 to .055, .12 to .095, .24 to .1, .45 to .085, .75 to .058, 1.0 to .045),
        bot = listOf(.0 to .045, .06 to .075, .2 to .085, .42 to .08, .75 to .052, 1.0 to .042),
        fins = listOf(
            Fin(a = .28, b = .43, h = listOf(.1, .13, .1, .03), sp = .75),
            Fin(a = .48, b = .84, h = listOf(.09, .09, .085, .09, .04)),
            Fin(d = true, a = .54, b = .84, h = listOf(.05, .06, .065, .03)),
            Fin(d = true, a = .24, b = .32, h = listOf(.08, .07, .01), sw = .8),
        ),
        tail = Tail(k = TailKind.round, len = .19, h = .1),
        pec = Pectoral(t = .25, v = .52, l = .14, w = .075),
        eye = Eye(t = .1, v = .12, r = 1.1, c = yellow),
        mouth = Mouth(t = .08, v = .62),
        gill = .22,
        c = Colours(b = listOf(brown, wood, tan), e = listOf(sand, peach), f = listOf(clay, brown), x = brown, o = ink),
    )

    /** A blunt face with a tuft over the eye, and a body that tapers under one long fin. */
    private fun blenny() = Recipe(
        top = listOf(.0 to .06, .03 to .1, .1 to .125, .22 to .12, .45 to .095, .75 to .06, 1.0 to .036),
        bot = listOf(.0 to .05, .04 to .08, .14 to .1, .3 to .105, .5 to .085, .78 to .052, 1.0 to .034),
        fins = listOf(
            Fin(a = .06, b = .1, h = listOf(.06, .08, .05), sw = .4, ray = 2),
            Fin(a = .18, b = .96, h = listOf(.07, .09, .08, .06, .09, .09, .08, .04), sw = .4, sp = .85),
            Fin(d = true, a = .42, b = .95, h = listOf(.05, .06, .06, .06, .03), sw = .4),
            Fin(d = true, a = .2, b = .25, h = listOf(.08, .06, .01), sw = .6),
        ),
        tail = Tail(k = TailKind.round, len = .15, h = .085),
        pec = Pectoral(t = .23, v = .62, l = .14, w = .075),
        pat = Pattern.bars,
        eye = Eye(t = .075, v = .22, r = 1.1, c = amber),
        mouth = Mouth(t = .08, v = .68),
        gill = .2,
        c = Colours(b = listOf(pine, green, tan), e = listOf(sand, peach), f = listOf(tan, pine), x = brown, o = ink),
    )

    /** Separate long rays above, and fans of them below. */
    private fun lionfish() = Recipe(
        top = listOf(.0 to .005, .07 to .06, .18 to .12, .34 to .14, .55 to .115, .8 to .06, 1.0 to .048),
        bot = listOf(.0 to .04, .08 to .085, .22 to .125, .42 to .13, .66 to .095, .85 to .055, 1.0 to .048),
        fins = listOf(
            Fin(a = .2, b = .62, h = listOf(.2, .27, .28, .25, .2, .13), sw = .3, sp = .2, ray = 5),
            Fin(a = .63, b = .84, h = listOf(.12, .15, .12, .04)),
            Fin(d = true, a = .64, b = .84, h = listOf(.12, .15, .11, .03)),
            Fin(d = true, a = .26, b = .52, h = listOf(.2, .22, .18, .1), sw = .4, sp = .3, ray = 5),
        ),
        tail = Tail(k = TailKind.round, len = .24, h = .14),
        pec = Pectoral(t = .28, v = .5, l = .34, w = .12, sl = .3),
        pat = Pattern.zebra,
        eye = Eye(t = .13, v = .3, r = 1.05, c = yellow),
        mouth = Mouth(t = .07, v = .66),
        c = Colours(b = listOf(wine, rust, copper), e = listOf(sand, white), f = listOf(rust, white), x = white, o = ink),
    )

    /** A big rough head and a saw of spines: it lies still and waits. */
    private fun scorpionfish() = Recipe(
        top = listOf(.0 to .015, .05 to .085, .1 to .15, .16 to .13, .24 to .165, .42 to .15, .7 to .08, .9 to .05, 1.0 to .048),
        bot = listOf(.0 to .07, .07 to .12, .2 to .145, .4 to .135, .68 to .08, .9 to .05, 1.0 to .048),
        fins = listOf(
            Fin(a = .22, b = .6, h = listOf(.08, .14, .14, .11, .08, .06), sw = .4, sp = .45, ray = 3),
            Fin(a = .62, b = .83, h = listOf(.1, .12, .1, .04)),
            Fin(d = true, a = .64, b = .8, h = listOf(.1, .1, .04)),
            Fin(d = true, a = .3, b = .42, h = listOf(.1, .09, .02), sw = .8),
        ),
        tail = Tail(k = TailKind.round, len = .2, h = .125),
        pec = Pectoral(t = .29, v = .5, l = .17, w = .12, sl = .3),
        spots = Spots(14, .025, 9, .1, .8),
        eye = Eye(t = .125, v = .17, r = 1.1, c = amber),
        mouth = Mouth(t = .12, v = .72, up = .5),
        gill = .25,
        c = Colours(b = listOf(wine, rust, copper), e = listOf(tan, peach), f = listOf(rust, wine), x = wine, o = ink),
    )

    /** A long face, the eye far back, one strong spine, and two fins that mirror each other. */
    private fun triggerfish() = Recipe(
        top = listOf(.0 to .02, .08 to .085, .24 to .205, .4 to .245, .58 to .215, .78 to .1, .9 to .052, 1.0 to .05),
        bot = listOf(.0 to .03, .1 to .1, .28 to .195, .46 to .245, .6 to .215, .78 to .1, .9 to .052, 1.0 to .05),
        fins = listOf(
            Fin(a = .31, b = .43, h = listOf(.15, .08, .02), sw = .5, sp = .7),
            Fin(a = .54, b = .84, h = listOf(.14, .13, .08, .04), sw = .8),
            Fin(d = true, a = .55, b = .84, h = listOf(.14, .13, .08, .04), sw = .8),
        ),
        tail = Tail(k = TailKind.trunc, len = .19, h = .145),
        pec = Pectoral(t = .34, v = .5, l = .09, w = .05),
        eye = Eye(t = .255, v = .22, r = .95, c = yellow),
        mouth = Mouth(t = .035, v = .5),
        gill = .33,
        c = Colours(b = listOf(dusk, slate, steel), e = listOf(mist, white), f = listOf(steel, slate), x = sea, o = night),
    )

    /** A box with a small tail stuck to it. */
    private fun boxfish() = Recipe(
        top = listOf(.0 to .03, .03 to .09, .09 to .18, .18 to .225, .4 to .23, .7 to .215, .82 to .17, .87 to .06, 1.0 to .045),
        bot = listOf(.0 to .06, .04 to .13, .1 to .185, .3 to .2, .7 to .2, .82 to .17, .87 to .06, 1.0 to .045),
        fins = listOf(
            Fin(a = .6, b = .7, h = listOf(.07, .1, .05), sw = .6),
            Fin(d = true, a = .6, b = .7, h = listOf(.07, .1, .05), sw = .6),
        ),
        tail = Tail(k = TailKind.round, len = .22, h = .1),
        pec = Pectoral(t = .32, v = .52, l = .11, w = .06),
        spots = Spots(16, .025, 5, .15, .85),
        eye = Eye(t = .17, v = .3, r = 1.2),
        mouth = Mouth(t = .035, v = .62),
        nogill = true,
        c = Colours(b = listOf(amber, yellow, yellow), e = listOf(yellow, amber), f = listOf(amber, orange), x = black, o = brown),
    )

    /** A ball with a beak and very small fins. */
    private fun puffer() = Recipe(
        top = listOf(.0 to .03, .04 to .085, .14 to .165, .32 to .21, .52 to .185, .74 to .1, .88 to .058, 1.0 to .05),
        bot = listOf(.0 to .03, .04 to .09, .14 to .21, .32 to .29, .5 to .275, .68 to .15, .82 to .065, 1.0 to .05),
        fins = listOf(
            Fin(a = .69, b = .79, h = listOf(.08, .11, .06), sw = .8),
            Fin(d = true, a = .73, b = .82, h = listOf(.07, .09, .05), sw = .8),
        ),
        tail = Tail(k = TailKind.round, len = .22, h = .11),
        pec = Pectoral(t = .32, v = .42, l = .13, w = .075),
        spots = Spots(14, .028, 2, .05, .5),
        eye = Eye(t = .15, v = .24, r = 1.3, c = yellow),
        mouth = Mouth(t = .035, v = .5),
        nogill = true,
        th = listOf(.14, .3, .46, .88),
        c = Colours(b = listOf(pine, green, leaf), e = listOf(white, sand), f = listOf(green, pine), x = deep, o = deep),
    )

    /** A disc with a pointed snout, a bristling back and a small straight tail. */
    private fun butterflyfish() = Recipe(
        top = listOf(.0 to .004, .07 to .02, .13 to .07, .24 to .2, .42 to .28, .62 to .265, .82 to .15, .92 to .06, 1.0 to .05),
        bot = listOf(.0 to .02, .07 to .032, .14 to .09, .26 to .2, .44 to .265, .64 to .25, .82 to .14, .92 to .055, 1.0 to .05),
        fins = listOf(
            Fin(a = .3, b = .93, h = listOf(.05, .1, .09, .09, .1, .1, .03), sw = .3, sp = .72),
            Fin(d = true, a = .6, b = .93, h = listOf(.06, .09, .1, .1, .03), sw = .3),
            Fin(d = true, a = .32, b = .4, h = listOf(.12, .09, .01), sw = .9),
        ),
        tail = Tail(k = TailKind.trunc, len = .17, h = .11),
        pec = Pectoral(t = .33, v = .56, l = .14, w = .05),
        pat = Pattern.lines,
        eye = Eye(t = .175, v = .38, r = 1.1),
        mouth = Mouth(t = .05, v = .6),
        gill = .28,
        c = Colours(b = listOf(amber, yellow, yellow), e = listOf(white, sand), f = listOf(yellow, amber), x = orange, o = brown),
    )

    /** Tall, with fins drawn out into long points behind it. */
    private fun angelfish() = Recipe(
        top = listOf(.0 to .01, .06 to .075, .16 to .19, .32 to .265, .52 to .265, .74 to .19, .9 to .075, 1.0 to .06),
        bot = listOf(.0 to .03, .07 to .1, .18 to .195, .34 to .26, .54 to .26, .75 to .185, .9 to .07, 1.0 to .06),
        fins = listOf(
            Fin(a = .3, b = .84, h = listOf(.02, .05, .07, .12, .3, .05), sw = 1.0),
            Fin(d = true, a = .48, b = .84, h = listOf(.03, .08, .13, .3, .05), sw = 1.0),
            Fin(d = true, a = .3, b = .36, h = listOf(.13, .09, .01), sw = .9),
        ),
        tail = Tail(k = TailKind.round, len = .22, h = .12),
        pec = Pectoral(t = .32, v = .55, l = .14, w = .055),
        pat = Pattern.bars,
        eye = Eye(t = .15, v = .4, r = 1.1, c = yellow),
        mouth = Mouth(t = .045, v = .62),
        gill = .27,
        c = Colours(b = listOf(navy, sea, aqua), e = listOf(yellow, amber), f = listOf(amber, orange), x = navy, o = night),
    )

    /** A round forehead over a beak, large scales, a tail with a straight edge. */
    private fun parrotfish() = Recipe(
        top = listOf(.0 to .04, .03 to .085, .1 to .14, .22 to .172, .42 to .175, .66 to .135, .86 to .078, 1.0 to .075),
        bot = listOf(.0 to .03, .04 to .065, .12 to .11, .28 to .155, .46 to .165, .68 to .13, .86 to .075, 1.0 to .072),
        fins = listOf(
            Fin(a = .24, b = .88, h = listOf(.04, .06, .065, .065, .065, .065, .03), sw = .4),
            Fin(d = true, a = .58, b = .87, h = listOf(.04, .06, .06, .03), sw = .4),
            Fin(d = true, a = .31, b = .39, h = listOf(.09, .06, .01), sw = .9),
        ),
        tail = Tail(k = TailKind.trunc, len = .2, h = .17),
        pec = Pectoral(t = .28, v = .5, l = .15, w = .06),
        pat = Pattern.net,
        marks = listOf(Mark(t = .0, v = .56, r = .034, c = white)),
        eye = Eye(t = .125, v = .3, r = .95, c = yellow),
        mouth = Mouth(t = .07, v = .56),
        c = Colours(b = listOf(green, aqua, aqua), e = listOf(leaf, yellow), f = listOf(pink, sea), x = sea, o = pine),
    )

    /** Heavy in front, with a big jaw that runs back below the eye, and a round tail. */
    private fun grouper() = Recipe(
        top = listOf(.0 to .01, .06 to .065, .16 to .125, .32 to .165, .52 to .155, .76 to .1, .9 to .07, 1.0 to .065),
        bot = listOf(.0 to .055, .06 to .1, .18 to .145, .36 to .165, .56 to .145, .78 to .09, .9 to .068, 1.0 to .065),
        fins = listOf(
            Fin(a = .26, b = .6, h = listOf(.05, .09, .09, .08, .07), sw = .4, sp = .65),
            Fin(a = .6, b = .86, h = listOf(.08, .11, .11, .05), sw = .5),
            Fin(d = true, a = .63, b = .84, h = listOf(.07, .11, .1, .04), sw = .5),
            Fin(d = true, a = .31, b = .4, h = listOf(.1, .08, .01), sw = .9),
        ),
        tail = Tail(k = TailKind.round, len = .2, h = .14),
        pec = Pectoral(t = .3, v = .6, l = .14, w = .07),
        eye = Eye(t = .135, v = .26, r = 1.0, c = yellow),
        mouth = Mouth(t = .15, v = .66, up = .25),
        gill = .27,
        c = Colours(b = listOf(ink, brown, wood), e = listOf(tan, sand), f = listOf(brown, ink), x = sand, o = ink),
    )

    /** A long grey bolt with a jutting jaw and two small fins far apart. */
    private fun barracuda() = Recipe(
        top = listOf(.0 to .0, .08 to .022, .18 to .048, .34 to .066, .6 to .064, .84 to .036, 1.0 to .028),
        bot = listOf(.0 to .022, .08 to .042, .2 to .058, .36 to .07, .6 to .064, .84 to .036, 1.0 to .028),
        fins = listOf(
            Fin(a = .4, b = .5, h = listOf(.09, .08, .04, .01), sp = .7),
            Fin(a = .68, b = .79, h = listOf(.09, .055, .02), sw = .7),
            Fin(d = true, a = .68, b = .79, h = listOf(.09, .055, .02), sw = .7),
            Fin(d = true, a = .38, b = .44, h = listOf(.055, .04, .01), sw = .9),
        ),
        tail = Tail(k = TailKind.fork, len = .17, h = .15, n = .3),
        pec = Pectoral(t = .28, v = .58, l = .09, w = .03),
        eye = Eye(t = .15, v = .3, r = 1.0, c = yellow),
        mouth = Mouth(t = .125, v = .58, up = .1),
        gill = .26,
        c = Colours(b = listOf(slate, steel, mist), e = listOf(white, mist), f = listOf(dusk, slate), x = slate, o = night),
    )

    /** The spear, the high fin, the crescent tail. */
    private fun billfish() = Recipe(
        top = listOf(.0 to .003, .2 to .009, .26 to .03, .34 to .08, .44 to .1, .62 to .08, .86 to .026, 1.0 to .016),
        bot = listOf(.0 to .006, .2 to .012, .26 to .032, .36 to .072, .5 to .085, .66 to .068, .86 to .024, 1.0 to .016),
        fins = listOf(
            Fin(a = .33, b = .78, h = listOf(.13, .17, .1, .06, .045, .035, .02), sw = .6),
            Fin(a = .85, b = .91, h = listOf(.035, .025, .01), sw = .9),
            Fin(d = true, a = .67, b = .8, h = listOf(.1, .05, .02, .01), sw = .8),
            Fin(d = true, a = .85, b = .91, h = listOf(.035, .025, .01), sw = .9),
        ),
        threads = listOf(Thread(t = .42, v = .98, l = .14, dx = .8, dy = .6, c = night)),
        tail = Tail(k = TailKind.lunate, len = .15, h = .2),
        pec = Pectoral(t = .385, v = .7, l = .15, w = .03),
        eye = Eye(t = .295, v = .4, r = .41, c = yellow),
        mouth = Mouth(t = .3, v = .66, up = -.4),
        gill = .36,
        th = listOf(.24, .46, .6, .9),
        c = Colours(b = listOf(night, navy, sea), e = listOf(white, mist), f = listOf(navy, night), x = sea, o = night),
    )

    /** Wings spread, and the lower half of the tail longer. */
    private fun flyingfish() = Recipe(
        top = listOf(.0 to .015, .07 to .05, .2 to .072, .45 to .075, .72 to .055, .9 to .032, 1.0 to .028),
        bot = listOf(.0 to .025, .08 to .058, .22 to .082, .45 to .085, .72 to .06, .9 to .032, 1.0 to .028),
        fins = listOf(
            Fin(a = .23, b = .42, h = listOf(.22, .3, .27, .2, .1), sw = 1.35, ray = 3),
            Fin(a = .73, b = .87, h = listOf(.08, .05, .03), sw = .7),
            Fin(d = true, a = .54, b = .64, h = listOf(.13, .12, .05), sw = 1.3),
            Fin(d = true, a = .97, b = 1.06, h = listOf(.13, .17, .11), sw = 1.0),
        ),
        tail = Tail(k = TailKind.fork, len = .24, h = .13, n = .3),
        eye = Eye(t = .11, v = .38, r = 1.2),
        mouth = Mouth(t = .035, v = .5),
        gill = .22,
        c = Colours(b = listOf(navy, sea, aqua), e = listOf(white, mist), f = listOf(sea, navy), x = navy, o = night),
    )

    /** The fin everybody knows, a mouth under the snout, and the tail's upper lobe longer. */
    private fun shark() = Recipe(
        top = listOf(.0 to .012, .08 to .045, .2 to .08, .38 to .105, .6 to .078, .84 to .034, 1.0 to .026),
        bot = listOf(.0 to .012, .07 to .035, .2 to .072, .4 to .088, .62 to .066, .84 to .03, 1.0 to .022),
        fins = listOf(
            Fin(a = .37, b = .52, h = listOf(.1, .17, .09, .04, .01), sw = .75),
            Fin(a = .77, b = .83, h = listOf(.05, .035, .01), sw = .9),
            Fin(a = .97, b = 1.12, h = listOf(.12, .21, .18), sw = 1.0),
            Fin(d = true, a = .75, b = .81, h = listOf(.045, .03, .01), sw = .9),
            Fin(d = true, a = .58, b = .65, h = listOf(.055, .04, .01), sw = .9),
        ),
        tail = Tail(k = TailKind.fork, len = .27, h = .115, n = .3),
        pec = Pectoral(t = .29, v = .8, l = .19, w = .05, sl = .6, drop = .2),
        eye = Eye(t = .095, v = .4, r = .75),
        mouth = Mouth(t = .12, v = .84),
        gill = .26,
        th = listOf(.2, .42, .6, .9),
        c = Colours(b = listOf(dusk, slate, steel), e = listOf(white, mist), f = listOf(slate, dusk), x = dusk, o = night),
    )

    /** A shark whose head ends in a crossbar, with an eye at its end. */
    private fun hammerhead() = Recipe(
        top = listOf(.0 to .1, .02 to .115, .065 to .115, .095 to .055, .16 to .058, .26 to .085, .4 to .1, .62 to .075, .85 to .032, 1.0 to .026),
        bot = listOf(.0 to .085, .02 to .1, .065 to .1, .095 to .045, .16 to .05, .28 to .075, .42 to .082, .62 to .062, .85 to .03, 1.0 to .022),
        fins = listOf(
            Fin(a = .34, b = .48, h = listOf(.14, .22, .12, .05, .01), sw = .65),
            Fin(a = .77, b = .83, h = listOf(.055, .035, .01), sw = .9),
            Fin(a = .97, b = 1.12, h = listOf(.12, .22, .19), sw = 1.0),
            Fin(d = true, a = .74, b = .81, h = listOf(.055, .035, .01), sw = .9),
            Fin(d = true, a = .57, b = .64, h = listOf(.055, .04, .01), sw = .9),
        ),
        tail = Tail(k = TailKind.fork, len = .27, h = .115, n = .3),
        pec = Pectoral(t = .27, v = .8, l = .16, w = .05, sl = .6, drop = .19),
        eye = Eye(t = .05, v = .1, r = .4, c = yellow),
        mouth = Mouth(t = .13, v = .82),
        gill = .24,
        th = listOf(.2, .42, .6, .9),
        c = Colours(b = listOf(dusk, slate, steel), e = listOf(white, mist), f = listOf(slate, dusk), x = dusk, o = night),
    )

    /** Mostly eye, with lights along the belly. */
    private fun lanternfish() = Recipe(
        top = listOf(.0 to .045, .04 to .085, .12 to .118, .26 to .125, .48 to .1, .75 to .055, .92 to .036, 1.0 to .036),
        bot = listOf(.0 to .045, .05 to .09, .16 to .112, .34 to .112, .55 to .09, .78 to .05, .92 to .034, 1.0 to .036),
        fins = listOf(
            Fin(a = .4, b = .57, h = listOf(.12, .1, .06, .02)),
            Fin(a = .76, b = .8, h = listOf(.04, .04, .02), sw = 1.0),
            Fin(d = true, a = .53, b = .74, h = listOf(.1, .08, .04, .01)),
            Fin(d = true, a = .37, b = .43, h = listOf(.07, .05, .01), sw = .9),
        ),
        tail = Tail(k = TailKind.fork, len = .21, h = .145, n = .35),
        pec = Pectoral(t = .28, v = .6, l = .13, w = .03),
        spots = Spots(11, .014, 9, .66, .92),
        eye = Eye(t = .115, v = .36, r = 1.9, c = aqua),
        mouth = Mouth(t = .17, v = .68),
        gill = .25,
        c = Colours(b = listOf(night, navy, slate), e = listOf(steel, mist), f = listOf(slate, navy), x = aqua, o = night),
    )

    /** The blade of an axe: a deep thin chest on a narrow tail, eyes turned up. */
    private fun hatchetfish() = Recipe(
        top = listOf(.0 to .06, .05 to .125, .16 to .17, .34 to .175, .52 to .14, .64 to .08, .8 to .055, 1.0 to .045),
        bot = listOf(.0 to .06, .05 to .15, .16 to .27, .32 to .33, .48 to .28, .6 to .11, .74 to .05, 1.0 to .04),
        fins = listOf(
            Fin(a = .38, b = .54, h = listOf(.13, .1, .06, .02)),
            Fin(d = true, a = .63, b = .84, h = listOf(.06, .08, .06, .02)),
        ),
        tail = Tail(k = TailKind.fork, len = .23, h = .15, n = .4),
        pec = Pectoral(t = .3, v = .56, l = .16, w = .035, sl = .15),
        spots = Spots(9, .02, 3, .78, .95),
        eye = Eye(t = .13, v = .2, r = 1.7, c = aqua),
        mouth = Mouth(t = .09, v = .46, up = .9),
        gill = .25,
        c = Colours(b = listOf(dusk, steel, mist), e = listOf(white, mist), f = listOf(steel, slate), x = aqua, o = night),
    )

    /** Black and thin, all jaws in front, fangs, and a lure on a string under the chin. */
    private fun dragonfish() = Recipe(
        top = listOf(.0 to .02, .04 to .05, .1 to .07, .18 to .06, .4 to .052, .7 to .042, 1.0 to .02),
        bot = listOf(.0 to .055, .05 to .08, .12 to .085, .2 to .06, .4 to .05, .7 to .04, 1.0 to .02),
        wave = Wave(.02, 1.0, 1.0),
        fins = listOf(
            Fin(a = .74, b = .96, h = listOf(.06, .1, .08, .04), sw = .6),
            Fin(d = true, a = .72, b = .96, h = listOf(.06, .1, .08, .04), sw = .6),
            Fin(d = true, a = .5, b = .55, h = listOf(.09, .06, .01), sw = 1.1),
        ),
        threads = listOf(
            Thread(t = .07, v = 1.0, l = .16, dx = .45, dy = .8, c = steel),
            Thread(t = .142, v = 1.02, l = .035, dx = .4, dy = .1, c = aqua),
            Thread(t = .012, v = .45, l = .06, dx = .1, dy = 1.0, c = white),
            Thread(t = .06, v = .5, l = .05, dx = .1, dy = 1.0, c = white),
            Thread(t = .1, v = .52, l = .035, dx = .1, dy = 1.0, c = white),
        ),
        tail = Tail(k = TailKind.fork, len = .14, h = .09, n = .4),
        spots = Spots(9, .008, 4, .74, .92),
        eye = Eye(t = .1, v = .22, r = .95, c = aqua),
        mouth = Mouth(t = .15, v = .52),
        gill = .2,
        c = Colours(b = listOf(black, night, dusk), e = listOf(night, dusk), f = listOf(dusk, night), x = aqua, o = slate, h = slate, m = wine),
    )

    /** A mouth with a whip behind it. */
    private fun gulper() = Recipe(
        top = listOf(.0 to .04, .04 to .07, .14 to .085, .26 to .08, .36 to .045, .5 to .03, .75 to .016, 1.0 to .005),
        bot = listOf(.0 to .06, .05 to .15, .14 to .2, .24 to .17, .34 to .06, .5 to .03, .75 to .016, 1.0 to .005),
        wave = Wave(.07, 1.0, 3.4),
        fins = listOf(
            Fin(a = .34, b = .95, h = listOf(.02, .035, .03, .02, .01), ray = 2),
            Fin(d = true, a = .42, b = .95, h = listOf(.02, .03, .025, .02, .01), ray = 2),
        ),
        tail = Tail(k = TailKind.round, len = .08, h = .014),
        marks = listOf(Mark(t = .1, v = .4, r = .03, w = 3.6, c = wine)),
        eye = Eye(t = .04, v = .14, r = .7),
        mouth = Mouth(t = .3, v = .4),
        nogill = true,
        c = Colours(b = listOf(black, night, dusk), e = listOf(dusk, night), f = listOf(night, dusk), x = pink, o = black, h = steel, m = pink),
    )

    /** A heavy head with a big eye, one tall fin, and a body that runs out to a point. */
    private fun grenadier() = Recipe(
        top = listOf(.0 to .01, .05 to .07, .13 to .12, .24 to .14, .4 to .1, .65 to .05, .85 to .024, 1.0 to .008),
        bot = listOf(.0 to .03, .06 to .08, .16 to .115, .28 to .12, .44 to .08, .68 to .04, .85 to .02, 1.0 to .008),
        fins = listOf(
            Fin(a = .22, b = .31, h = listOf(.17, .14, .06, .01), sw = .5, sp = .85),
            Fin(a = .42, b = 1.0, h = listOf(.02, .03, .03, .025, .015), sw = .4, ray = 2),
            Fin(d = true, a = .34, b = 1.0, h = listOf(.05, .07, .065, .05, .03, .015), sw = .4, ray = 2),
            Fin(d = true, a = .24, b = .29, h = listOf(.1, .07, .01), sw = .9),
        ),
        threads = listOf(Thread(t = .07, v = 1.0, l = .05, dx = .3, dy = .9, c = brown)),
        tail = Tail(k = TailKind.round, len = .08, h = .012),
        pec = Pectoral(t = .25, v = .5, l = .13, w = .035),
        eye = Eye(t = .115, v = .36, r = 1.6, c = sea),
        mouth = Mouth(t = .09, v = .76),
        gill = .22,
        c = Colours(b = listOf(dusk, slate, steel), e = listOf(steel, slate), f = listOf(slate, dusk), x = dusk, o = night),
    )
}
