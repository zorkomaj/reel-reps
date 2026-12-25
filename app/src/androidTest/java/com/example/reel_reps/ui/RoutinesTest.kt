package com.example.reel_reps.ui

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.example.reel_reps.core.library.MuscleGroup
import com.example.reel_reps.core.logging.SetKind
import com.example.reel_reps.ui.shell.NewRoutinePage
import com.example.reel_reps.ui.shell.RoutinePage
import com.example.reel_reps.ui.shell.RoutinesPage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class RoutinesTest : PageTest() {
    private lateinit var bench: String
    private lateinit var row: String

    @Before
    fun fillLibrary() = runBlocking {
        bench = container.exercises.createCustom("Bench Press", MuscleGroup.CHEST, SetKind.WEIGHT_REPS)
        row = container.exercises.createCustom("Cable Row", MuscleGroup.BACK, SetKind.WEIGHT_REPS)
    }

    private fun routine(name: String, vararg items: Pair<String, Int>): Long = runBlocking {
        container.routines.create(name).also { container.routines.setExercises(it, items.toList()) }
    }

    /** Every routine's name with its exercises and their set counts, in order. */
    private fun stored(): List<Pair<String, List<Pair<String, Int>>>> = runBlocking {
        container.routines.observeAll().first().map { routine ->
            routine.routine.name to routine.exercises.map { it.exercise.id to it.entry.targetSets }
        }
    }

    private fun waitForStored(vararg expected: Pair<String, List<Pair<String, Int>>>) {
        waitUntil { stored() == expected.toList() }
    }

    private fun addExercise(name: String) {
        scrollTo(hasText("+ Add exercise"))
        tap("+ Add exercise")
        waitForSign("Add exercise")
        waitFor(hasText(name))
        tap(name)
        waitForSign("New routine")
    }

    @Test
    fun createARoutineWithTwoExercises() {
        show(RoutinesPage)
        waitFor(hasText("No routines yet"))
        tap("+ New routine")
        waitForSign("New routine")
        waitFor(hasContentDescription("Name"))
        field("Name").performTextInput("Push day")
        addExercise("Bench Press")
        addExercise("Cable Row")
        waitFor(hasContentDescription("One set more of Cable Row"))
        tap("One set more of Cable Row")
        waitForStored("Push day" to listOf(bench to 3, row to 4))
        goBack()
        waitForSign("Routines")
        waitFor(hasText("2 exercises · 7 sets"))
    }

    @Test
    fun reorderPersists() {
        val id = routine("Push", bench to 4, row to 2)
        show(RoutinePage(id))
        waitFor(hasContentDescription("Move Cable Row up"))
        button("Move Bench Press up").assertIsNotEnabled()
        assertAtLeast48dp(button("Move Cable Row up"))
        tap("Move Cable Row up")
        waitForStored("Push" to listOf(row to 2, bench to 4))
        tap("Remove Cable Row")
        waitForStored("Push" to listOf(bench to 4))
    }

    @Test
    fun routinesAreReorderedInTheList() {
        for (name in listOf("A", "B", "C")) routine(name)
        show(RoutinesPage)
        waitFor(hasContentDescription("Move A down"))
        repeat(2) { tap("Move A down") }
        waitForStored("B" to emptyList(), "C" to emptyList(), "A" to emptyList())
    }

    @Test
    fun duplicateCopiesExercises() {
        routine("Push", bench to 4, row to 2)
        show(RoutinesPage)
        choose("Push", "Duplicate")
        val content = listOf(bench to 4, row to 2)
        waitForStored("Push" to content, "Push (copy)" to content)
        waitFor(hasText("Push (copy)"))
    }

    @Test
    fun aDoubleTapOnDuplicateCopiesOnce() {
        routine("Push", bench to 4)
        show(RoutinesPage)
        waitFor(hasContentDescription("More for Push"))
        tap("More for Push")
        doubleTap("Duplicate")
        compose.waitForIdle()
        drainWrites()
        assertEquals(2, stored().size)
    }

    private fun choose(routine: String, option: String) {
        waitFor(hasContentDescription("More for $routine"))
        tap("More for $routine")
        tap(option)
    }

    @Test
    fun deleteAsksFirst() {
        routine("Push", bench to 4)
        show(RoutinesPage)
        choose("Push", "Delete")
        compose.onNode(hasText("Delete routine?")).assertExists()
        assertEquals(1, stored().size)
        tap("Keep")
        choose("Push", "Delete")
        tap("Delete")
        waitForStored()
        waitFor(hasText("No routines yet"))
    }

    @Test
    fun renameKeepsTheNameWithinTheSign() {
        routine("Push")
        show(RoutinesPage)
        choose("Push", "Rename")
        compose.waitForIdle()
        field("Name").assertIsFocused()
        field("Name").performTextReplacement("")
        tap("Rename")
        assertMarked("Name")
        field("Name").performTextInput("x".repeat(20))
        field("Name").performTextInput("y")
        tap("Rename")
        waitForStored("x".repeat(20) to emptyList())
    }

    @Test
    fun aNewRoutineLeftEmptyIsNotKept() {
        show(NewRoutinePage)
        waitFor(hasContentDescription("Name"))
        field("Name").performTextInput("Pu")
        waitForStored("Pu" to emptyList())
        field("Name").performTextReplacement("")
        pressBack()
        waitForSign("Today")
        waitForStored()
    }

    @Test
    fun anExerciseKeepsARoutineWithoutAName() {
        show(NewRoutinePage)
        waitFor(hasContentDescription("Name"))
        addExercise("Bench Press")
        waitForStored("My routine" to listOf(bench to 3))
    }

    @Test
    fun anEmptiedNameFallsBackToTheOldOne() {
        show(RoutinePage(routine("Push", bench to 3)))
        waitFor(hasContentDescription("Name"))
        field("Name").assert(hasText("Push"))
        field("Name").performTextReplacement("P")
        waitForStored("P" to listOf(bench to 3))
        field("Name").performTextReplacement("")
        waitForStored("Push" to listOf(bench to 3))
    }

    @Test
    fun setCountsStayBetweenOneAndTen() {
        show(RoutinePage(routine("Push", bench to 2, row to 9)))
        waitFor(hasContentDescription("One set less of Bench Press"))
        assertAtLeast48dp(button("One set less of Bench Press"))
        tap("One set less of Bench Press")
        tap("One set more of Cable Row")
        waitForStored("Push" to listOf(bench to 1, row to 10))
        button("One set less of Bench Press").assertIsNotEnabled()
        button("One set more of Cable Row").assertIsNotEnabled()
    }
}
