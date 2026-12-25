package com.example.reel_reps.core.game

import com.example.reel_reps.core.roster.RosterJson
import com.example.reel_reps.core.roster.Species
import java.io.File
import java.util.Locale
import kotlin.time.measureTimedValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** How long the collection takes with the owner's habits. */
class PacingTest {
    private fun median(values: List<Double>) = values.sorted().let { (it[(it.size - 1) / 2] + it[it.size / 2]) / 2 }

    private fun months(species: Int) = results.map { it.month(species) }

    private fun assertMedian(species: Int, wanted: ClosedFloatingPointRange<Double>) {
        val month = median(months(species))
        assertTrue("$species species after $month months, not $wanted", month in wanted)
    }

    @Test
    fun theSameSeedPlaysTheSameGame() = assertEquals(Simulation.run(1, 20), Simulation.run(1, 20))

    @Test
    fun theSampleHasTheCountsOfTheRoster() {
        val shipped = Water.entries.flatMap { RosterJson.decode(File("../app/src/main/assets/roster/${it.name.lowercase()}.json").readText()) }
        fun counts(species: List<Species>) = species.groupingBy { it.water to it.rarity }.eachCount()
        val sample = sampleRoster().species
        assertEquals(600, sample.map { it.id }.toSet().size)
        assertEquals(counts(shipped), counts(sample))
    }

    @Test
    fun noHomeWaterLagsBehind() {
        for ((index, result) in results.withIndex()) {
            assertTrue("seed ${index + 1}: 70 species after ${result.monthOf70} months", result.lag() <= 9)
        }
    }

    @Test
    fun halfOfAllSpeciesInAboutSixMonths() {
        assertMedian(300, 5.0..7.0)
    }

    @Test
    fun allSpeciesInAboutTwoYears() {
        assertMedian(600, 21.0..28.0)
    }

    @Test
    fun nobodyWaitsLongerThan42Months() {
        assertTrue("all 600 after ${months(600)} months", months(600).all { it <= 42 })
    }

    companion object {
        /** 48 months, so that the table also tells the shinies and trophies after four years. */
        private const val WEEKS = 209

        private val results: List<SimResult> by lazy {
            val (results, time) = measureTimedValue { (1L..50).map { Simulation.run(it, WEEKS) } }
            printSeeds(results)
            printSpread(results)
            println("${results.size} seeds of $WEEKS weeks took $time")
            results
        }

        /** A number of species that was never reached counts as never. */
        private fun SimResult.month(species: Int) = monthOfSpecies[species] ?: Double.POSITIVE_INFINITY

        private fun SimResult.monthsOf70() = Water.home.map { monthOf70[it] ?: Double.POSITIVE_INFINITY }

        /** Months between the first and the last home water to reach 70 of its 80 species. */
        private fun SimResult.lag() = monthsOf70().run { max() - min() }

        private fun cells(values: List<Double>) = values.joinToString("") { "%10.1f".format(Locale.ROOT, it) }

        /** A line for each seed: the months of 300 and 600 species, of 70 in each home water, and how far the last is behind. */
        private fun printSeeds(results: List<SimResult>) {
            println((listOf("seed", "300", "600") + Water.home.map { it.title } + "behind").joinToString("") { it.padStart(10) })
            for ((index, result) in results.withIndex()) {
                println("${index + 1}".padStart(10) + cells(listOf(result.month(300), result.month(600)) + result.monthsOf70() + result.lag()))
            }
        }

        private fun printSpread(results: List<SimResult>) {
            fun row(name: String, values: List<Double?>) {
                val known = values.map { it ?: Double.POSITIVE_INFINITY }.sorted()
                println(name.padEnd(24) + cells(listOf(known.first(), known[(known.size - 1) / 2], known.last())))
            }
            println("".padEnd(24) + listOf("least", "middle", "most").joinToString("") { it.padStart(10) })
            for (count in listOf(50, 100, 200, 300, 400, 500, 550, 590, 600)) row("month of $count species", results.map { it.month(count) })
            row("month of hidden water", results.map { it.hiddenOpenMonth })
            for (water in Water.home) row("month of 70, ${water.title}", results.map { it.monthOf70[water] })
            row("last behind first at 70", results.map { it.lag() })
            row("caught in the end", results.map { it.caught.toDouble() })
            row("shinies in the end", results.map { it.shinies.toDouble() })
            row("trophies in the end", results.map { it.trophies.toDouble() })
        }
    }
}
