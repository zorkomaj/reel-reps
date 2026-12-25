package com.example.reel_reps.ui.backroom

import com.example.reel_reps.core.roster.RosterJson
import com.example.reel_reps.ui.pixel.jerseyText
import java.io.File
import java.net.URI
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val FISHBASE = "FishBase"

class CreditsTest {
    /** Whose site each cited host is, by the beginning of its credit. */
    private val owners = mapOf(
        "www.fishbase.se" to FISHBASE,
        "animaldiversity.org" to "Animal Diversity Web",
        "www.marinespecies.org" to "World Register of Marine Species",
        "www.fao.org" to "Food and Agriculture Organization",
        "invasions.si.edu" to "NEMESIS",
        "www.wikidata.org" to "Wikidata",
        "www.mbari.org" to "Monterey Bay Aquarium Research Institute",
        "pelagic-molluscs.linnaeus.naturalis.nl" to "Naturalis",
        "ns-crustacea.linnaeus.naturalis.nl" to "Naturalis",
        "reptiles-and-amphibians.linnaeus.naturalis.nl" to "Naturalis",
        "sio-legacy.ucsd.edu" to "Scripps",
        "keys.lucidcentral.org" to "Lucidcentral",
        "www.marlin.ac.uk" to "Marine Life Information Network",
        "museum.wa.gov.au" to "Western Australian Museum",
        "www.aquariumofpacific.org" to "Aquarium of the Pacific",
        "www.antarctica.gov.au" to "Australian Antarctic Program",
        "www.floridamuseum.ufl.edu" to "Florida Museum",
        "habitas.org" to "Habitas",
        "www.montereybayaquarium.org" to "Monterey Bay Aquarium",
        "www.nmns.edu.tw" to "National Museum of Natural Science",
        "www.nhm.ac.uk" to "Natural History Museum",
        "www.fisheries.noaa.gov" to "NOAA Fisheries",
        "www.museum.qld.gov.au" to "Queensland Museum",
        "ask.ifas.ufl.edu" to "University of Florida",
        "cms-wip.unl.edu" to "University of Nebraska",
        "utmsi.utexas.edu" to "University of Texas Marine Science Institute",
        "www.uwa.edu.au" to "University of Western Australia",
        "www.whoi.edu" to "Woods Hole",
    )

    private val cited: Set<String> by lazy {
        File("src/main/assets/roster").listFiles().orEmpty()
            .flatMap { RosterJson.decode(it.readText()) }
            .flatMap { it.sources }
            .map { if (it.ref.startsWith("FB:")) "www.fishbase.se" else URI(it.ref).host }
            .toSet()
    }

    @Test
    fun everyCitedSourceIsCreditedAndNoOther() {
        assertEquals(cited, owners.keys)
        val names = owners.values.toSet() - FISHBASE
        assertEquals(names.size, otherSources.size)
        for (name in names) assertTrue(name, otherSources.any { it.startsWith(name) })
        assertTrue(fishBaseCredit.first().contains(FISHBASE))
    }

    @Test
    fun theNoticeSaysTheSame() {
        val notice = File("../NOTICE").readText().replace(Regex("\\s+"), " ")
        for (text in fishBaseCredit + OTHER_SOURCES_INTRO + otherSources) assertTrue(text, text in notice)
    }

    @Test
    fun theFontsHaveEveryCharacter() {
        for (text in fishBaseCredit + OTHER_SOURCES_INTRO + otherSources) assertEquals(text, jerseyText(text))
    }
}
