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
import com.example.reel_reps.core.sprite.Tone.leaf
import com.example.reel_reps.core.sprite.Tone.mist
import com.example.reel_reps.core.sprite.Tone.navy
import com.example.reel_reps.core.sprite.Tone.night
import com.example.reel_reps.core.sprite.Tone.orange
import com.example.reel_reps.core.sprite.Tone.peach
import com.example.reel_reps.core.sprite.Tone.pine
import com.example.reel_reps.core.sprite.Tone.pink
import com.example.reel_reps.core.sprite.Tone.plum
import com.example.reel_reps.core.sprite.Tone.red
import com.example.reel_reps.core.sprite.Tone.rust
import com.example.reel_reps.core.sprite.Tone.sand
import com.example.reel_reps.core.sprite.Tone.sea
import com.example.reel_reps.core.sprite.Tone.slate
import com.example.reel_reps.core.sprite.Tone.steel
import com.example.reel_reps.core.sprite.Tone.tan
import com.example.reel_reps.core.sprite.Tone.violet
import com.example.reel_reps.core.sprite.Tone.white
import com.example.reel_reps.core.sprite.Tone.wine
import com.example.reel_reps.core.sprite.Tone.wood
import com.example.reel_reps.core.sprite.Tone.yellow

/** The recipes of UI spec 5.3, number by number. */
object MockupForms {
    val recipes: Map<SpriteForm, Recipe> = mapOf(
        SpriteForm.seabass to seabass(),
        SpriteForm.seabream to seabream(),
        SpriteForm.mackerel to mackerel(),
        SpriteForm.garfish to garfish(),
        SpriteForm.redmullet to redmullet(),
        SpriteForm.mullet to mullet(),
        SpriteForm.flounder to flounder(),
        SpriteForm.horsemackerel to horsemackerel(),
        SpriteForm.blackbream to blackbream(),
        SpriteForm.johndory to johndory(),
        SpriteForm.conger to conger(),
        SpriteForm.dentex to dentex(),
        SpriteForm.tuna to tuna(),
        SpriteForm.oarfish to oarfish(),
        SpriteForm.gurnard to gurnard(),
        SpriteForm.ballan to ballan(),
        SpriteForm.cuckoo to cuckoo(),
        SpriteForm.comber to comber(),
        SpriteForm.ray to ray(),
    )

    // One function each: a single one with all of them would come near the JVM's size limit for a method.

    private fun seabass() = Recipe(
        top = listOf(.0 to .012, .08 to .05, .2 to .095, .38 to .122, .6 to .1, .85 to .045, 1.0 to .04),
        bot = listOf(.0 to .02, .08 to .05, .22 to .095, .42 to .115, .62 to .1, .85 to .045, 1.0 to .04),
        fins = listOf(
            Fin(a = .33, b = .55, h = listOf(.03, .12, .11, .07, .01), sp = .72),
            Fin(a = .59, b = .8, h = listOf(.1, .08, .04, .02)),
            Fin(d = true, a = .63, b = .8, h = listOf(.1, .07, .02)),
            Fin(d = true, a = .33, b = .42, h = listOf(.09, .08, .01), sw = .9),
        ),
        tail = Tail(k = TailKind.fork, len = .2, h = .155, n = .45),
        pec = Pectoral(t = .29, v = .56, l = .13, w = .045),
        pat = Pattern.lateral,
        marks = listOf(Mark(t = .235, v = .3, r = .018, c = dusk)),
        c = Colours(b = listOf(slate, steel, mist), e = listOf(white, mist), f = listOf(steel, slate), x = steel, o = dusk),
    )

    private fun seabream() = Recipe(
        top = listOf(.0 to .0, .05 to .085, .13 to .185, .28 to .25, .48 to .235, .72 to .135, .9 to .048, 1.0 to .042),
        bot = listOf(.0 to .05, .1 to .1, .25 to .15, .45 to .165, .7 to .115, .9 to .045, 1.0 to .042),
        fins = listOf(
            Fin(a = .26, b = .84, h = listOf(.03, .11, .1, .08, .07, .06, .01), sp = .7),
            Fin(d = true, a = .6, b = .83, h = listOf(.08, .06, .05, .01)),
            Fin(d = true, a = .3, b = .4, h = listOf(.12, .08, .01), sw = .9),
        ),
        tail = Tail(k = TailKind.fork, len = .24, h = .2, n = .4),
        pec = Pectoral(t = .29, v = .6, l = .2, w = .05, c = listOf(pink, rust)),
        marks = listOf(
            Mark(t = .075, v = .3, r = .035, w = .8, c = amber),
            Mark(t = .265, v = .28, r = .034, c = night),
            Mark(t = .24, v = .62, r = .024, c = pink),
        ),
        eye = Eye(t = .13, v = .4, r = 1.15, c = yellow),
        gill = .24,
        c = Colours(b = listOf(slate, steel, mist), e = listOf(white, mist), f = listOf(steel, slate), x = amber, o = dusk),
    )

