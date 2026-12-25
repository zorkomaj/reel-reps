package com.example.reel_reps.ui.journal

import androidx.compose.runtime.Composable
import com.example.reel_reps.ui.pixel.AwningStripe
import com.example.reel_reps.ui.shell.SubPageFrame

/** UI spec 3.6. */
@Composable
fun FishPageScreen(
    vm: FishPageViewModel,
    stripe: AwningStripe,
    onBack: () -> Unit,
) = SubPageFrame("Fish page", stripe, onBack) {}
