package com.example.reel_reps.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import com.example.reel_reps.ui.pixel.BottomBar
import com.example.reel_reps.ui.pixel.Dest
import com.example.reel_reps.ui.pixel.PixelGridProvider
import com.example.reel_reps.ui.pixel.WorkoutStatus
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class BottomBarTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var workout by mutableStateOf<WorkoutStatus>(WorkoutStatus.Loading)
    private val selected = mutableListOf<Dest>()

    private fun showBar() = compose.setContent {
        PixelGridProvider { BottomBar(Dest.TODAY, workout, onSelect = { selected += it }) }
    }

    private fun centre(description: String) = compose.onNodeWithContentDescription(description)

    @Test
    fun promisesNoStartBeforeTheDatabaseHasAnswered() {
        showBar()
        centre("Start workout").assertDoesNotExist()
        centre("Workout in progress").assertDoesNotExist()
        centre("Workout").assert(hasText("Workout")).performClick()
        compose.runOnIdle { assertEquals(listOf(Dest.WORKOUT), selected) }
    }

    @Test
    fun saysWhatIsKnownOnceTheDatabaseHasAnswered() {
        showBar()
        workout = WorkoutStatus.None
        centre("Start workout").assert(hasText("Workout"))
        workout = WorkoutStatus.Running("24:10")
        centre("Workout in progress").assert(hasText("24:10"))
        centre("Start workout").assertDoesNotExist()
    }
}
