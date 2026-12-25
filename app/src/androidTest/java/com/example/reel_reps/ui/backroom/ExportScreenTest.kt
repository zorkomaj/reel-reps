package com.example.reel_reps.ui.backroom

import android.content.Intent
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.performClick
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.core.strong.StrongLayout
import com.example.reel_reps.data.ExportState
import com.example.reel_reps.data.discard
import com.example.reel_reps.data.db.SetEntryEntity
import com.example.reel_reps.data.db.WorkoutEntity
import com.example.reel_reps.data.db.WorkoutExerciseEntity
import com.example.reel_reps.data.db.WorkoutSource
import com.example.reel_reps.data.db.WorkoutStatus
import com.example.reel_reps.ui.pixel.AwningStripe
import com.example.reel_reps.ui.pixel.PixelGridProvider
import com.example.reel_reps.ui.pixel.PixelOverlayHost
import com.example.reel_reps.ui.shell.BackRoomPage
import java.io.IOException
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.concurrent.CountDownLatch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val ONLY_HERE = "Only workouts logged in this app"

class ExportScreenTest : FilePageTest() {
    private val zone = ZoneId.of("Asia/Tokyo")
    private val now = "2026-12-25T00:30"

    private fun at(local: String) = LocalDateTime.parse(local).atZone(zone).toInstant().toEpochMilli()

    private fun log(title: String, start: String, source: WorkoutSource = WorkoutSource.APP): Unit = runBlocking {
        val dao = container.database.workoutDao()
        val lift = container.database.exerciseDao().all().firstOrNull { it.isCustom }?.id
            ?: container.exercises.createCustom("Lift", MuscleGroup.LEGS, SetKind.WEIGHT_REPS)
        val atMs = at(start)
        val workoutId = dao.insert(
            WorkoutEntity(
                title = title, startedAtMs = atMs, endedAtMs = atMs + 60_000, status = WorkoutStatus.FINISHED, source = source,
            ),
        )
        val entryId = dao.insertExercise(WorkoutExerciseEntity(workoutId = workoutId, exerciseId = lift, position = 0))
        dao.insertSets(
            listOf(SetEntryEntity(workoutExerciseId = entryId, position = 0, weightKg = 60.0, reps = 8, doneAtMs = atMs)),
        )
    }

    private fun logThree() {
        log("Imported", "2026-11-20T08:00", WorkoutSource.HEVY)
        log("Late", "2026-12-02T23:59")
        log("Midnight", "2026-12-03T00:00")
    }

