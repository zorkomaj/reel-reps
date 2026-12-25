package com.example.reel_reps.ui

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import com.example.reel_reps.ui.shell.BackRoomPage
import org.junit.Assert.assertEquals
import org.junit.Test

private val LATER = listOf("Body measurements", "Import from Hevy")

class BackRoomTest : PageTest() {
    private fun showBackRoom() {
        show(BackRoomPage)
        waitForSign("Back room")
    }

    @Test
    fun listsEverythingInOrder() {
        showBackRoom()
        val expected = listOf("Routines", "Exercises") + LATER + listOf("Export for Hevy", "Backup", "About")
        val entries = expected.map { button(it).fetchSemanticsNode() }
        assertEquals(entries, entries.sortedBy { it.boundsInRoot.top })
        for (text in expected) assertAtLeast48dp(button(text))
        // The screen it was opened from stays the chosen one in the bottom bar.
        assertEquals(1, count(isSelected() and hasText("Today")))
    }

    @Test
    fun whatIsNotThereYetDoesNothing() {
        showBackRoom()
        for (text in LATER) {
            button(text).assertIsNotEnabled().performTouchInput { click() }
            compose.waitForIdle()
            assertEquals("Back room", sign())
        }
    }

    private fun sign() = compose.onAllNodes(isHeading()).fetchSemanticsNodes()
        .minBy { it.boundsInRoot.top }.config[SemanticsProperties.Text].single().text

    @Test
    fun opensItsPagesAndBackGoesOneLevelUp() {
        showBackRoom()
        val pages = listOf(
            "Routines" to "Routines",
            "Exercises" to "Exercises",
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
        for (text in listOf("Version $version", "only on this phone", "free-exercise-db", "The Unlicense")) {
            compose.onNode(hasText(text, substring = true) and !hasClickAction()).assertExists()
        }
    }
}
