package com.example.reel_reps.ui

import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasText
import com.example.reel_reps.ui.measurements.BODYWEIGHT
import com.example.reel_reps.ui.pixel.Dest
import com.example.reel_reps.ui.pixel.PixelGridProvider
import com.example.reel_reps.ui.pixel.PixelOverlayHost
import com.example.reel_reps.ui.records.dateText
import com.example.reel_reps.ui.shell.AppShell
import com.example.reel_reps.ui.shell.BackRoomPage
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

/** All measurements here are invented. */
class MeasurementsTest : PageTest() {
    private val picker = FakeFilePicker()
    private val zone = ZoneId.systemDefault()
    private val today = LocalDate.now(zone)

    @After
    fun deleteFile() = picker.delete()

    private fun showMeasurements() {
        compose.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides picker) {
                PixelGridProvider { PixelOverlayHost { AppShell(container, Dest.TODAY, { BackRoomPage }) } }
            }
        }
        waitForSign("Back room")
        tap("Body measurements")
        waitForSign("Measurements")
    }

    private fun stored() = runBlocking { container.database.measurementDao().all() }

    private fun store(metric: String, value: Double, date: LocalDate) = runBlocking {
        container.measurements.upsert(noon(date), metric, value)
    }

    private fun noon(date: LocalDate) = date.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()

    private fun text(date: LocalDate) = dateText(noon(date), zone)

    /** The values on screen from top to bottom. */
    private fun values() = compose.onAllNodes(hasText(Regex("[0-9.]+ (kg|cm|%)")))
        .fetchSemanticsNodes().sortedBy { it.boundsInRoot.top }
        .map { it.config[SemanticsProperties.Text].single().text }

    private fun hasText(pattern: Regex) = SemanticsMatcher("text like $pattern") { node ->
        node.config.getOrElseNullable(SemanticsProperties.Text) { null }?.any { pattern.matches(it.text) } == true
    }

    @Test
    fun addShowsInList() {
        showMeasurements()
        waitFor(hasText("No measurements yet"))
        tap("+ Add measurement")
        tap("Save")
        compose.onNode(hasText("Enter a value.")).assertExists()
        tap("Value")
        for (key in listOf("8", "0", ",", "5", "Done")) tap(key)
        button("Date").assert(hasStateDescription("Today, ${text(today)}"))
        doubleTap("Save")
        waitUntil { values() == listOf("80.5 kg") }
        compose.onNode(hasText("Bodyweight · ${text(today)}")).assertExists()
        drainWrites()
        assertEquals(listOf("weight_kg" to 80.5), stored().map { it.metric to it.value })
        // The next one starts at the last value.
        tap("+ Add measurement")
        tap("Value")
        tap("−0.1")
        tap("Done")
        button("Value").assert(hasStateDescription("80.4 kg"))
    }

    @Test
    fun anotherKindOnAnotherDay() {
        showMeasurements()
        tap("+ Add measurement")
        tap("What was measured")
        tap("Waist")
        tap("Choose")
        tap("Value")
        tap("0")
        tap("Done")
        compose.onNode(hasText("Done")).assertExists() // Nothing measures 0.
        for (key in listOf("8", "4", "Done")) tap(key)
        tap("Date")
        button("One day later").assertIsNotEnabled()
        assertAtLeast48dp(button("One day earlier"))
        tap("One day earlier")
        tap("One month earlier")
        tap("Use")
        val date = today.minusDays(1).minusMonths(1)
        button("Date").assert(hasStateDescription(text(date)))
        tap("Save")
        waitUntil { values() == listOf("84 cm") }
        assertEquals(listOf(Triple("waist_cm", 84.0, noon(date))), stored().map { Triple(it.metric, it.value, it.atMs) })
    }

    @Test
    fun aValueAddedByHandJoinsTheStoredKind() {
        store("waist", 84.0, today.minusDays(1))
        store("weight_lbs", 176.0, today.minusDays(1))
        store("neck_cm", 36.0, today.minusDays(1))
        store("neck_in", 14.0, today.minusDays(1))
        showMeasurements()
        waitFor(hasText("Neck cm") and hasClickAction())
        waitFor(hasText("Neck in") and hasClickAction())
        tap("+ Add measurement")
        tap("Value")
        for (key in listOf("1", "7", "5", "Done")) tap(key)
        button("Value").assert(hasStateDescription("175 lb"))
        tap("What was measured")
        tap("Waist")
        tap("Choose")
        tap("Value")
        for (key in listOf("8", "3", "Done")) tap(key)
        button("Value").assert(hasStateDescription("83"))
        tap("Save")
        waitUntil { stored().size == 5 }
        assertEquals("waist" to 83.0, stored().maxBy { it.id }.run { metric to value })
    }

    @Test
    fun deleteRemoves() {
        store(BODYWEIGHT, 81.0, today.minusDays(2))
        store(BODYWEIGHT, 80.0, today.minusDays(1))
        showMeasurements()
        waitUntil { values() == listOf("80 kg", "81 kg") }
        val delete = "Delete Bodyweight 81 kg, ${text(today.minusDays(2))}"
        assertAtLeast48dp(button(delete))
        tap(delete)
        compose.mainClock.advanceTimeBy(1_000)
        tap("Keep")
        drainWrites()
        assertEquals(2, stored().size)
        tap(delete)
        compose.mainClock.advanceTimeBy(1_000)
        tap("Delete")
        waitUntil { values() == listOf("80 kg") }
        assertEquals(listOf(80.0), stored().map { it.value })
    }

    @Test
    fun oneKindCanBeShownAlone() {
        store(BODYWEIGHT, 81.0, today.minusDays(2))
        store("waist_cm", 84.0, today.minusDays(1))
        showMeasurements()
        waitUntil { values() == listOf("84 cm", "81 kg") }
        tap("Bodyweight")
        waitUntil { values() == listOf("81 kg") }
        tap("All")
        waitUntil { values().size == 2 }
    }

    @Test
    fun importTellsWhatWasStoredAndLeftOut() {
        showMeasurements()
        picker.pick("\"date\",\"weight_kg\",\"neck_cm\"\n\"9 Nov 2026, 07:05\",70.5,-3\n\"8 Nov 2026, 07:05\",71,33\n")
        tap("Import measurements")
        waitFor(hasText("3 values stored. 1 left out, because it was negative."))
        waitUntil { values() == listOf("70.5 kg", "71 kg", "33 cm") }
        picker.pick("title,start_time\nx,y")
        tap("Import measurements")
        waitFor(hasText("This is not a measurements export from Hevy: it has no column \"date\"."))
        assertEquals(3, stored().size)
        assertEquals(1, count(hasText("Import measurements") and hasClickAction()))
    }
}
