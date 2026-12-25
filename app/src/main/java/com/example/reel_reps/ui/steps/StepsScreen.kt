package com.example.reel_reps.ui.steps

import androidx.compose.runtime.Composable
import com.example.reel_reps.ui.pixel.AwningStripe
import com.example.reel_reps.ui.shell.SubPageFrame

/** Access to the steps, and what is wrong if there are none. */
@Composable
fun StepsScreen(
    vm: StepsViewModel,
    stripe: AwningStripe,
    onBack: () -> Unit,
) = SubPageFrame("Steps", stripe, onBack) {}
