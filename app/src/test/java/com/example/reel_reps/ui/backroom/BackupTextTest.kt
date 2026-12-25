package com.example.reel_reps.ui.backroom

import com.example.reel_reps.data.BackupSummary
import com.example.reel_reps.data.RestoreResult
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupTextTest {
    /** 27 Sep 1972, 07:05 in UTC. */
    private val savedAt = 1_000 * 86_400_000L + (7 * 60 + 5) * 60_000L
    private val summary = BackupSummary(savedAt, 2, 1, 12, 250, 0, hasWorkoutInProgress = false, fish = 40, hasGame = true)

    @Test
    fun fileNamesHoldTheDateAndNothingElse() {
        val before = Locale.getDefault()
        try {
            // A language with digits of its own.
            Locale.setDefault(Locale.forLanguageTag("ar-EG-u-nu-arab"))
            val day = LocalDate.of(2026, 1, 5)
            assertEquals("reel-reps-backup-2026-01-05.json", backupFileName(day))
            assertEquals("reel-reps-for-hevy-2026-01-05.csv", exportFileName(day))
            assertEquals("27 Sep 1972, 07:05", momentText(savedAt, ZoneOffset.UTC))
        } finally {
            Locale.setDefault(before)
        }
    }

    @Test
    fun theSavedTextHoldsOnlyCharactersTheFontsHave() {
        assertEquals("Saved as my file.json in the folder you picked.", savedText("my file.json"))
        assertEquals("Saved as ??.json in the folder you picked.", savedText("\u6587\u4EF6.json"))
        assertEquals("Saved in the folder you picked.", savedText(null))
    }

    @Test
    fun aFailureSaysWhatBecameOfTheFile() {
        val failed = "Could not save the backup."
        val left = "An unfinished file may be left in the folder you picked."
        val gone = "The older file you picked is gone."
        assertEquals(failed, failureText(failed, fileLeft = false, olderLost = false))
        assertEquals("$failed $left", failureText(failed, fileLeft = true, olderLost = false))
        assertEquals("$failed $gone", failureText(failed, fileLeft = false, olderLost = true))
        assertEquals("$failed $gone $left", failureText(failed, fileLeft = true, olderLost = true))
    }

    @Test
    fun contentsNameEveryCount() {
        val counts = listOf("Workouts" to "12", "Sets" to "250", "Routines" to "1", "Own exercises" to "2", "Measurements" to "0")
        assertEquals(listOf("Saved on" to "27 Sep 1972, 07:05") + counts + ("Fish" to "40"), contents(summary, ZoneOffset.UTC))
        assertEquals(
            "Workout in progress" to "Yes",
            contents(summary.copy(hasWorkoutInProgress = true), ZoneOffset.UTC).last(),
        )
        assertEquals(counts + ("Fish" to "7"), contents(RestoreResult(2, 1, 12, 250, 0, fish = 7, hasGame = true)))
    }

    /** From before the game: nobody may think that a restore costs the fish. */
    @Test
    fun aFileWithoutTheGameDoesNotCountItsFish() {
        val older = summary.copy(fish = 0, hasGame = false)
        assertFalse(contents(older, ZoneOffset.UTC).any { (label, _) -> label == "Fish" })
        // What the app holds after it are the fish that were kept.
        assertEquals("Fish" to "7", contents(RestoreResult(2, 1, 12, 250, 0, fish = 7, hasGame = false)).last())
        assertEquals(
            "Everything in the app but the fish is replaced with the backup of 27 Sep 1972, 07:05, which holds 12 workouts. " +
                "This cannot be undone.",
            replaceQuestion(older, workoutInProgress = null, ZoneOffset.UTC),
        )
    }

    @Test
    fun theQuestionNamesTheFishThatComeInstead() {
        val question = replaceQuestion(summary, workoutInProgress = null, ZoneOffset.UTC)
        assertTrue(question, "which holds 12 workouts and 40 fish." in question)
        val none = replaceQuestion(summary.copy(fish = 0), workoutInProgress = null, ZoneOffset.UTC)
        assertTrue(none, "which holds 12 workouts and no fish." in none)
        assertEquals("1 fish", fishText(1))
    }

    @Test
    fun theQuestionNamesWhatIsLost() {
        val question = replaceQuestion(summary, workoutInProgress = null, ZoneOffset.UTC)
        for (part in listOf("Everything in the app is replaced", "27 Sep 1972, 07:05", "12 workouts", "cannot be undone")) {
            assertTrue(question, part in question)
        }
        assertFalse(question, "in progress" in question)
        val during = replaceQuestion(summary.copy(workouts = 1), workoutInProgress = "Push day", ZoneOffset.UTC)
        assertTrue(during, "The workout in progress, Push day, is lost too." in during)
        assertTrue(during, "1 workout and" in during)
    }
}
