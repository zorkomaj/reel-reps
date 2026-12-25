package com.example.reel_reps.ui.summary

import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SummaryFailSoftTest {
    private val warnings = mutableListOf<String>()
    private val warn = { message: String, _: Throwable? -> warnings += message }

    @Test
    fun whatWasReadBeforeAFailureStaysAndTheFailureIsLoggedOnce() = runTest {
        val game = flow<String?> {
            emit(null)
            throw IOException("unreadable")
        }
        assertEquals(listOf(null), game.untilItFails("the game", warn).toList())
        assertEquals(listOf("Could not read the game"), warnings)
    }

    @Test
    fun aCancelledReadStaysCancelled() = runTest {
        val game = flow<String?> { throw CancellationException("over") }
        val thrown = runCatching { game.untilItFails("the game", warn).toList() }.exceptionOrNull()
        assertTrue("$thrown", thrown is CancellationException)
        assertEquals(emptyList<String>(), warnings)
    }
}
