package com.example.reel_reps.core.roster

import com.example.reel_reps.core.game.Rarity
import com.example.reel_reps.core.game.Water
import com.example.reel_reps.core.sprite.Colours
import com.example.reel_reps.core.sprite.Fin
import com.example.reel_reps.core.sprite.Mark
import com.example.reel_reps.core.sprite.Pattern
import com.example.reel_reps.core.sprite.SpriteForm
import com.example.reel_reps.core.sprite.SpriteSpec
import com.example.reel_reps.core.sprite.Spots
import com.example.reel_reps.core.sprite.Tone
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RosterJsonTest {
    private val carp = Species(
        id = "a_carp", no = 1, name = "Carp", scientific = "A carp", water = Water.RIVER, rarity = Rarity.RARE,
        typicalMm = 300, maxMm = 500, typicalBasis = TypicalBasis.ESTIMATED, habitat = Habitat.FRESH, about = "A fish.",
        sources = listOf(Source(listOf("name"), "FB:1", "2026-12-25")),
        sprite = SpriteSpec(
            SpriteForm.carp,
            c = Colours(b = listOf(Tone.ink, Tone.brown, Tone.wood)),
            pat = Pattern.net,
            fins = listOf(Fin(a = .1, b = .2, h = listOf(.1, .2))),
        ),
    )
    private val pike = carp.copy(id = "a_pike", no = 2, water = Water.LAKE, measure = "FL")

    @Test
    fun aFileHasOneSpeciesPerLineAndReadsBack() {
        val text = RosterJson.encodeLines(listOf(carp, pike))
        assertEquals(4, text.trim().lines().size)
        assertEquals(listOf(carp, pike), RosterJson.decode(text))
        assertEquals("[]\n", RosterJson.encodeLines(emptyList()))
    }

    /** The key names that the roster files are written with. */
    @Test
    fun aSpriteIsWrittenWithTheSpecsShortNames() {
        val text = """{"form":"trout","deep":0.9,"c":{"b":["navy","sea","mist"],"e":["white","sand"],"f":["tan","wood"],""" +
            """"x":"red","o":"night","h":"white","m":"pink","g":"slate","fo":"ink"},"pat":"band",""" +
            """"spots":{"n":9,"r":0.02,"seed":3,"vMin":0.2,"vMax":0.6},""" +
            """"marks":[{"t":0.3,"v":0.4,"r":0.05,"w":1.5,"c":"black","ring":"white"}]}"""
        val spec = Json.decodeFromString<SpriteSpec>(text)
        assertEquals(Spots(9, .02, 3, .2, .6), spec.spots)
        assertEquals(listOf(Mark(.3, .4, .05, 1.5, Tone.black, Tone.white)), spec.marks)
        assertEquals(text, Json.encodeToString(spec))
    }

    @Test
    fun findsSpeciesByIdWaterAndRarity() {
        val roster = Roster(listOf(carp, pike))
        assertEquals(pike, roster.byId("a_pike"))
        assertNull(roster.byId("unknown"))
        assertEquals(listOf(carp), roster.of(Water.RIVER))
        assertEquals(emptyList<Species>(), roster.of(Water.REEF))
        assertEquals(listOf(pike), roster.of(Water.LAKE, Rarity.RARE))
        assertEquals(emptyList<Species>(), roster.of(Water.LAKE, Rarity.EPIC))
    }
}
