package com.example.reel_reps.ui.journal

import com.example.reel_reps.core.game.CastSource
import com.example.reel_reps.core.game.Rarity
import com.example.reel_reps.core.game.SpeciesTally
import com.example.reel_reps.core.game.Water
import com.example.reel_reps.core.roster.Habitat
import com.example.reel_reps.core.roster.Species
import com.example.reel_reps.core.roster.TypicalBasis
import com.example.reel_reps.core.sprite.SpriteForm
import com.example.reel_reps.core.sprite.SpriteSpec
import com.example.reel_reps.data.db.FishCatchEntity
import com.example.reel_reps.data.game.FishDetail
import com.example.reel_reps.data.game.GameOverview
import com.example.reel_reps.data.game.JournalSlot
import com.example.reel_reps.data.game.WaterOverview
import java.time.LocalDate

internal val TODAY: LocalDate = LocalDate.of(2026, 12, 24)

internal fun species(
    no: Int = 3,
    water: Water = Water.COAST,
    rarity: Rarity = Rarity.COMMON,
    typicalMm: Int = 340,
    measure: String = "TL",
    basis: TypicalBasis = TypicalBasis.ESTIMATED,
) = Species(
    id = "sample_$no",
    no = no,
    name = "Atlantic mackerel",
    scientific = "Scomber scombrus",
    water = water,
    rarity = rarity,
    typicalMm = typicalMm,
    maxMm = typicalMm * 2,
    measure = measure,
    typicalBasis = basis,
    habitat = Habitat.MARINE,
    about = "Travels in shoals.",
    sources = emptyList(),
    sprite = SpriteSpec(SpriteForm.entries.first()),
)

internal fun slot(species: Species, caught: Boolean = false, shiny: Boolean = false, trophy: Boolean = false) =
    JournalSlot(species, caught, shiny, trophy)

internal fun overview(hiddenOpen: Boolean = false) = GameOverview(
    waters = Water.entries.map {
        val hidden = it == Water.HIDDEN
        WaterOverview(it, 6, .8f, 0, if (it == Water.COAST) 12 else 0, if (hidden) 40 else 80, !hidden || hiddenOpen)
    },
    caughtSpecies = 61,
    totalSpecies = 600,
    bait = 0,
    creel = emptyList(),
    dailyCatches = 12,
    stepsToday = null,
    stepsToNextBait = 0,
)

/** Caught four times, once as a shiny one. */
internal fun caughtFish(species: Species = species()) = FishDetail(
    species = species,
    tally = SpeciesTally(caught = 4, shinies = 1, bestMm = 350),
    bestCatch = FishCatchEntity(
        castId = 1, speciesId = species.id, water = species.water, source = CastSource.SET, exerciseId = null,
        lengthMm = 350, shiny = false, trophy = false, fullRest = false, atMs = 0,
        epochDay = LocalDate.of(2026, 12, 18).toEpochDay(), bestBeforeMm = null, seen = true,
    ),
    bestCaughtOn = "Chest Press (Machine)",
    shinyDay = LocalDate.of(2026, 12, 12).toEpochDay(),
    trophyDay = null,
)

internal fun uncaughtFish(species: Species) = FishDetail(species, SpeciesTally(), null, null, null, null)
