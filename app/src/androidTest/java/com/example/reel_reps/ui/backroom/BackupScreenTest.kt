package com.example.reel_reps.ui.backroom

import android.content.Intent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import com.example.reel_reps.core.backup.BackupJson
import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.core.rest.RestState
import com.example.reel_reps.data.BackupJobs
import com.example.reel_reps.data.BackupState
import com.example.reel_reps.data.ImportState
import com.example.reel_reps.data.Resolution
import com.example.reel_reps.data.discard
import com.example.reel_reps.data.isBusy
import com.example.reel_reps.data.logExercise
import com.example.reel_reps.data.logSession
import com.example.reel_reps.data.setsOf
import com.example.reel_reps.ui.shell.BackRoomPage
import com.example.reel_reps.ui.shell.BackupPage
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private const val AT = 1_790_000_000_000L

/** Invented. */
private const val HEVY_FILE = "title,start_time,end_time,description,exercise_title,superset_id,exercise_notes," +
    "set_index,set_type,weight_kg,reps,distance_km,duration_seconds,rpe\n" +
    "Pier day,\"9 Nov 2026, 07:05\",\"9 Nov 2026, 08:00\",,Kettle Toss,,,0,normal,20,8,,,"

class BackupScreenTest : FilePageTest() {
    private lateinit var bench: String

    @Before
    fun fill() = runBlocking {
        bench = container.exercises.createCustom("Bench Press", MuscleGroup.CHEST, SetKind.WEIGHT_REPS)
        container.workouts.logSession(bench, AT, 60.0 to 8, 62.5 to 6)
        container.routines.setExercises(container.routines.create("Push"), listOf(bench to 3))
    }

    /** Everything the owner has entered, whatever the time and the ids. */
    private fun stored(): String = runBlocking {
        val out = ByteArrayOutputStream()
        container.backupManager.export(out)
        val backup = BackupJson.decode(out.toString("UTF-8"))
        val names = backup.routines.associate { it.id to it.name }
        "${backup.exercises} ${backup.exerciseSettings} ${backup.measurements} ${backup.routines.map { it.copy(id = 0) }} " +
            "${backup.workouts.map { it.copy(routineId = null) to names[it.routineId] }}"
    }

    private fun startWorkout(title: String) = runBlocking {
        container.workouts.logExercise(container.workouts.start(null, title, AT + 1), bench, AT + 2, 60.0 to 8)
    }

    private fun save(name: String) {
        tap("Save backup")
        pickNew(name)
        waitFor(hasText("Saved as $name in the folder you picked."))
    }

    private fun pickToRestore(name: String) {
        scrollTo(hasText("Pick a file"))
        tap("Pick a file")
        picker.answer(documents.uri(name))
    }

    private fun askToRestore(name: String) {
        pickToRestore(name)
        waitFor(hasText("Restore this backup"))
        scrollTo(hasText("Restore this backup"))
        tap("Restore this backup")
        waitFor(hasText("Replace everything?"))
    }

    private fun showBackup() {
        showWithPicker(BackupPage)
        waitForSign("Backup")
    }

    private fun waitForRestored() = waitFor(hasText("Restored. The app now holds:"))

    @Test
    fun savesWhereTheOwnerWantsAndSaysWhatIsInIt() {
        val before = stored()
        showBackup()
        save("mine.json")

        val intent = picker.asked.single()
        assertEquals(Intent.ACTION_CREATE_DOCUMENT to "application/json", intent.action to intent.type)
        val suggested = intent.getStringExtra(Intent.EXTRA_TITLE)!!
        assertTrue(suggested, suggested.matches(Regex("reel-reps-backup-\\d{4}-\\d\\d-\\d\\d\\.json")))
        for ((label, count) in listOf("Workouts" to "1", "Sets" to "2", "Routines" to "1", "Own exercises" to "1")) {
            waitFor(hasText(label) and hasText(count))
        }
        assertEquals(1, BackupJson.decode(text("mine.json")).workouts.size)
        assertEquals(before, stored())
    }

    @Test
    fun aSavedBackupComesBackIntoAChangedApp() {
        val before = stored()
        showBackup()
        save("mine.json")
        runBlocking {
            container.routines.create("Newer")
            container.measurements.upsert(AT, "weight_kg", 80.0)
        }
        startWorkout("Evening")
        waitFor(hasContentDescription("Workout in progress"))
        val changed = stored()

        askToRestore("mine.json")
        waitFor(hasText("The workout in progress, Evening, is lost too.", substring = true))
        assertEquals("changed before the answer", changed, stored())
        tap("Restore")
        waitForRestored()

        assertEquals(before, stored())
        // Without a restart, on the screen that was below all along.
        goBack()
        waitForSign("Today")
        waitFor(hasContentDescription("Start workout"))
        waitFor(hasText("Push"))
        assertEquals(0, count(hasText("Newer")))
    }