    private fun mackerel() = Recipe(
        top = listOf(.0 to .005, .1 to .05, .3 to .095, .5 to .095, .75 to .05, .92 to .018, 1.0 to .016),
        bot = listOf(.0 to .01, .1 to .05, .3 to .09, .5 to .09, .75 to .05, .92 to .018, 1.0 to .016),
        fins = listOf(
            Fin(a = .3, b = .44, h = listOf(.1, .09, .04, .01), sp = .8),
            Fin(a = .6, b = .7, h = listOf(.06, .04, .01)),
            Fin(d = true, a = .61, b = .71, h = listOf(.06, .04, .01)),
            Fin(d = true, a = .31, b = .37, h = listOf(.06, .03, .0), sw = .9),
        ),
        finlets = listOf(Finlets(n = 5, a = .75, b = .94, c = pine)),
        tail = Tail(k = TailKind.fork, len = .17, h = .15, n = .3),
        pec = Pectoral(t = .24, v = .42, l = .09, w = .04),
        pat = Pattern.waves,
        th = listOf(.12, .3, .5, .88),
        c = Colours(
            b = listOf(green, leaf, aqua), e = listOf(white, mist), f = listOf(green, pine),
            x = deep, o = deep, h = aqua,
        ),
        shiny = Colours(
            b = listOf(violet, pink, yellow), e = listOf(white, peach), f = listOf(amber, orange),
            x = plum, o = plum, h = white,
        ),
    )

    private fun garfish() = Recipe(
        top = listOf(.0 to .004, .2 to .007, .25 to .024, .32 to .036, .6 to .038, .86 to .026, 1.0 to .014),
        bot = listOf(.0 to .008, .2 to .012, .25 to .026, .32 to .034, .6 to .036, .86 to .026, 1.0 to .014),
        fins = listOf(
            Fin(a = .76, b = .94, h = listOf(.07, .04, .02, .02)),
            Fin(d = true, a = .73, b = .94, h = listOf(.075, .045, .02, .02)),
            Fin(d = true, a = .58, b = .62, h = listOf(.035, .02, .0)),
        ),
        tail = Tail(k = TailKind.fork, len = .1, h = .075, n = .4),
        pec = Pectoral(t = .33, v = .45, l = .06, w = .02),
        eye = Eye(t = .255, v = .42, r = .62, c = yellow),
        mouth = Mouth(t = .22, v = .55),
        gill = .31,
        th = listOf(.22, .5, .6, .95),
        c = Colours(
            b = listOf(pine, leaf, aqua), e = listOf(white, mist), f = listOf(green, pine),
            x = aqua, o = pine, m = pine, h = leaf,
        ),
    )

    private fun redmullet() = Recipe(
        top = listOf(.0 to .0, .05 to .07, .13 to .13, .25 to .145, .5 to .12, .8 to .055, 1.0 to .04),
        bot = listOf(.0 to .05, .08 to .075, .25 to .095, .5 to .095, .8 to .055, 1.0 to .04),
        fins = listOf(
            Fin(a = .27, b = .44, h = listOf(.13, .14, .08, .01), sp = .75, c = listOf(yellow, copper)),
            Fin(a = .58, b = .76, h = listOf(.1, .08, .03, .02), c = listOf(yellow, copper)),
            Fin(d = true, a = .6, b = .75, h = listOf(.08, .05, .02)),
            Fin(d = true, a = .27, b = .36, h = listOf(.09, .07, .01), sw = .9),
        ),
        threads = listOf(
            Thread(t = .07, v = .98, l = .13, dx = .75, dy = .6, c = rust),
            Thread(t = .1, v = .98, l = .1, dx = .55, dy = .8, c = rust),
        ),
        tail = Tail(k = TailKind.fork, len = .21, h = .15, n = .4),
        pec = Pectoral(t = .27, v = .58, l = .12, w = .045, c = listOf(peach, rust)),
        pat = Pattern.band,
        eye = Eye(t = .13, v = .28, r = 1.1),
        mouth = Mouth(t = .06, v = .82),
        gill = .23,
        c = Colours(
            b = listOf(rust, red, pink), e = listOf(peach, white), f = listOf(pink, rust),
            x = yellow, o = wine, h = peach,
        ),
    )

