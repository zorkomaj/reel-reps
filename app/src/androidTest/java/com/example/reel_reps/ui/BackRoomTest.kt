package com.example.reel_reps.ui

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isSelected
import com.example.reel_reps.ui.shell.BackRoomPage
import org.junit.Assert.assertEquals
import org.junit.Test

class BackRoomTest : PageTest() {
    private fun showBackRoom() {
        show(BackRoomPage)
        waitForSign("Back room")
    }

    @Test
    fun listsEverythingInOrder() {
        showBackRoom()
        val expected = listOf(
            "Routines", "Exercises", "Body measurements", "Import from Hevy", "Export for Hevy", "Backup", "About",
        )
        val entries = expected.map { button(it).fetchSemanticsNode() }
        assertEquals(entries, entries.sortedBy { it.boundsInRoot.top })
        for (text in expected) assertAtLeast48dp(button(text).assertIsEnabled())
        // The screen it was opened from stays the chosen one in the bottom bar.
        assertEquals(1, count(isSelected() and hasText("Today")))
    }

    @Test
    fun opensItsPagesAndBackGoesOneLevelUp() {
        showBackRoom()
        val pages = listOf(
            "Routines" to "Routines",
            "Exercises" to "Exercises",
            "Body measurements" to "Measurements",
            "Import from Hevy" to "Import from Hevy",
            "Export for Hevy" to "Export",
            "Backup" to "Backup",
            "About" to "About",
        )
        for ((entry, title) in pages) {
            for (leave in listOf(::goBack, ::pressBack)) {
                tap(entry)
                waitForSign(title)
                compose.waitForIdle()
                leave()
                waitForSign("Back room")
            }
        }
        goBack()
        waitForSign("Today")
    }

    @Test
    fun aboutNamesTheLibraryAndItsLicence() {
        showBackRoom()
        tap("About")
        waitForSign("Reel Reps")
        val version = compose.activity.packageManager.getPackageInfo(compose.activity.packageName, 0).versionName
        for (text in listOf("Version $version", "files you save yourself", "free-exercise-db", "The Unlicense")) {
            compose.onNode(hasText(text, substring = true) and !hasClickAction()).assertExists()
        }
    }

    @Test
    fun aboutCreditsTheAnimalFacts() {
        showBackRoom()
        tap("About")
        waitForSign("Reel Reps")
        scrollTo(isHeading() and hasText("Animal facts"))
        for (text in listOf("FishBase", "Attribution-NonCommercial 4.0", "animals that are not fish", "World Register of Marine Species")) {
            compose.onNode(hasText(text, substring = true) and !hasClickAction()).assertExists()
        }
    }
}
