package com.example.reel_reps.ui.tank

import com.example.reel_reps.core.game.CastSource
import com.example.reel_reps.core.game.Rarity
import com.example.reel_reps.core.game.Water
import com.example.reel_reps.core.roster.Habitat
import com.example.reel_reps.core.roster.Species
import com.example.reel_reps.core.roster.TypicalBasis
import com.example.reel_reps.core.sprite.SpriteForm
import com.example.reel_reps.core.sprite.SpriteSpec
import com.example.reel_reps.data.db.FishCatchEntity

internal fun species(id: String, water: Water = Water.COAST) = Species(
    id = id,
    no = 1,
    name = id.replaceFirstChar(Char::uppercase),
    scientific = id,
    water = water,
    rarity = Rarity.COMMON,
    typicalMm = 300,
    maxMm = 600,
    typicalBasis = TypicalBasis.PUBLISHED,
    habitat = Habitat.MARINE,
    about = "",
    sources = emptyList(),
    sprite = SpriteSpec(SpriteForm.seabass),
)

/** Caught on 24 December 2026. */
internal fun caught(
    id: Long,
    speciesId: String,
    water: Water = Water.COAST,
    lengthMm: Int = 350,
    shiny: Boolean = false,
    source: CastSource = CastSource.SET,
) = FishCatchEntity(
    id = id,
    castId = id,
    speciesId = speciesId,
    water = water,
    source = source,
    exerciseId = null,
    lengthMm = lengthMm,
    shiny = shiny,
    trophy = false,
    fullRest = false,
    atMs = 0,
    epochDay = 20_811,
    bestBeforeMm = null,
    seen = true,
)
