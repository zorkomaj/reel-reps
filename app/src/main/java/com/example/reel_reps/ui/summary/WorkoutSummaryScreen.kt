package com.example.reel_reps.ui.summary

import androidx.compose.runtime.Composable
import com.example.reel_reps.ui.pixel.AwningStripe
import com.example.reel_reps.ui.shell.SubPageFrame

/** What was done, met and caught in the workout just finished. */
@Composable
fun WorkoutSummaryScreen(
    vm: WorkoutSummaryViewModel,
    stripe: AwningStripe,
    onOpenFish: (speciesId: String) -> Unit,
    onBack: () -> Unit,
) = SubPageFrame("Workout done", stripe, onBack) {}
