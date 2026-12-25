package com.example.reel_reps.core.roster

import com.example.reel_reps.core.game.Rarity
import com.example.reel_reps.core.game.Water
import com.example.reel_reps.core.sprite.Sprites
import java.io.File
import java.time.LocalDate
import kotlin.math.floor
import org.junit.Assert.assertEquals
import org.junit.Test

private const val MOCKUP = "mockup"

/**
 * Checks the roster files the app really ships. A file that is still `[]` is skipped. One with a
 * [MOCKUP] source in it is only begun: it may be short, and [everyFactHasARealSource] names it.
 */
class RosterTest {
    private val files: Map<Water, List<Species>> by lazy {
        Water.entries.associateWith { water ->
            RosterJson.decode(File("../app/src/main/assets/roster/${water.name.lowercase()}.json").readText())
        }.filterValues { it.isNotEmpty() }
    }
    private val everySpecies by lazy { files.values.flatten() }

    private fun Species.hasMockupFacts() = sources.any { it.ref == MOCKUP }

    /** The problems of every file, each with the name of its water in front. */
    private fun checkFiles(problems: (water: Water, species: List<Species>) -> List<String>) =
        assertNone(files.flatMap { (water, species) -> problems(water, species).map { "$water: $it" } })

    /** What [problem] says about each species, with its id in front. */
    private fun checkSpecies(problem: (Species) -> String?) = checkFiles { _, species ->
        species.mapNotNull { one -> problem(one)?.let { "${one.id}: $it" } }
    }

    private fun assertNone(problems: List<String>) = assertEquals("", problems.joinToString("\n"))

    private fun repeated(values: List<String>) = values.groupingBy { it }.eachCount().filterValues { it > 1 }.keys.toList()

    /** Fails for the Coast's first 18 until their facts are read from real pages. */
    @Test
    fun everyFactHasARealSource() = checkSpecies { species ->
        "its facts are still the mockup's and need a real source".takeIf { species.hasMockupFacts() }
    }

    @Test
    fun rarityCounts() = checkFiles { water, species ->
        val begun = species.any { it.hasMockupFacts() }
        val quota = if (water == Water.HIDDEN) listOf(14, 9, 7, 5, 3, 2) else listOf(28, 19, 13, 9, 6, 5)
        Rarity.entries.mapNotNull { rarity ->
            val count = species.count { it.rarity == rarity }
            val wanted = quota[rarity.ordinal]
            "$count $rarity instead of $wanted".takeIf { if (begun) count > wanted else count != wanted }
        }
    }

    @Test
    fun numbersAreCompleteAndInOrder() = checkFiles { _, species ->
        val numbers = species.map { it.no }
        listOfNotNull("its numbers are $numbers".takeIf { numbers != (1..species.size).toList() })
    }

    @Test
    fun everySpeciesIsInTheFileOfItsWater() = checkFiles { water, species ->
        species.filter { it.water != water }.map { "${it.id} belongs to ${it.water}" }
    }

    @Test
    fun idsAreWellFormed() = checkSpecies { species ->
        val invented = species.water == Water.HIDDEN
        "its id is not well formed".takeIf {
            !species.id.matches(Regex("[a-z0-9_]+")) || species.id.startsWith("inv_") != invented
        }
    }

    @Test
    fun lengths() = checkSpecies { species ->
        val estimate = floor(species.maxMm * .6 + .5).toInt()
        when {
            species.typicalMm !in 1 until species.maxMm -> "typical ${species.typicalMm}, max ${species.maxMm}"
            species.typicalBasis == TypicalBasis.ESTIMATED && species.typicalMm != estimate ->
                "an ESTIMATED typical length is 0.6 x max, here $estimate, not ${species.typicalMm}"
            // No fixed list: every kind of animal has its own way to be measured.
            !species.measure.matches(Regex("[A-Z]{2,4}")) -> "measure ${species.measure}"
            else -> null
        }
    }

    @Test
    fun texts() = checkSpecies { species ->
        val texts = listOf(species.name, species.scientific, species.about)
        when {
            species.name.length > 26 -> "its name has ${species.name.length} characters, more than 26"
            species.about.length > 110 -> "its about has ${species.about.length} characters, more than 110"
            texts.any { it.isBlank() || it != it.trim() } -> "an empty text, or spaces around one"
            texts.any { text -> text.any { it !in ' '..'~' } } -> "a character that is not printable ASCII"
            else -> null
        }
    }