    private fun mullet() = Recipe(
        top = listOf(.0 to .045, .05 to .07, .2 to .09, .42 to .105, .65 to .09, .88 to .05, 1.0 to .045),
        bot = listOf(.0 to .03, .07 to .065, .22 to .1, .45 to .115, .68 to .09, .88 to .05, 1.0 to .045),
        fins = listOf(
            Fin(a = .4, b = .5, h = listOf(.1, .09, .02), sp = .7),
            Fin(a = .66, b = .78, h = listOf(.1, .07, .03)),
            Fin(d = true, a = .65, b = .78, h = listOf(.09, .06, .02)),
            Fin(d = true, a = .36, b = .44, h = listOf(.07, .05, .01), sw = .9),
        ),
        tail = Tail(k = TailKind.fork, len = .2, h = .16, n = .55),
        pec = Pectoral(t = .25, v = .34, l = .12, w = .04),
        pat = Pattern.lines,
        eye = Eye(t = .1, v = .42, c = sand),
        mouth = Mouth(t = .05, v = .55),
        c = Colours(
            b = listOf(dusk, steel, mist), e = listOf(white, sand), f = listOf(clay, brown),
            x = slate, o = night, m = pink,
        ),
    )

    private fun flounder() = Recipe(
        top = listOf(.0 to .02, .08 to .1, .25 to .2, .48 to .235, .7 to .18, .88 to .075, 1.0 to .05),
        bot = listOf(.0 to .02, .08 to .085, .25 to .195, .48 to .235, .7 to .18, .88 to .075, 1.0 to .05),
        fins = listOf(
            Fin(a = .1, b = .93, h = listOf(.02, .05, .08, .1, .09, .05, .01), sw = .4, ray = 2),
            Fin(d = true, a = .18, b = .93, h = listOf(.02, .07, .1, .09, .05, .01), sw = .4, ray = 2),
        ),
        tail = Tail(k = TailKind.round, len = .2, h = .12),
        pec = Pectoral(t = .3, v = .5, l = .12, w = .05),
        spots = Spots(13, .026, 5),
        eyes = listOf(
            Eye(t = .12, v = .26, r = .9, c = yellow),
            Eye(t = .16, v = .52, r = .9, c = yellow),
        ),
        mouth = Mouth(t = .05, v = .62),
        th = listOf(.1, .55, .92, .99),
        c = Colours(
            b = listOf(brown, wood, clay), e = listOf(wood, brown), f = listOf(tan, wood),
            x = orange, o = brown, h = tan,
        ),
    )

    private fun horsemackerel() = Recipe(
        top = listOf(.0 to .01, .08 to .065, .22 to .105, .4 to .115, .65 to .075, .9 to .022, 1.0 to .02),
        bot = listOf(.0 to .03, .1 to .075, .26 to .11, .42 to .11, .65 to .075, .9 to .022, 1.0 to .02),
        fins = listOf(
            Fin(a = .32, b = .46, h = listOf(.09, .1, .04, .01), sp = .7),
            Fin(a = .5, b = .9, h = listOf(.1, .06, .04, .03, .02)),
            Fin(d = true, a = .55, b = .9, h = listOf(.09, .05, .035, .02)),
            Fin(d = true, a = .32, b = .4, h = listOf(.06, .05, .01), sw = .9),
        ),
        tail = Tail(k = TailKind.fork, len = .2, h = .17, n = .28, c = listOf(yellow, copper)),
        pec = Pectoral(t = .28, v = .5, l = .19, w = .035),
        pat = Pattern.lateral,
        marks = listOf(Mark(t = .25, v = .32, r = .022, c = black)),
        eye = Eye(t = .12, v = .42, r = 1.3, c = yellow),
        c = Colours(
            b = listOf(navy, sea, mist), e = listOf(white, mist), f = listOf(steel, slate),
            x = navy, o = night, h = aqua,
        ),
    )