    /** Its answers may name exercises that the restore has taken away. */
    @Test
    fun aRestoreForgetsTheFilePickedForAnImport() {
        val import = container.hevyImport
        showBackup()
        save("mine.json")
        val later = runBlocking { container.exercises.createCustom("Later", MuscleGroup.CORE, SetKind.WEIGHT_REPS) }
        import.open { HEVY_FILE }
        waitUntil { import.state.value is ImportState.Choosing }
        import.answer("Kettle Toss", Resolution.UseExisting(later))
        waitUntil { (import.state.value as ImportState.Choosing).canImport }

        askToRestore("mine.json")
        tap("Restore")
        waitForRestored()
        assertNull(runBlocking { container.exercises.get(later) })
        assertEquals(ImportState.Idle(), import.state.value)
    }

    @Test
    fun withoutAWorkoutInProgressTheQuestionNamesNone() {
        showBackup()
        save("mine.json")
        askToRestore("mine.json")
        assertEquals(1, count(hasText("cannot be undone", substring = true)))
        assertEquals(0, count(hasText("in progress", substring = true)))
    }

    @Test
    fun cancelChangesNothing() {
        showBackup()
        save("mine.json")
        runBlocking { container.routines.create("Newer") }
        val before = stored()
        for (leave in listOf({ tap("Cancel") }, ::pressBack)) {
            askToRestore("mine.json")
            leave()
            waitUntil { count(hasText("Replace everything?")) == 0 }
            waitForSign("Backup")
        }
        drainWrites()
        assertEquals(before, stored())
        assertEquals("once to check the save, twice to show it", 3, documents.opened.count { it == "read mine.json" })
    }

    @Test
    fun aFileThatCannotBeUsedIsRefused() {
        val before = stored()
        documents.files["photo.jpg"] = byteArrayOf(-1, -40, -1, -32)
        documents.files["newer.json"] = """{"format": 3}""".toByteArray()
        documents.files["part.json"] = """{"format": 1, "createdAtMs": 5""".toByteArray()
        documents.files["huge.bin"] = ByteArray(33 * 1024 * 1024)
        showBackup()
        val reasons = mapOf(
            "photo.jpg" to "This file is not a backup: it is not text.",
            "newer.json" to "Update the app first.",
            "part.json" to "This file is not a backup, or it is cut short.",
            "huge.bin" to "This file is not a backup: it is far too big.",
            "gone.json" to "This file could not be read.",
        )
        for ((name, reason) in reasons) {
            pickToRestore(name)
            waitFor(hasText(reason, substring = true))
            waitFor(hasText("Nothing was changed."))
            assertEquals(0, count(hasText("Restore this backup")))
        }
        assertEquals(before, stored())
    }

    @Test
    fun aFileThatGoesBadBeforeTheAnswerChangesNothing() {
        showBackup()
        save("mine.json")
        runBlocking { container.routines.create("Newer") }
        val before = stored()
        askToRestore("mine.json")
        documents.files["mine.json"] = "{".toByteArray()
        tap("Restore")
        waitFor(hasText("Nothing was changed."))
        assertEquals(before, stored())
    }

    @Test
    fun anotherBackupInPlaceOfThePickedOneIsRefused() {
        showBackup()
        save("other.json")
        runBlocking { container.routines.create("Newer") }
        save("mine.json")
        askToRestore("mine.json")
        val before = stored()
        documents.files["mine.json"] = documents.files.getValue("other.json")
        tap("Restore")
        waitFor(hasText("This file has changed since you picked it. Pick it again."))
        waitFor(hasText("Nothing was changed."))
        assertEquals(before, stored())
        assertEquals(0, restores)
    }

    @Test
    fun aFileTooBigForTheMemoryIsRefused() {
        documents.readingFails = OutOfMemoryError("made up")
        showBackup()
        pickToRestore("huge.json")
        waitFor(hasText("This file is too big for the app to read."))
        waitFor(hasText("Nothing was changed."))
    }