    @Test
    fun sources() = checkSpecies { species ->
        val covered = species.sources.flatMap { it.of }.toSet()
        val needed = setOf("name", "max", "habitat") +
            setOfNotNull("typical".takeIf { species.typicalBasis == TypicalBasis.PUBLISHED })
        when {
            species.water == Water.HIDDEN ->
                "an invented one has no sources, and `invented` for its scientific name"
                    .takeIf { species.sources.isNotEmpty() || species.scientific != "invented" }
            species.scientific == "invented" -> "only the hidden water has invented ones"
            !covered.containsAll(needed) -> "no source for ${needed - covered}"
            !setOf("name", "max", "typical", "habitat", "about").containsAll(covered) -> "sources of $covered"
            else -> species.sources.firstNotNullOfOrNull(::problemWith)
        }
    }

    private fun problemWith(source: Source): String? = when {
        source.ref != MOCKUP && !source.ref.matches(Regex("https?://[^\\s/]+\\.[^\\s]+|FB:[0-9]+")) -> "ref ${source.ref}"
        runCatching { LocalDate.parse(source.read) }.isFailure -> "read ${source.read}"
        else -> null
    }

    @Test
    fun habitats() = checkSpecies { species ->
        val wanted = when {
            species.water == Water.HIDDEN -> Habitat.INVENTED
            species.rarity == Rarity.ABYSSAL -> Habitat.DEEP_SEA
            species.water in listOf(Water.RIVER, Water.LAKE, Water.STREAM) -> Habitat.FRESH
            species.water == Water.MANGROVE -> Habitat.BRACKISH
            else -> Habitat.MARINE
        }
        "its habitat is ${species.habitat}, not $wanted".takeIf { species.habitat != wanted }
    }

    @Test
    fun spritesDraw() = checkSpecies { species ->
        val spec = species.sprite
        when {
            spec.deep !in .6..1.5 -> "deep ${spec.deep}"
            spec.finScale !in .5..1.6 -> "finScale ${spec.finScale}"
            spec.variant !in 0..2 -> "variant ${spec.variant}"
            else -> listOf(10, 30, 60, 120).firstNotNullOfOrNull { length ->
                val drawn = runCatching { Sprites.raster(spec, length).argb.any { it != 0 } }
                "cannot be drawn at length $length: ${drawn.exceptionOrNull()}".takeIf { drawn.getOrDefault(false).not() }
            }
        }
    }

    @Test
    fun noTwoLookTheSame() = checkFiles { _, species ->
        species.groupBy { it.sprite.run { listOf(form, c, pat, deep) } }.values.filter { it.size > 1 }
            .map { same -> "the same form, colours, pattern and depth: ${same.map { it.id }}" }
    }

    @Test
    fun idsAndNamesAreUniqueAcrossTheFiles() {
        assertNone(repeated(everySpecies.map { it.id }))
        assertNone(repeated(everySpecies.map { it.name.lowercase() }))
        assertNone(repeated(everySpecies.filter { it.water != Water.HIDDEN }.map { it.scientific.lowercase() }))
    }

    /** Other tasks and the demo are built on these. */
    @Test
    fun theCoastKeepsTheMockupsSpecies() {
        val ids = listOf(
            "dicentrarchus_labrax", "sparus_aurata", "scomber_scombrus", "belone_belone", "mullus_barbatus",
            "chelon_labrosus", "platichthys_flesus", "trachurus_trachurus", "spondyliosoma_cantharus", "zeus_faber",
            "conger_conger", "dentex_dentex", "thunnus_thynnus", "regalecus_glesne", "chelidonichthys_lucerna",
            "labrus_bergylta", "labrus_mixtus", "serranus_scriba",
        )
        assertEquals(ids, files.getValue(Water.COAST).take(ids.size).map { it.id })
    }

    @Test
    fun theFilesKeepOneSpeciesPerLine() {
        for ((water, species) in files) {
            val lines = File("../app/src/main/assets/roster/${water.name.lowercase()}.json").readLines().filter { it.isNotBlank() }
            assertEquals("$water: lines", species.size + 2, lines.size)
        }
    }
}