    private fun blackbream() = Recipe(
        top = listOf(.0 to .01, .05 to .075, .14 to .16, .3 to .22, .5 to .21, .74 to .13, .9 to .05, 1.0 to .045),
        bot = listOf(.0 to .04, .1 to .1, .25 to .165, .45 to .185, .7 to .125, .9 to .05, 1.0 to .045),
        fins = listOf(
            Fin(a = .24, b = .86, h = listOf(.03, .12, .11, .1, .09, .09, .02), sp = .68, edge = sea),
            Fin(d = true, a = .58, b = .85, h = listOf(.08, .08, .07, .02), edge = sea),
            Fin(d = true, a = .3, b = .4, h = listOf(.13, .09, .01), sw = .9),
        ),
        tail = Tail(k = TailKind.fork, len = .23, h = .2, n = .45, edge = black),
        pec = Pectoral(t = .29, v = .58, l = .18, w = .05),
        pat = Pattern.bars,
        marks = listOf(Mark(t = .05, v = .3, r = .03, c = sea)),
        eye = Eye(t = .13, v = .4, r = 1.1, c = mist),
        c = Colours(
            b = listOf(dusk, slate, steel), e = listOf(mist, steel), f = listOf(slate, dusk),
            x = dusk, o = night, h = mist,
        ),
    )

    private fun johndory() = Recipe(
        top = listOf(.0 to -.02, .06 to .06, .16 to .16, .32 to .245, .52 to .26, .74 to .19, .92 to .06, 1.0 to .04),
        bot = listOf(.0 to .08, .08 to .17, .22 to .24, .42 to .28, .66 to .25, .88 to .09, 1.0 to .045),
        fins = listOf(
            Fin(a = .24, b = .55, h = listOf(.1, .27, .31, .27, .2, .1), sp = .34, sw = .75, ray = 3, c = listOf(wood, brown)),
            Fin(a = .57, b = .93, h = listOf(.05, .09, .08, .02)),
            Fin(d = true, a = .56, b = .93, h = listOf(.05, .09, .08, .02)),
            Fin(d = true, a = .28, b = .42, h = listOf(.17, .12, .02), sp = .5, sw = .8, c = listOf(wood, brown)),
        ),
        tail = Tail(k = TailKind.round, len = .22, h = .12),
        pec = Pectoral(t = .36, v = .62, l = .1, w = .05),
        pat = Pattern.none,
        spots = Spots(0, .0, 0),
        marks = listOf(Mark(t = .54, v = .47, r = .062, c = black, ring = white)),
        eye = Eye(t = .18, v = .22, r = 1.25, c = yellow),
        mouth = Mouth(t = .13, v = .8, up = 1.1),
        gill = .29,
        th = listOf(.12, .38, .72, .92),
        c = Colours(
            b = listOf(wood, tan, amber), e = listOf(yellow, sand), f = listOf(sand, clay),
            x = wood, o = brown, h = yellow, g = wood,
        ),
    )

    private fun conger() = Recipe(
        top = listOf(.0 to .02, .05 to .036, .12 to .046, .4 to .05, .75 to .034, 1.0 to .008),
        bot = listOf(.0 to .024, .06 to .04, .14 to .048, .4 to .05, .75 to .034, 1.0 to .008),
        wave = Wave(.085, 1.25, 2.4),
        fins = listOf(
            Fin(a = .16, b = 1.0, h = listOf(.02, .035, .035, .03, .02), ray = 2),
            Fin(d = true, a = .42, b = 1.0, h = listOf(.02, .03, .03, .02), ray = 2),
        ),
        tail = Tail(k = TailKind.round, len = .05, h = .02),
        pec = Pectoral(t = .15, v = .5, l = .05, w = .03),
        eye = Eye(t = .055, v = .4, r = .72),
        mouth = Mouth(t = .06, v = .66),
        gill = .13,
        c = Colours(
            b = listOf(night, dusk, slate), e = listOf(mist, steel), f = listOf(slate, night),
            x = night, o = black, h = steel,
        ),
    )

    private fun dentex() = Recipe(
        top = listOf(.0 to .02, .05 to .1, .14 to .18, .3 to .22, .5 to .19, .74 to .1, .9 to .045, 1.0 to .04),
        bot = listOf(.0 to .05, .1 to .11, .25 to .145, .45 to .15, .7 to .1, .9 to .045, 1.0 to .04),
        fins = listOf(
            Fin(a = .25, b = .84, h = listOf(.05, .15, .11, .09, .07, .06, .01), sp = .68),
            Fin(d = true, a = .62, b = .82, h = listOf(.08, .06, .05, .01)),
            Fin(d = true, a = .3, b = .4, h = listOf(.12, .08, .01), sw = .9),
        ),
        tail = Tail(k = TailKind.fork, len = .24, h = .21, n = .35),
        pec = Pectoral(t = .28, v = .58, l = .2, w = .045),
        spots = Spots(14, .011, 4, .42, .66),
        eye = Eye(t = .14, v = .34, r = 1.05, c = yellow),
        c = Colours(b = listOf(violet, pink, mist), e = listOf(white, peach), f = listOf(pink, violet), x = navy, o = plum),
    )