    @Test
    fun nothingCanBeTouchedWhileARestoreRuns() {
        showBackup()
        save("mine.json")
        val records = button("Records").fetchSemanticsNode().boundsInRoot.center
        val back = compose.onNode(hasText("Back") and hasClickAction()).fetchSemanticsNode().boundsInRoot.center
        askToRestore("mine.json")
        val gate = CompletableDeferred<Unit>()
        container.workoutWrites.add { gate.await() }
        try {
            doubleTap("Restore")
            waitFor(hasText("Restoring your backup"))
            repeat(2) { pressBack() }
            for (place in listOf<Offset>(records, back)) compose.onRoot().performTouchInput { click(place) }
            compose.waitForIdle()
            assertEquals(1, count(hasText("Restoring your backup")))
            assertEquals("something to tap", 0, count(hasClickAction()))
        } finally {
            gate.complete(Unit)
        }
        waitForRestored()
        waitForSign("Backup")
        assertEquals("once to check the save, once to show, once to restore", 3, documents.opened.count { it == "read mine.json" })
    }

    @Test
    fun aDoubleTapSavesOnce() {
        showBackup()
        doubleTap("Save backup")
        assertEquals(1, picker.asked.size)
        picker.answer(null)
        compose.waitForIdle()
        save("mine.json")
        assertEquals(2, picker.asked.size)
        assertEquals(listOf("write mine.json"), documents.writes())
    }

    @Test
    fun onlyOnePickerOpensAtATime() {
        showBackup()
        val clicks = listOf("Save backup", "Pick a file")
            .map { button(it).fetchSemanticsNode().config[SemanticsActions.OnClick].action!! }
        compose.runOnUiThread { clicks.forEach { it() } }
        assertEquals(1, picker.asked.size)
        picker.answer(null)
        tap("Pick a file")
        assertEquals(2, picker.asked.size)
    }

    @Test
    fun anAnswerThatComesAfterThePageWasLeftIsStillUsed() {
        showWithPicker(BackRoomPage)
        waitForSign("Back room")
        tap("Backup")
        waitForSign("Backup")
        tap("Save backup")
        goBack()
        waitForSign("Back room")
        pickNew("late.json")
        waitUntil { container.backupJobs.state.value is BackupState.Saved }
        assertEquals(1, BackupJson.decode(text("late.json")).workouts.size)
        tap("Backup")
        waitFor(hasText("Saved as late.json in the folder you picked."))
    }

    @Test
    fun aPlaceChosenWhileAnotherSaveRunsIsNotLeftEmpty() {
        documents.heldWrite = CountDownLatch(1)
        documents.files["b.json"] = ByteArray(0)
        documents.files["older.json"] = "older".toByteArray()
        try {
            for (name in listOf("a.json", "b.json", "older.json")) container.backupJobs.save(documents.uri(name))
            waitUntil { !documents.files.containsKey("b.json") }
        } finally {
            documents.heldWrite!!.countDown()
        }
        waitUntil { container.backupJobs.state.value is BackupState.Saved }
        // The one above may not have been looked at yet, so once more and to the end.
        runBlocking(Dispatchers.IO) { documents.discard(documents.uri("older.json")) }
        assertEquals("older", text("older.json"))
        assertEquals(listOf("write a.json"), documents.writes())
    }

    @Test
    fun leavingThePageNeitherStopsNorRepeatsASave() {
        showWithPicker(BackRoomPage)
        waitForSign("Back room")
        tap("Backup")
        waitForSign("Backup")
        documents.heldWrite = CountDownLatch(1)
        try {
            tap("Save backup")
            pickNew("mine.json")
            waitUntil { "write mine.json" in documents.opened }
            goBack()
            waitForSign("Back room")
            tap("Backup")
            waitFor(hasText("Saving..."))
            button("Saving...").assertIsNotEnabled()
            goBack()
            waitForSign("Back room")
        } finally {
            documents.heldWrite!!.countDown()
        }
        waitUntil { container.backupJobs.state.value is BackupState.Saved }
        tap("Backup")
        waitFor(hasText("Saved as mine.json in the folder you picked."))
        assertEquals(listOf("write mine.json"), documents.writes())
        // Seen once, it is not there the next time.
        goBack()
        waitForSign("Back room")
        tap("Backup")
        waitFor(hasText("Save backup"))
        assertEquals(0, count(hasText("Saved as", substring = true)))
    }