    private fun showExport() {
        compose.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides picker) {
                PixelGridProvider {
                    PixelOverlayHost {
                        ExportScreen(
                            vm = viewModel(factory = ExportViewModel.factory(container, { at(now) }, zone)),
                            stripe = AwningStripe.Today,
                            onBack = {},
                        )
                    }
                }
            }
        }
        waitForSign("Export")
    }

    private fun switch(text: String) = compose.onNode(isToggleable() and hasText(text, substring = true))

    private fun waitForFrom(date: String) = waitFor(hasContentDescription("From") and hasStateDescription(date))

    /** The titles in the file, in its order. */
    private fun export(name: String, count: String): List<String> {
        tap("Export")
        pickNew(name)
        waitFor(hasText("Saved as $name in the folder you picked."))
        waitFor(hasText("It holds $count."))
        return text(name).trimEnd().lines().drop(1).map { it.split(";")[1].trim('"') }
    }

    @Test
    fun exportsWhatWasLoggedHereFromTheFirstDayOn() {
        logThree()
        showExport()
        waitForFrom("2 Dec 2026")
        switch(ONLY_HERE).assertIsOn()
        switch("Other layout").assertIsOff()
        assertEquals(listOf("Late", "Midnight"), export("a.csv", "2 workouts"))

        val intent = picker.asked.single()
        assertEquals(Intent.ACTION_CREATE_DOCUMENT to "text/csv", intent.action to intent.type)
        assertEquals("reel-reps-for-hevy-2026-12-25.csv", intent.getStringExtra(Intent.EXTRA_TITLE))
        // The time is that of the zone given.
        assertTrue(text("a.csv"), "2026-12-02 23:59:00;" in text("a.csv"))
        assertEquals(1, count(hasText("not proven", substring = true)))
    }

    @Test
    fun theSwitchLetsImportedWorkoutsIn() {
        logThree()
        showExport()
        waitForFrom("2 Dec 2026")
        assertAtLeast48dp(switch(ONLY_HERE))
        switch(ONLY_HERE).performClick()
        waitForFrom("20 Nov 2026")
        assertEquals(listOf("Imported", "Late", "Midnight"), export("a.csv", "3 workouts"))
    }

    @Test
    fun aLaterDateLeavesEarlierWorkoutsOut() {
        logThree()
        showExport()
        waitForFrom("2 Dec 2026")
        assertAtLeast48dp(button("From"))
        tap("From")
        waitFor(hasText("Export from"))
        assertAtLeast48dp(button("One day later"))
        button("One year later").assertIsNotEnabled()
        tap("One day later")
        tap("One month earlier")
        tap("One month later")
        waitFor(hasText("Thu 3 Dec 2026"))
        tap("Done")
        waitForFrom("3 Dec 2026")
        assertEquals(listOf("Midnight"), export("a.csv", "1 workout"))
    }

    @Test
    fun cancelKeepsTheDate() {
        logThree()
        showExport()
        waitForFrom("2 Dec 2026")
        tap("From")
        tap("One day earlier")
        tap("Cancel")
        waitForFrom("2 Dec 2026")
    }

    @Test
    fun theOtherLayoutIsWrittenWhenAskedFor() {
        logThree()
        showExport()
        waitForFrom("2 Dec 2026")
        switch("Other layout").performClick()
        tap("Export")
        pickNew("a.csv")
        waitFor(hasText("It holds 2 workouts."))
        assertTrue(text("a.csv"), text("a.csv").startsWith("Date,Workout Name,Duration,"))
    }

    @Test
    fun withNothingToExportThereIsNothingToTap() {
        log("Imported", "2026-11-20T08:00", WorkoutSource.HEVY)
        showExport()
        waitFor(hasText("No workouts to export."))
        button("Export").assertIsNotEnabled()
    }

    @Test
    fun aDoubleTapExportsOnceAndAFailureLeavesNoFile() {
        logThree()
        showExport()
        waitForFrom("2 Dec 2026")
        documents.breaksOff = true
        doubleTap("Export")
        assertEquals(1, picker.asked.size)
        pickNew("half.csv")
        waitFor(hasText("Could not write the file."))
        assertNoFile("half.csv")
        assertEquals(listOf("write half.csv"), documents.writes())
    }

    @Test
    fun aFileThatIsNotWhatWasWrittenIsNoExport() {
        logThree()
        showExport()
        waitForFrom("2 Dec 2026")
        documents.shortens = true
        tap("Export")
        pickNew("short.csv")
        waitFor(hasText("Could not write the file."))
        assertNoFile("short.csv")
        assertEquals("looked again before giving up", 3_000L, documents.pauses.sum())
    }

    @Test
    fun anExportThatIsTakenInLaterCountsAsWritten() {
        logThree()
        showExport()
        waitForFrom("2 Dec 2026")
        documents.takesInLater = true
        assertEquals(listOf("Late", "Midnight"), export("slow.csv", "2 workouts"))
        assertEquals(1, documents.pauses.size)
    }

    @Test
    fun anExportThatCannotBeReadBackIsKeptButNotCalledSaved() {
        logThree()
        showExport()
        waitForFrom("2 Dec 2026")
        documents.readingFails = IOException("made up")
        tap("Export")
        pickNew("a.csv")
        waitFor(hasText("The file was written, but could not be checked.", substring = true))
        waitFor(hasText("before you rely on it", substring = true))
        assertEquals("a heading and two sets", 3, text("a.csv").trimEnd().lines().size)
        for (success in listOf("Saved", "It holds")) assertEquals(0, count(hasText(success, substring = true)))
    }

    @Test
    fun aPlaceChosenWhileAnotherExportRunsIsNotLeftEmpty() {
        documents.heldWrite = CountDownLatch(1)
        documents.files["b.csv"] = ByteArray(0)
        documents.files["older.csv"] = "older".toByteArray()
        fun export(name: String) =
            container.exportJobs.export(documents.uri(name), null, true, StrongLayout.SEMICOLON, zone)
        try {
            for (name in listOf("a.csv", "b.csv", "older.csv")) export(name)
            waitUntil { !documents.files.containsKey("b.csv") }
        } finally {
            documents.heldWrite!!.countDown()
        }
        waitUntil { container.exportJobs.state.value is ExportState.Written }
        // The one above may not have been looked at yet, so once more and to the end.
        runBlocking(Dispatchers.IO) { documents.discard(documents.uri("older.csv")) }
        assertEquals("older", text("older.csv"))
        assertEquals(listOf("write a.csv"), documents.writes())
    }

    @Test
    fun leavingThePageNeitherStopsNorRepeatsAnExport() {
        logThree()
        showWithPicker(BackRoomPage)
        waitForSign("Back room")
        tap("Export for Hevy")
        waitFor(hasText("2 workouts to export."))
        documents.heldWrite = CountDownLatch(1)
        try {
            tap("Export")
            pickNew("a.csv")
            waitUntil { "write a.csv" in documents.opened }
            goBack()
            waitForSign("Back room")
            tap("Export for Hevy")
            waitFor(hasText("Exporting..."))
            button("Exporting...").assertIsNotEnabled()
        } finally {
            documents.heldWrite!!.countDown()
        }
        waitFor(hasText("It holds 2 workouts."))
        assertEquals(ExportState.Written("a.csv", 2), container.exportJobs.state.value)
        assertEquals(listOf("write a.csv"), documents.writes())
    }
}