    private fun tuna() = Recipe(
        top = listOf(.0 to .01, .08 to .07, .22 to .125, .42 to .145, .65 to .095, .88 to .022, 1.0 to .014),
        bot = listOf(.0 to .02, .08 to .075, .24 to .13, .44 to .145, .65 to .095, .88 to .022, 1.0 to .014),
        fins = listOf(
            Fin(a = .32, b = .48, h = listOf(.12, .09, .05, .02), sp = .8),
            Fin(a = .52, b = .6, h = listOf(.19, .06, .01), sw = .8, c = listOf(yellow, amber)),
            Fin(d = true, a = .55, b = .63, h = listOf(.19, .06, .01), sw = .8, c = listOf(yellow, amber)),
            Fin(d = true, a = .34, b = .4, h = listOf(.07, .04, .0), sw = .9),
        ),
        finlets = listOf(Finlets(n = 6, a = .68, b = .95, c = yellow)),
        tail = Tail(k = TailKind.lunate, len = .16, h = .24),
        pec = Pectoral(t = .28, v = .5, l = .14, w = .035, c = listOf(navy, night)),
        eye = Eye(t = .095, v = .42, r = .85),
        th = listOf(.24, .42, .52, .88),
        c = Colours(b = listOf(night, navy, sea), e = listOf(white, mist), f = listOf(navy, night), x = navy, o = night, h = sea),
    )

    private fun oarfish() = Recipe(
        top = listOf(.0 to .02, .04 to .045, .1 to .05, .5 to .044, .85 to .024, 1.0 to .01),
        bot = listOf(.0 to .03, .05 to .045, .12 to .045, .5 to .04, .85 to .022, 1.0 to .01),
        wave = Wave(.06, 1.5, .6),
        fins = listOf(
            Fin(a = .035, b = .11, h = listOf(.2, .24, .17), sp = .25, sw = .45, ray = 2, c = listOf(red, wine)),
            Fin(a = .11, b = .97, h = listOf(.05, .045, .045, .04, .02), ray = 2, c = listOf(pink, red)),
        ),
        threads = listOf(Thread(t = .13, v = 1.0, l = .22, dx = .72, dy = .62, c = red)),
        tail = Tail(k = TailKind.round, len = .05, h = .02, c = listOf(red, wine)),
        spots = Spots(18, .01, 3),
        eye = Eye(t = .045, v = .42, r = .8),
        mouth = Mouth(t = .03, v = .7),
        gill = .1,
        c = Colours(b = listOf(steel, mist, white), e = listOf(mist, steel), f = listOf(red, wine), x = slate, o = dusk),
    )

    private fun gurnard() = Recipe(
        top = listOf(.0 to .012, .06 to .04, .16 to .1, .28 to .115, .5 to .09, .8 to .045, 1.0 to .03),
        bot = listOf(.0 to .03, .08 to .06, .22 to .095, .4 to .09, .7 to .055, 1.0 to .03),
        fins = listOf(
            Fin(a = .28, b = .42, h = listOf(.12, .13, .06, .01), sp = .6),
            Fin(a = .47, b = .88, h = listOf(.07, .07, .06, .04)),
            Fin(d = true, a = .5, b = .88, h = listOf(.06, .06, .05, .03)),
        ),
        threads = listOf(
            Thread(t = .2, v = 1.0, l = .12, dx = -.15, dy = 1.0, c = rust),
            Thread(t = .235, v = 1.0, l = .12, dx = .1, dy = 1.0, c = rust),
            Thread(t = .27, v = 1.0, l = .11, dx = .35, dy = 1.0, c = rust),
        ),
        tail = Tail(k = TailKind.trunc, len = .17, h = .12),
        pec = Pectoral(t = .27, v = .55, l = .29, w = .15, sl = .28, drop = .34, c = listOf(navy, night), edge = aqua, dots = sea),
        eye = Eye(t = .13, v = .2, r = 1.1, c = yellow),
        mouth = Mouth(t = .07, v = .75),
        gill = .23,
        c = Colours(
            b = listOf(rust, orange, pink), e = listOf(peach, sand), f = listOf(copper, rust),
            x = rust, o = wine, h = amber,
        ),
    )