    @Test
    fun aFailedSaveLeavesNoFileBehind() {
        showBackup()
        documents.breaksOff = true
        tap("Save backup")
        pickNew("half.json")
        waitFor(hasText("Could not save the backup."))
        assertNoFile("half.json")

        documents.deletes = false
        tap("Save backup")
        pickNew("stuck.json")
        waitFor(hasText("Could not save the backup. An unfinished file may be left in the folder you picked."))
    }

    @Test
    fun aFileThatIsNotWhatWasWrittenIsNoBackup() {
        showBackup()
        documents.shortens = true
        tap("Save backup")
        pickNew("short.json")
        waitFor(hasText("Could not save the backup."))
        assertNoFile("short.json")
        assertEquals("looked again before giving up", 3_000L, documents.pauses.sum())
    }

    @Test
    fun aBackupThatIsTakenInLaterCountsAsSaved() {
        showBackup()
        documents.takesInLater = true
        save("slow.json")
        assertEquals(1, BackupJson.decode(text("slow.json")).workouts.size)
        assertEquals(1, documents.pauses.size)
    }

    @Test
    fun aBackupThatCannotBeReadBackIsKeptButNotCalledSaved() {
        showBackup()
        for (failure in listOf(IOException("made up"), SecurityException("made up"), OutOfMemoryError("made up"))) {
            documents.readingFails = failure
            documents.files["mine.json"] = "older".toByteArray()
            tap("Save backup")
            picker.answer(documents.uri("mine.json"))
            waitUntil { !container.backupJobs.state.value.isBusy }
            waitFor(hasText("The backup was written, but could not be checked.", substring = true))
            waitFor(hasText("before you rely on it", substring = true))
            assertEquals(1, BackupJson.decode(text("mine.json")).workouts.size)
            for (success in listOf("Saved", "Workouts")) assertEquals(0, count(hasText(success, substring = true)))
            // The page starts afresh, so that the next round cannot see this one.
            compose.runOnUiThread { container.backupJobs.leave() }
        }
    }

    @Test
    fun aFailureOverAnOlderFileSaysThatItIsGone() {
        showBackup()
        documents.breaksOff = true
        documents.files["older.json"] = "older".toByteArray()
        tap("Save backup")
        picker.answer(documents.uri("older.json"))
        waitFor(hasText("Could not save the backup. The older file you picked is gone."))
        assertNoFile("older.json")
    }

    @Test
    fun anOlderFileThatCouldNotBeOpenedStays() {
        showBackup()
        documents.opensToWrite = false
        documents.files["older.json"] = "older".toByteArray()
        tap("Save backup")
        picker.answer(documents.uri("older.json"))
        waitFor(hasText("Could not save the backup."))
        assertEquals("older", text("older.json"))
    }

    /** Saves a file whose four checks find [looks], and returns how that ended. */
    private fun saveAndFind(vararg looks: Look): BackupState {
        documents.looks += looks
        documents.files["mine.json"] = ByteArray(0)
        container.backupJobs.save(documents.uri("mine.json"))
        waitUntil { !container.backupJobs.state.value.isBusy }
        assertTrue("not all looks were taken", documents.looks.isEmpty())
        return container.backupJobs.state.value
    }

    @Test
    fun aBackupThatDiffersAndThenCannotBeReadIsKept() {
        val ended = saveAndFind(Look.DIFFERENT, Look.DIFFERENT, Look.DIFFERENT, Look.UNREADABLE)
        assertEquals(BackupState.Unchecked, ended)
        assertEquals(1, BackupJson.decode(text("mine.json")).workouts.size)
    }

    /** Its provider may only just have come back, and not have taken everything in yet. */
    @Test
    fun aBackupThatCannotBeReadAndThenDiffersOnceIsKept() {
        val ended = saveAndFind(Look.UNREADABLE, Look.UNREADABLE, Look.UNREADABLE, Look.DIFFERENT)
        assertEquals(BackupState.Unchecked, ended)
        assertEquals(1, BackupJson.decode(text("mine.json")).workouts.size)
    }

    @Test
    fun aBackupThatStillDiffersAtTheLastTwoLooksIsDeleted() {
        val ended = saveAndFind(Look.UNREADABLE, Look.UNREADABLE, Look.DIFFERENT, Look.DIFFERENT)
        assertEquals(BackupState.NotSaved(fileLeft = false, olderLost = false), ended)
        assertNoFile("mine.json")
    }

    /** A rest in a workout in progress, with all that it leaves outside the app. */
    private fun startRest(): RestState = runBlocking {
        val workout = container.workouts.start(null, "Evening", AT + 1)
        val entry = container.workouts.logExercise(workout, bench, AT + 2, 60.0 to 8)
        val set = container.workouts.setsOf(workout, entry).single().id
        container.workoutWrites.addAndAwait { container.restTimer.start(600, entry, set) }
        container.restTimer.state.value!!
    }

