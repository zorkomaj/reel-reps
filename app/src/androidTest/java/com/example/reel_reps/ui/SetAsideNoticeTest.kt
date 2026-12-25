package com.example.reel_reps.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import com.example.reel_reps.AppContainer
import com.example.reel_reps.data.targetContext
import com.example.reel_reps.data.testContainer
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Test

private const val NOTICE = "Your data could not be opened. Nothing was deleted: it was set aside on this phone. " +
    "Restore a backup in the Back room."

/** The first screen of an app whose database was corrupt. */
class SetAsideNoticeTest : PageTest() {
    private lateinit var databaseName: String

    override fun newContainer(database: String): AppContainer {
        databaseName = database
        removeSetAside()
        targetContext().getDatabasePath(database).apply { parentFile!!.mkdirs() }.writeText("garbage ".repeat(1_000))
        return testContainer(database)
    }

    @After
    fun removeSetAside() {
        targetContext().getDatabasePath(databaseName).parentFile!!.listFiles().orEmpty()
            .filter { it.name.startsWith("$databaseName.corrupt-") }
            .forEach { it.delete() }
    }

    @Test
    fun saysSoUntilOkIsTapped() {
        show(page = null)
        waitFor(hasText(NOTICE))
        compose.onNode(hasText(NOTICE)).assertIsDisplayed()
        compose.mainClock.advanceTimeBy(400)
        button("OK").performClick()
        waitUntil { count(hasText(NOTICE)) == 0 }
        waitForSign("Today")

        val marker = targetContext().getDatabasePath("$databaseName.corrupt-untold")
        waitUntil { !marker.exists() }
        val next = testContainer(databaseName).corruptFiles
        runBlocking { next.lookBack() }
        assertFalse(next.tellOwner.value)
    }
}