    private fun ballan() = Recipe(
        top = listOf(.0 to .015, .07 to .07, .2 to .135, .4 to .16, .65 to .145, .88 to .08, 1.0 to .07),
        bot = listOf(.0 to .03, .08 to .075, .22 to .13, .42 to .155, .66 to .135, .88 to .08, 1.0 to .07),
        fins = listOf(
            Fin(a = .22, b = .88, h = listOf(.03, .08, .08, .08, .09, .11, .05), sp = .7, c = listOf(green, pine)),
            Fin(d = true, a = .6, b = .87, h = listOf(.06, .08, .1, .04), c = listOf(green, pine)),
            Fin(d = true, a = .32, b = .42, h = listOf(.1, .07, .01), sw = .9, c = listOf(green, pine)),
        ),
        tail = Tail(k = TailKind.round, len = .2, h = .13, c = listOf(green, pine)),
        pec = Pectoral(t = .29, v = .55, l = .13, w = .06, c = listOf(amber, copper)),
        pat = Pattern.net,
        eye = Eye(t = .14, v = .34, c = amber),
        mouth = Mouth(t = .05, v = .58),
        c = Colours(
            b = listOf(pine, green, leaf), e = listOf(yellow, leaf), f = listOf(green, pine),
            x = pine, o = deep, m = pink, h = yellow,
        ),
    )

    private fun cuckoo() = Recipe(
        top = listOf(.0 to .01, .08 to .05, .2 to .095, .42 to .12, .66 to .105, .88 to .06, 1.0 to .055),
        bot = listOf(.0 to .02, .08 to .05, .22 to .09, .44 to .11, .68 to .1, .88 to .06, 1.0 to .055),
        fins = listOf(
            Fin(a = .22, b = .9, h = listOf(.04, .08, .08, .08, .08, .09, .04), edge = sea, c = listOf(amber, orange)),
            Fin(d = true, a = .58, b = .88, h = listOf(.05, .08, .08, .03), edge = sea, c = listOf(amber, orange)),
            Fin(d = true, a = .31, b = .4, h = listOf(.08, .05, .01), sw = .9),
        ),
        tail = Tail(k = TailKind.round, len = .19, h = .115, edge = sea, c = listOf(amber, orange)),
        pec = Pectoral(t = .29, v = .55, l = .12, w = .05, c = listOf(yellow, orange)),
        pat = Pattern.swirl,
        eye = Eye(t = .13, v = .36, c = yellow),
        mouth = Mouth(t = .055, v = .58),
        c = Colours(
            b = listOf(rust, orange, amber), e = listOf(yellow, amber), f = listOf(amber, orange),
            x = sea, o = wine, h = yellow,
        ),
    )

    private fun comber() = Recipe(
        top = listOf(.0 to .01, .08 to .06, .22 to .12, .4 to .14, .62 to .115, .85 to .06, 1.0 to .05),
        bot = listOf(.0 to .03, .08 to .07, .24 to .12, .42 to .13, .64 to .11, .85 to .06, 1.0 to .05),
        fins = listOf(
            Fin(a = .26, b = .84, h = listOf(.04, .1, .1, .08, .1, .09, .02), sp = .65, c = listOf(peach, rust)),
            Fin(d = true, a = .62, b = .82, h = listOf(.09, .08, .02), c = listOf(peach, rust)),
            Fin(d = true, a = .3, b = .4, h = listOf(.1, .07, .01), sw = .9),
        ),
        tail = Tail(k = TailKind.trunc, len = .19, h = .14),
        pec = Pectoral(t = .29, v = .56, l = .13, w = .05, c = listOf(yellow, copper)),
        pat = Pattern.zebra,
        marks = listOf(Mark(t = .5, v = .72, r = .05, w = 1.5, c = sea)),
        eye = Eye(t = .13, v = .34, c = aqua),
        c = Colours(b = listOf(clay, peach, sand), e = listOf(white, sand), f = listOf(amber, copper), x = rust, o = brown),
    )

    private fun ray() = Recipe(
        top = listOf(.0 to .01, .15 to .1, .35 to .2, .55 to .22, .8 to .08, 1.0 to .018),
        bot = listOf(.0 to .01, .15 to .1, .35 to .2, .55 to .22, .8 to .08, 1.0 to .018),
        fins = emptyList(),
        tail = Tail(k = TailKind.round, len = .75, h = .018),
        c = Colours(b = listOf(wood, tan, sand), e = listOf(white, sand), f = listOf(wood, brown), x = brown, o = brown),
    )
}