    private fun storedRest() = runBlocking {
        container.workoutWrites.addAndAwait {} // what was queued before is done
        container.database.metaDao().get("rest")
    }

    @Test
    fun aRestoreEndsTheRunningRest() {
        showBackup()
        save("mine.json")
        val rest = startRest()
        counting.notifier.over = true // from the rest before
        assertEquals(rest.endsAtMs, counting.alarms.atMs)
        assertNotNull(counting.notifier.countdown)
        assertNotNull(storedRest())

        askToRestore("mine.json")
        tap("Restore")
        waitForRestored()
        assertNull("the stored rest", storedRest())
        assertNull("the rest", container.restTimer.state.value)
        assertNull("the alarm", counting.alarms.atMs)
        assertNull("the countdown", counting.notifier.countdown)
        assertFalse("the end of the rest", counting.notifier.over)
    }

    @Test
    fun aRestoreThatFailsLeavesTheRunningRestAlone() {
        showBackup()
        save("mine.json")
        val rest = startRest()
        val stored = storedRest()
        assertNotNull(stored)
        container.database.openHelper.writableDatabase
            .execSQL("CREATE TRIGGER fail BEFORE DELETE ON routine BEGIN SELECT RAISE(ABORT, 'made up'); END")

        askToRestore("mine.json")
        tap("Restore")
        waitFor(hasText("Nothing was changed."))
        assertEquals(stored, storedRest())
        assertEquals(rest, container.restTimer.state.value)
        assertEquals(rest.endsAtMs, counting.alarms.atMs)
        assertNotNull(counting.notifier.countdown)
    }

    /** As the app itself is wired. */
    @Test
    fun theContainerHearsOfARestoreButNotOfOneThatFailed() {
        showBackup()
        save("mine.json")
        runBlocking { container.routines.create("Newer") }
        val before = stored()
        val db = container.database.openHelper.writableDatabase
        db.execSQL("CREATE TRIGGER fail BEFORE DELETE ON routine BEGIN SELECT RAISE(ABORT, 'made up'); END")
        askToRestore("mine.json")
        tap("Restore")
        waitFor(hasText("The app could not take this backup."))
        waitFor(hasText("Nothing was changed."))
        assertEquals(before, stored())
        assertEquals(0, restores)

        db.execSQL("DROP TRIGGER fail")
        askToRestore("mine.json")
        tap("Restore")
        waitForRestored()
        assertEquals(1, restores)
    }

    /** With a hook that fails. */
    @Test
    fun theHookRunsAfterARestoreAndNoOtherTime() {
        val calls = AtomicInteger()
        val jobs = BackupJobs(container.backupManager, documents, container.applicationScope, prepare = {}) {
            calls.incrementAndGet()
            error("a hook that fails does not make the restore a failure")
        }
        fun wait(condition: (BackupState) -> Boolean) = runBlocking { withTimeout(10_000) { jobs.state.first(condition) } }
        jobs.save(documents.uri("a.json"))
        wait { it is BackupState.Saved }
        documents.files["bad.json"] = ByteArray(0)
        jobs.read(documents.uri("bad.json"))
        wait { it is BackupState.Refused }
        jobs.read(documents.uri("a.json"))
        wait { it is BackupState.Read }
        jobs.restore()
        assertEquals("restored without a question", 0, calls.get())
        jobs.ask()
        jobs.restore()
        wait { it is BackupState.Restored }
        assertEquals(1, calls.get())
    }

    @Test
    fun nothingTheHookDoesTurnsARestoreIntoARefusal() {
        val failures = listOf(OutOfMemoryError("made up"), AssertionError("made up"), CancellationException("made up"))
        for (failure in failures) {
            val jobs = BackupJobs(container.backupManager, documents, container.applicationScope, prepare = {}) { throw failure }
            fun wait(condition: (BackupState) -> Boolean) =
                runBlocking { withTimeout(10_000) { jobs.state.first(condition) } }
            jobs.save(documents.uri("a.json"))
            wait { it is BackupState.Saved }
            jobs.read(documents.uri("a.json"))
            wait { it is BackupState.Read }
            jobs.ask()
            jobs.restore()
            val ended = wait { !it.isBusy }
            assertTrue("$failure: $ended", ended is BackupState.Restored)
        }
    }
}
